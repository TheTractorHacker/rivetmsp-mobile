package com.foleyit.itflow.ui.screens.kb

import com.foleyit.itflow.ui.theme.brand
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import com.foleyit.itflow.ui.components.RivetHeader
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.mayLoadInArticle
import com.foleyit.itflow.data.api.KbArticleDetail
import com.foleyit.itflow.data.api.KbMediaUrl
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage
import com.foleyit.itflow.ui.util.fmtDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KbArticleDetailScreen(id: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<KbArticleDetail>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(id) {
        state = runCatching { ApiClient.service().getKbArticle(id) }
    }

    Scaffold(
        topBar = {
            val article = state?.getOrNull()
            RivetHeader(
                title = "Article",
                onBack = { navController.popBackStack() },
                content = if (article == null) null else ({
                    Text(article.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val details = listOfNotNull(
                        article.categoryName, article.clientName,
                        article.updatedAt?.let { "Updated ${fmtDate(it)}" },
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    if (details.isNotEmpty()) {
                        Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.brand.headerMuted)
                    }
                }),
            )
        }
    ) { padding ->
        when (val result = state) {
            null -> Box(Modifier.fillMaxSize().padding(padding)) { LoadingScreen() }
            else -> result.fold(
                onSuccess = { article ->
                    ArticleContent(article, Modifier.fillMaxSize().padding(padding))
                },
                onFailure = {
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        ErrorScreen(userMessage(it)) {
                            scope.launch { state = runCatching { ApiClient.service().getKbArticle(id) } }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ArticleContent(article: KbArticleDetail, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val baseUrl = ApiClient.serverUrl
    val scheme = MaterialTheme.colorScheme
    fun css(c: androidx.compose.ui.graphics.Color) = "#%06X".format(0xFFFFFF and c.toArgb())
    val colors = ArticleColors(
        text = css(scheme.onSurface), background = css(scheme.background), card = css(scheme.surfaceContainerHighest), muted = css(scheme.onSurfaceVariant),
        link = css(scheme.primary), line = css(scheme.outlineVariant), fill = css(scheme.surfaceVariant),
    )
    // The WebView ignores the system text size unless told.
    val textZoom = (LocalDensity.current.fontScale * 100).toInt()

    // Built outside the update lambda so only a real content or theme change reloads the page.
    val html = remember(article, baseUrl, colors) {
        articleDocument(
            content = KbMediaUrl.rewriteContent(article.content ?: "", baseUrl),
            files = article.attachments.orEmpty().map { ArticleFile(it.name, KbMediaUrl.forAttachment(it.url, baseUrl)) },
            colors = colors,
        )
    }
    val loadedDocument = remember { LoadedDocument() }

    AndroidView(
        modifier = modifier,
        factory = {
            WebView(context).apply {
                settings.javaScriptEnabled = false
                // Reflow to the screen width; wide tables and code scroll sideways inside themselves.
                settings.loadWithOverviewMode = false
                settings.useWideViewPort = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                overScrollMode = android.view.View.OVER_SCROLL_NEVER
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        openExternalUrl(context, request.url)
                        return true
                    }
                    // The WebView does not know a certificate the user accepted in the app, so images from
                    // such a server would be blank. Fetch this server's files through the app's client,
                    // which checks the accepted fingerprint.
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                        if (!mayLoadInArticle(request.url.toString(), baseUrl)) {
                            WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                        } else ApiClient.fetchPinned(request.url.toString())?.let { response ->
                            val body = response.body ?: return null
                            val type = body.contentType()
                            WebResourceResponse(type?.let { "${it.type}/${it.subtype}" }, type?.charset()?.name(), body.byteStream())
                        }
                }
            }
        },
        update = { webView ->
            webView.settings.textZoom = textZoom
            // Media links are signed and sent no-store, so reload only when the document changes.
            if (loadedDocument.html != html) {
                webView.loadDataWithBaseURL(baseUrl, html, "text/html", "utf-8", null)
                loadedDocument.html = html
            }
        }
    )
}

/** The document currently showing in the WebView, so an unchanged one is not reloaded. */
private class LoadedDocument {
    var html: String? = null
}

/**
 * Opens an http(s) URL from article HTML or attachments in another app. A signed (`?s=`) link to a server
 * other than the configured one is refused: the signature is a credential.
 */
private fun openExternalUrl(context: Context, uri: Uri?) {
    if (uri == null || uri.scheme?.lowercase() !in setOf("http", "https")) return
    if (KbMediaUrl.wouldLeakCapability(uri.toString(), ApiClient.serverUrl)) {
        android.widget.Toast.makeText(
            context,
            "This link points at a different server, so it was not opened",
            android.widget.Toast.LENGTH_LONG
        ).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No app found to open this link", android.widget.Toast.LENGTH_SHORT).show()
    }
}
