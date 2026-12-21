package com.foleyit.itflow.data.api

/**
 * Repoints Knowledge Base media links at the server this app is configured against.
 *
 * The server sends absolute, HMAC-signed links built from its own `$config_base_url` (captured at install),
 * which may not be the address the user typed. The host is not part of the signature, so swapping the
 * origin keeps the link valid. The `?s=` signature is also the only credential on these requests, so it
 * must never be sent to another server.
 *
 * Left alone on purpose: any URL that is not exactly [ENDPOINT_PATH] (vendor images, `data:` URIs) and
 * CSS `url(...)` inside `style` (a second quoting context around a user-typed value).
 */
object KbMediaUrl {

    /** Matched exactly, not by suffix, so a look-alike path on another host is never pulled onto ours. */
    const val ENDPOINT_PATH = "/agent/kb_media.php"

    /** Tags only: prose may contain an unescaped `src="`, but HTMLPurifier escapes `<` and `>` in text and values. */
    private val START_TAG = Regex("""<[a-zA-Z][^>]*>""")

    /** Both, because the server signs both. Purified HTML always double-quotes attribute values. */
    private val URL_ATTRIBUTE = Regex("""(?i)\b(src|href)\s*=\s*"([^"]*)"""")

    /**
     * Moves media links in article HTML onto [serverUrl]. Only scheme and authority change.
     * [serverUrl] is user-typed, so it is escaped for the attribute it lands in.
     */
    fun rewriteContent(html: String, serverUrl: String): String {
        if (html.isEmpty() || !html.contains(ENDPOINT_PATH)) return html

        val base = escapeForAttribute(serverUrl.trimEnd('/'))
        return START_TAG.replace(html) { tag ->
            if (!tag.value.contains(ENDPOINT_PATH)) {
                tag.value
            } else {
                URL_ATTRIBUTE.replace(tag.value) { attr ->
                    val repointed = repoint(attr.groupValues[2], base)
                    if (repointed == null) attr.value else "${attr.groupValues[1]}=\"$repointed\""
                }
            }
        }
    }

    /** The URL to open for an attachment, or null when opening it would send the signature to another server. */
    fun forAttachment(url: String, serverUrl: String): String? {
        val base = serverUrl.trimEnd('/')
        repoint(url, base)?.let { return it }

        if (wouldLeakCapability(url, base)) return null

        return when {
            url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true) -> url
            url.startsWith("/") -> "$base$url"
            // Anything else glued onto the base could change the host ("@other.host/x").
            else -> null
        }
    }

    /** True when [url] is signed and not on the configured origin. Ask about the final URL, after repointing. */
    fun wouldLeakCapability(url: String, serverUrl: String): Boolean =
        carriesCapabilityToken(url) && !isOnConfiguredOrigin(url, serverUrl.trimEnd('/'))

    /** `<any origin>/agent/kb_media.php?q` becomes `<base>/agent/kb_media.php?q`; null for anything else. */
    private fun repoint(url: String, base: String): String? {
        val pathAndQuery = when {
            url.startsWith("https://", ignoreCase = true) -> afterAuthority(url.substring(8))
            url.startsWith("http://", ignoreCase = true) -> afterAuthority(url.substring(7))
            url.startsWith("//") -> afterAuthority(url.substring(2))
            url.startsWith("/") -> url
            else -> null
        } ?: return null

        // A server installed under a subpath signs "<subpath>/agent/kb_media.php"; only our own subpath is stripped.
        val basePath = afterAuthority(base.substringAfter("://")).orEmpty()
        val rest = if (basePath.isNotEmpty() && pathAndQuery.startsWith("$basePath$ENDPOINT_PATH")) {
            pathAndQuery.substring(basePath.length)
        } else pathAndQuery

        val path = rest.substringBefore('?').substringBefore('#')
        if (path != ENDPOINT_PATH) return null

        return base + rest
    }

    /** Path onwards, or null when the URL has no path. */
    private fun afterAuthority(afterScheme: String): String? {
        val end = afterScheme.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (end < 0 || afterScheme[end] != '/') return null
        return afterScheme.substring(end)
    }

    /** A parameter `s` of exactly 64 hex characters (the server's signature), so that `?s=term` search links still open. */
    private fun carriesCapabilityToken(url: String): Boolean {
        val query = url.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return false
        return query.replace("&amp;", "&").split('&').any { param ->
            param.startsWith("s=") && SIGNATURE.matches(param.substring(2))
        }
    }

    /** `MediaToken::sign()` output: sha256 HMAC, hex. Case-insensitive, since a URL can be retyped. */
    private val SIGNATURE = Regex("""(?i)[0-9a-f]{64}""")

    /** Same scheme and authority. A relative URL counts as ours; a protocol-relative one never does. */
    private fun isOnConfiguredOrigin(url: String, base: String): Boolean {
        val urlOrigin = originOf(url) ?: return url.startsWith("/")
        val baseOrigin = originOf(base) ?: return false
        return urlOrigin == baseOrigin
    }

    /** `scheme://authority` in lower case, or null when there is no authority. */
    private fun originOf(url: String): String? {
        val scheme = when {
            url.startsWith("https://", ignoreCase = true) -> "https"
            url.startsWith("http://", ignoreCase = true) -> "http"
            url.startsWith("//") -> return "//"
            else -> return null
        }
        val rest = url.substringAfter("://")
        val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val authority = if (end < 0) rest else rest.substring(0, end)
        return "$scheme://${authority.lowercase()}"
    }

    /** `&` first, or the other escapes would be escaped again. */
    private fun escapeForAttribute(value: String): String = value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
