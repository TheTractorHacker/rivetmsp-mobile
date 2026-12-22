package com.foleyit.itflow.data.api

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.foleyit.itflow.BuildConfig
import com.foleyit.itflow.data.ssl.FingerprintTrustManager
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext

object ApiClient {
    const val KEEP_SESSION_HEADER = "X-Keep-Session-On-401"

    private var _serverUrl: String = ""
    private var _token: String? = null
    private var _trustedCertSha: String? = null
    private var _service: ApiService? = null
    private var _appContext: Context? = null
    private var _cache: Cache? = null
    private var _files: OkHttpClient? = null

    val serverUrl get() = _serverUrl

    var onUnauthorized: (() -> Unit)? = null

    /**
     * Give the client the app context. Called at every app start, before any server is set up, so
     * that the offline cache also exists in the session in which the server is first entered.
     */
    fun attach(context: Context) { _appContext = context.applicationContext }

    fun init(serverUrl: String, token: String?, trustedCertSha: String? = null, context: Context? = null) {
        _serverUrl = serverUrl.trimEnd('/')
        _token = token
        _trustedCertSha = trustedCertSha
        context?.let { _appContext = it.applicationContext }
        _service = buildService()
    }

    fun setToken(token: String) { clearHttpCache(); _token = token; _service = buildService() }
    fun clearToken() { clearHttpCache(); _token = null; _service = buildService() }

    /** Drop every cached response (called on logout, 401 and token change). */
    fun clearHttpCache() {
        try { _cache?.evictAll() } catch (_: Exception) {}
    }
    fun setTrustedCert(sha: String?) { _trustedCertSha = sha; _service = buildService() }

    /**
     * GET an article image from the configured server for the WebView, only when the user accepted its
     * certificate (the WebView cannot know that). Null = let the WebView load it itself. The request carries
     * no sign-in token: article authors choose these addresses. Never call on the main thread.
     */
    fun fetchPinned(url: String): okhttp3.Response? {
        if (_trustedCertSha.isNullOrEmpty() || !isArticleFile(url, _serverUrl)) return null
        val client = _files ?: return null
        val response = runCatching {
            client.newCall(okhttp3.Request.Builder().url(url).build()).execute()
        }.getOrNull() ?: return null
        return if (response.isSuccessful) response else { response.close(); null }
    }

    fun service(): ApiService = _service ?: error("ApiClient not initialized")

    private fun isOnline(): Boolean {
        val ctx = _appContext ?: return true
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun buildService(): ApiService {
        val trustManager = FingerprintTrustManager(_trustedCertSha)
        val sslContext = SSLContext.getInstance("TLS").also {
            it.init(null, arrayOf(trustManager), null)
        }

        // Article images only: the pinned certificate check and nothing else (no token, cache or redirects).
        _files = OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        val clientBuilder = OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            // Offline cache (10 MB)
            .apply {
                _appContext?.let { ctx ->
                    val c = _cache ?: Cache(File(ctx.cacheDir, "http_cache"), 10L * 1024 * 1024)
                        .also { _cache = it }
                    cache(c)
                }
            }
            // Serve stale cache when offline
            .addInterceptor { chain ->
                if (isOnline()) return@addInterceptor chain.proceed(chain.request())
                val response = chain.proceed(
                    chain.request().newBuilder().cacheControl(CacheControl.FORCE_CACHE).build()
                )
                // A cache miss while offline comes back as OkHttp's synthetic 504. Surface it as
                // an IOException so callers show "offline" rather than "the server had a problem".
                if (response.code == 504 && response.networkResponse == null && response.cacheResponse == null) {
                    response.close()
                    throw java.io.IOException("Offline and no cached copy available")
                }
                response
            }
            // Only cache GETs for 5 minutes (private) when the server gave no
            // caching directive; never override no-store/private/other server policy.
            .addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                if (chain.request().method == "GET" && response.header("Cache-Control") == null) {
                    response.newBuilder()
                        .header("Cache-Control", "private, max-age=300")
                        .build()
                } else response
            }
            // Auth header
            .addInterceptor { chain ->
                val req = chain.request().newBuilder().apply {
                    _token?.let { addHeader("Authorization", "Bearer $it") }
                }.build()
                chain.proceed(req)
            }
            // A successful write makes every cached GET (ticket/notification/alert lists...)
            // stale, so drop them — otherwise a list reopened within the 5-minute cache window
            // still shows the pre-write state (e.g. a ticket just created, a note just read).
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                if (chain.request().method != "GET" && response.isSuccessful) clearHttpCache()
                response
            }
            // 401 auto-logout
            .addInterceptor { chain ->
                val keepSession = chain.request().header(KEEP_SESSION_HEADER) != null
                val response = chain.proceed(chain.request().newBuilder().removeHeader(KEEP_SESSION_HEADER).build())
                if (response.code == 401 && _token != null && !keepSession) {
                    clearHttpCache()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        onUnauthorized?.invoke()
                    }
                }
                response
            }
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    })
                }
            }

        return Retrofit.Builder()
            .baseUrl("$_serverUrl/api/v1/")
            .client(clientBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
