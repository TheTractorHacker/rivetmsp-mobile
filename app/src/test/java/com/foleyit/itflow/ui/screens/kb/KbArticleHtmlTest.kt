package com.foleyit.itflow.ui.screens.kb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KbArticleHtmlTest {
    private val colors = ArticleColors("#000000", "#FFFFFF", "#555555", "#0000FF", "#CCCCCC", "#EEEEEE", "#FEFEFE")

    @Test
    fun `attachment text cannot add markup`() {
        val html = articleDocument(
            "<p>body</p>",
            listOf(ArticleFile("<i>n</i>", "https://h/\"><script>"), ArticleFile("off", null)), colors,
        )
        assertTrue(html.contains("&lt;i&gt;n&lt;/i&gt;"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("<p>body</p>"))
        assertTrue(html.contains("Not available"))
    }

    @Test
    fun `an empty article says so and shows no attachments heading`() {
        val html = articleDocument("", emptyList(), colors)
        assertTrue(html.contains("no content"))
        assertFalse(html.contains("Attachments"))
    }

    @Test
    fun `the body sits on a card in the theme colours, attachments below it`() {
        val html = articleDocument("<p>body</p>", listOf(ArticleFile("f", "https://h/f")), colors)
        assertTrue(html.contains(".article { background: #FEFEFE"))
        assertTrue(html.contains("color: #000000"))
        val card = html.substringAfter("<div class=\"article\">").substringBefore("</div>")
        assertTrue(card.contains("<p>body</p>"))
        assertFalse(card.contains("Attachments"))
        // The title is drawn in the screen header, not in the page.
        assertFalse(html.contains("<h1"))
        assertTrue(html.substringAfter("Attachments").contains("<small>Tap to open</small>"))
    }
}
