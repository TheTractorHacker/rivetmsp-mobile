package com.foleyit.itflow.ui.screens.kb

/** One attachment row. [url] is null when the app will not open it (it points at another server). */
data class ArticleFile(val name: String, val url: String?)

/** CSS colors, as `#RRGGBB`, taken from the app theme. */
data class ArticleColors(
    val text: String, val background: String, val muted: String,
    val link: String, val line: String, val fill: String, val card: String,
)

private fun escapeHtml(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/**
 * The whole article page: title, details, body and attachments scroll together.
 * [content] is server-purified HTML; every other string is plain text and is escaped here.
 */
fun articleDocument(
    title: String, details: String, content: String, files: List<ArticleFile>, colors: ArticleColors,
): String {
    val body = content.ifBlank { "<p class=\"meta\">This article has no content.</p>" }
    val attachments = if (files.isEmpty()) "" else files.joinToString("", "<h2 class=\"files\">Attachments</h2>") { f ->
        val name = escapeHtml(f.name)
        val icon = "<span class=\"ico\">&#9776;</span>"
        if (f.url != null) "<a class=\"file\" href=\"${escapeHtml(f.url)}\">$icon<span>$name<br><small>Tap to open</small></span></a>"
        else "<div class=\"file\">$icon<span>$name<br><small>Not available: this link points at another server</small></span></div>"
    }
    return """<html><head>
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<style>
body { margin: 0; padding: 14px 14px 40px; background: ${colors.background}; color: ${colors.text};
       font: 16px/1.6 Roboto, sans-serif; overflow-wrap: anywhere; }
.article { background: ${colors.card}; border-radius: 18px; padding: 16px 16px 4px; margin: 0 0 14px; }
h1.title { font-size: 1.5em; line-height: 1.25; margin: 0 0 .25em; }
.meta { color: ${colors.muted}; font-size: .85em; margin: 0 0 1.25em; }
h1, h2, h3, h4 { line-height: 1.25; margin: 1.4em 0 .5em; }
h2 { font-size: 1.25em; } h3 { font-size: 1.1em; }
p { margin: 0 0 1em; } ul, ol { padding-left: 1.4em; margin: 0 0 1em; } li { margin: .35em 0; }
a { color: ${colors.link}; }
img, video, iframe { max-width: 100%; height: auto; border-radius: 8px; }
blockquote { margin: 1em 0; padding: .1em 1em; border-left: 3px solid ${colors.line}; color: ${colors.muted}; }
hr { border: 0; border-top: 1px solid ${colors.line}; margin: 1.5em 0; }
pre, code { background: ${colors.fill}; border-radius: 6px; font-family: monospace; font-size: .9em; }
code { padding: .1em .35em; }
pre { padding: 12px; overflow-x: auto; white-space: pre; } pre code { padding: 0; background: none; }
table { display: block; overflow-x: auto; border-collapse: collapse; max-width: 100%; margin: 0 0 1em; }
td, th { border: 1px solid ${colors.line}; padding: 8px 10px; text-align: left; overflow-wrap: normal; word-wrap: normal; }
th { background: ${colors.fill}; }
h2.files { font-size: 1em; margin-top: 2em; }
.file { display: flex; align-items: center; gap: 12px; padding: 14px; margin: 0 0 10px; background: ${colors.card}; border-radius: 18px; text-decoration: none; }
.file small { color: ${colors.muted}; }
.ico { flex: none; width: 44px; height: 44px; line-height: 44px; text-align: center; border-radius: 12px; background: ${colors.fill}; }
</style></head><body>
<div class="article">
<h1 class="title">${escapeHtml(title)}</h1>
<p class="meta">${escapeHtml(details)}</p>
$body
</div>
$attachments
</body></html>"""
}
