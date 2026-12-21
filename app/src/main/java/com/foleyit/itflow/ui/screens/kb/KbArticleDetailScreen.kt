package com.foleyit.itflow.ui.screens.kb

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.KbArticleDetail
import com.foleyit.itflow.data.api.KbMediaUrl
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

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
            TopAppBar(
                title = { Text(state?.getOrNull()?.title ?: "Article") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                    }
                }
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
    val text = css(scheme.onSurface); val bg = css(scheme.surface); val muted = css(scheme.onSurfaceVariant)
    val link = css(scheme.primary); val line = css(scheme.outlineVariant); val codeBg = css(scheme.surfaceVariant)

    // Built outside the update lambda so only a real content or theme change reloads the page.
    val articleHtml = remember(article.content, baseUrl, text, bg) {
        articleDocument(
            KbMediaUrl.rewriteContent(article.content ?: "", baseUrl),
            text = text, bg = bg, muted = muted, link = link, line = line, codeBg = codeBg,
        )
    }
    val loadedDocument = remember { LoadedDocument() }

    Column(modifier) {
        article.categoryName?.let { category ->
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        category,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = {
                WebView(context).apply {
                    settings.javaScriptEnabled = false
                    // Reflow to the screen width instead of zooming a desktop-width page out; wide tables and code scroll sideways inside themselves.
                    settings.loadWithOverviewMode = false
                    settings.useWideViewPort = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    overScrollMode = android.view.View.OVER_SCROLL_NEVER
                    isVerticalScrollBarEnabled = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            openExternalUrl(context, request.url)
                            return true
                        }
                    }
                }
            },
            update = { webView ->
                // Media links are signed and point at the configured server (KbMediaUrl). Load only when the
                // document changes: the server sends no-store, so every load downloads every image again.
                if (loadedDocument.html != articleHtml) {
                    webView.loadDataWithBaseURL(baseUrl, articleHtml, "text/html", "utf-8", null)
                    loadedDocument.html = articleHtml
                }
            }
        )

        if (!article.attachments.isNullOrEmpty()) {
            HorizontalDivider()
            Column(Modifier.padding(12.dp)) {
                Text("Attachments", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                article.attachments.forEach { att ->
                    // Signed link opened in another app. Null = it names another server, so opening is disabled.
                    val url = KbMediaUrl.forAttachment(att.url, baseUrl)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.AttachFile, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(att.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(
                            onClick = { url?.let { openExternalUrl(context, Uri.parse(it)) } },
                            enabled = url != null
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.OpenInNew,
                                if (url != null) "Open" else "Not available: this link points at another server"
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The document currently showing in the WebView, so an unchanged one is not reloaded. */
private class LoadedDocument {
    var html: String? = null
}

/** Wraps already-rewritten article HTML in the viewport and theme colors this screen shows it with. */
private fun articleDocument(
    content: String, text: String, bg: String, muted: String, link: String, line: String, codeBg: String,
): String = """
    <html><head>
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <style>
        html { -webkit-text-size-adjust: 100%; }
        body { margin: 0; padding: 4px 18px 40px; background: $bg; color: $text;
               font: 16px/1.65 -apple-system, Roboto, 'Segoe UI', sans-serif; word-wrap: break-word; overflow-wrap: anywhere; }
        h1, h2, h3, h4 { line-height: 1.25; margin: 1.4em 0 .5em; font-weight: 650; }
        h1 { font-size: 1.55em; } h2 { font-size: 1.3em; } h3 { font-size: 1.1em; }
        p { margin: 0 0 1em; } ul, ol { padding-left: 1.4em; margin: 0 0 1em; } li { margin: .25em 0; }
        a { color: $link; }
        img, video, iframe { max-width: 100%; height: auto; border-radius: 8px; }
        blockquote { margin: 1em 0; padding: .1em 1em; border-left: 3px solid $line; color: $muted; }
        hr { border: 0; border-top: 1px solid $line; margin: 1.5em 0; }
        pre, code { background: $codeBg; border-radius: 6px; font-family: monospace; font-size: .9em; }
        code { padding: .1em .35em; }
        pre { padding: 12px; overflow-x: auto; white-space: pre; } pre code { padding: 0; background: none; }
        table { display: block; overflow-x: auto; border-collapse: collapse; max-width: 100%; margin: 0 0 1em; }
        td, th { border: 1px solid $line; padding: 6px 10px; text-align: left; overflow-wrap: normal; word-wrap: normal; }
        th { background: $codeBg; }
    </style>
    </head><body>$content</body></html>
""".trimIndent()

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
