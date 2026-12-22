package com.foleyit.itflow.data.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleFilesTest {
    private val server = "https://host.example:8445"

    @Test
    fun `media endpoint and uploads of the configured server are allowed`() {
        assertTrue(isArticleFile("$server/agent/kb_media.php?att=1&s=x", server))
        assertTrue(isArticleFile("$server/uploads/kb/3/a.png", server))
        assertTrue(isArticleFile("https://host.example/itflow/uploads/a.png", "https://host.example/itflow"))
    }

    @Test
    fun `everything else is refused`() {
        listOf(
            "$server/api/v1/credentials/1",
            "$server/uploads/../api/v1/me",
            "$server/uploads/%2e%2e/api/v1/me",
            "$server/uploads/..%2Fapi/v1/me",
            "$server/uploads/..%5Capi",
            "$server/agent/post.php?x=1",
            "$server/uploads",
            "https://host.example/uploads/a.png",
            "http://host.example:8445/uploads/a.png",
            "https://host.example.evil.test:8445/uploads/a.png",
            "https://host.example:8445@evil.test/uploads/a.png",
        ).forEach { assertFalse(it, isArticleFile(it, server)) }
        assertFalse(isArticleFile("https://host.example/uploads/a.png", "https://host.example/itflow"))
    }
}
