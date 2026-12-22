package com.foleyit.itflow.data.api

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Whether [url] is a file a Knowledge Base article legitimately shows from [serverUrl]: the signed media
 * endpoint or something under `/uploads/`. Checked on the parsed URL, so `..` cannot walk elsewhere.
 */
fun isArticleFile(url: String, serverUrl: String): Boolean {
    val u = url.toHttpUrlOrNull() ?: return false
    val s = serverUrl.toHttpUrlOrNull() ?: return false
    if (u.scheme != s.scheme || u.host != s.host || u.port != s.port) return false
    val base = s.pathSegments.filter { it.isNotEmpty() }
    if (u.pathSegments.take(base.size) != base) return false
    val path = u.pathSegments.drop(base.size)
    // Segments are percent-decoded here, so an encoded slash or backslash shows up inside one.
    if (path.any { it == ".." || '/' in it || '\\' in it }) return false
    return path == listOf("agent", "kb_media.php") || (path.size > 1 && path[0] == "uploads")
}
