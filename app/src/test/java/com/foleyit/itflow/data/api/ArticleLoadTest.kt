package com.foleyit.itflow.data.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** An article must not make the phone fetch from a host its author chose. */
class ArticleLoadTest {
    private val server = "https://host.example"

    @Test
    fun allowsTheServerAndInlineData() {
        assertTrue(mayLoadInArticle("$server/uploads/kb/a.png", server))
        assertTrue(mayLoadInArticle("$server/plugins/x.css", server))
        assertTrue(mayLoadInArticle("data:image/png;base64,AAAA", server))
    }

    @Test
    fun blocksEveryOtherHost() {
        listOf(
            "https://tracker.example/pixel.gif",
            "http://host.example/uploads/a.png",
            "https://host.example:8443/uploads/a.png",
            "https://host.example.evil.test/a.png",
            "file:///data/data/x",
        ).forEach { assertFalse(it, mayLoadInArticle(it, server)) }
    }
}
