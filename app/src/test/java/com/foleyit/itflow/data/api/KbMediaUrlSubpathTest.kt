package com.foleyit.itflow.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KbMediaUrlSubpathTest {
    private val sig = "a".repeat(64)
    private val server = "https://host.example/itflow"

    @Test
    fun `a subpath install is repointed when the server signs another host name`() {
        assertEquals(
            "$server/agent/kb_media.php?att=7&s=$sig",
            KbMediaUrl.forAttachment("https://old.example/itflow/agent/kb_media.php?att=7&s=$sig", server),
        )
    }

    @Test
    fun `another subpath on another host is still refused`() {
        assertNull(KbMediaUrl.forAttachment("https://old.example/other/agent/kb_media.php?att=7&s=$sig", server))
    }

    @Test
    fun `a relative link without a leading slash is refused`() {
        assertNull(KbMediaUrl.forAttachment("@evil.example/x", "https://host.example"))
        assertNull(KbMediaUrl.forAttachment(".evil.example/x", "https://host.example"))
        assertNull(KbMediaUrl.forAttachment("uploads/kb/1/a.pdf", "https://host.example"))
    }
}
