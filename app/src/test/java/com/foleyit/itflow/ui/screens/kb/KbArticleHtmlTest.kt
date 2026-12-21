package com.foleyit.itflow.ui.screens.kb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KbArticleHtmlTest {
    private val colors = ArticleColors("#000000", "#FFFFFF", "#555555", "#0000FF", "#CCCCCC", "#EEEEEE")

    @Test
    fun `title, details and attachment text cannot add markup`() {
        val html = articleDocument(
            "<img src=x>", "a<b", "<p>body</p>",
            listOf(ArticleFile("<i>n</i>", "https://h/\"><script>"), ArticleFile("off", null)), colors,
        )
        assertTrue(html.contains("&lt;img src=x&gt;"))
        assertTrue(html.contains("a&lt;b"))
        assertTrue(html.contains("&lt;i&gt;n&lt;/i&gt;"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("<p>body</p>"))
        assertTrue(html.contains("Not available"))
    }

    @Test
    fun `an empty article says so and shows no attachments heading`() {
        val html = articleDocument("t", "", "", emptyList(), colors)
        assertTrue(html.contains("no content"))
        assertFalse(html.contains("Attachments"))
    }
}
