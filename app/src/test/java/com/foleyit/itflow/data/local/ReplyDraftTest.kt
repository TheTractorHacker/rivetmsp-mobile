package com.foleyit.itflow.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ReplyDraftTest {

    private var stored: String? = null
    private var time = 1_000_000L
    private val drafts = ReplyDrafts({ stored }, { value, _ -> stored = value }, { time })

    private val alex = "3@https://msp.example"
    private val sam = "4@https://msp.example"
    private val reply = ReplyDraft("Line one\n\"two\"", isPublic = true, onsite = true, statusId = 4)

    private fun write() {
        drafts.signedIn(alex)
        drafts.save(alex, 103, reply)
    }

    @Test
    fun `an expired session then the same person gets the draft back`() {
        write()
        // A 401 calls nothing here.
        drafts.signedIn(alex)
        assertEquals(reply, drafts.load(alex, 103))
    }

    @Test
    fun `an expired session then another person never sees it, and it is deleted`() {
        write()
        assertNull(drafts.load(sam, 103))
        drafts.signedIn(sam)
        assertNull(drafts.load(sam, 103))
        drafts.signedIn(alex)
        assertNull(drafts.load(alex, 103))
    }

    @Test
    fun `the same user number on another server is another person`() {
        write()
        drafts.signedIn("3@https://other.example")
        assertNull(drafts.load(alex, 103))
    }

    @Test
    fun `a deliberate sign-out deletes`() {
        write()
        drafts.signedOut()
        assertFalse(stored!!.contains("Line one"))
        drafts.signedIn(alex)
        assertNull(drafts.load(alex, 103))
    }

    @Test
    fun `a screen still open after sign-out cannot write the draft back`() {
        write()
        drafts.signedOut()
        drafts.save(alex, 103, reply.copy(text = "typed on"))
        assertNull(drafts.load(alex, 103))
        drafts.signedIn(alex)
        assertNull(drafts.load(alex, 103))
    }

    @Test
    fun `a sent draft is gone and the others stay`() {
        write()
        drafts.save(alex, 109, ReplyDraft("other"))
        drafts.save(alex, 103, null)
        assertNull(drafts.load(alex, 103))
        assertEquals(ReplyDraft("other"), drafts.load(alex, 109))
    }

    @Test
    fun `a draft is deleted seven days after its last change`() {
        write()
        time += ReplyDrafts.MAX_AGE_MS
        drafts.save(alex, 103, reply) // opening the ticket saves it again, unchanged
        assertEquals(reply, drafts.load(alex, 103))
        time += 1
        assertNull(drafts.load(alex, 103))
    }

    @Test
    fun `a session from before this version can save without signing in again`() {
        drafts.save(alex, 103, reply)
        assertEquals(reply, drafts.load(alex, 103))
    }

    @Test
    fun `an unknown choice is an internal note`() {
        stored = """{"owner":"$alex","tickets":{"103":{"text":"t","public":"true","onsite":1,"statusId":"4","changedAt":$time}}}"""
        assertEquals(ReplyDraft("t"), drafts.load(alex, 103))
    }

    @Test
    fun `what cannot be read is no draft, never an exception`() {
        for (json in listOf(null, "", "{not json", "[]", "7", """{"owner":"$alex","tickets":[]}""",
            """{"owner":"$alex","tickets":{"x":{},"103":5,"104":{"text":5},"105":{"text":"t"}}}""")) {
            stored = json
            for (ticket in 103..105) assertNull(json, drafts.load(alex, ticket))
        }
    }
}
