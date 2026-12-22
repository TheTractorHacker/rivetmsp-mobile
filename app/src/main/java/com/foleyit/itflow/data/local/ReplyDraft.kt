package com.foleyit.itflow.data.local

import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** An unsent ticket reply. */
data class ReplyDraft(
    val text: String,
    val isPublic: Boolean = false,
    val onsite: Boolean = false,
    val statusId: Int? = null,
)

/**
 * The unsent replies kept on the phone, all of one person on one server.
 *
 * - An expired session leaves them in place. They are only handed out again to the same owner.
 * - A deliberate sign-out, or somebody else signing in, deletes them.
 * - Sending one deletes it, and any not changed for [MAX_AGE_MS] is deleted.
 *
 * [read] and [write] are one value in encrypted storage. It is written field by field, so the
 * minified build cannot change its shape, and reading it never throws. [write]'s second argument is
 * true when something is being removed: that has to be on disk even if the app is closed at once.
 */
class ReplyDrafts(
    private val read: () -> String?,
    private val write: (String, Boolean) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class Saved(val draft: ReplyDraft, val changedAt: Long)

    /** Call at every sign-in, before any draft can be shown. */
    fun signedIn(owner: String) = store(owner, loadFor(owner), removing = true)

    /** A sign-out the person asked for. An expired session must not come here. */
    fun signedOut() = write(SIGNED_OUT, true)

    fun load(owner: String, ticketId: Int): ReplyDraft? = loadFor(owner)[ticketId]?.draft

    /** Null or blank text removes the draft. */
    fun save(owner: String, ticketId: Int, draft: ReplyDraft?) {
        // Nothing stored yet means a session that began before drafts were kept. Anything else must
        // already be this owner's, so a screen still open after a sign-out cannot write one back.
        val stored = read()
        if (stored != null && ownerOf(stored) != owner) return
        val drafts = loadFor(owner)
        var removing = false
        if (draft == null || draft.text.isBlank()) {
            removing = drafts.remove(ticketId) != null
        } else if (drafts[ticketId]?.draft != draft) { // only a change restarts the age
            drafts[ticketId] = Saved(draft, now())
        }
        store(owner, drafts, removing)
    }

    private fun ownerOf(json: String) =
        runCatching { JsonParser.parseString(json).asJsonObject.text("owner") }.getOrNull()

    /** [owner]'s drafts that are still young enough; empty for anybody else. */
    private fun loadFor(owner: String): MutableMap<Int, Saved> {
        val drafts = mutableMapOf<Int, Saved>()
        val root = runCatching { JsonParser.parseString(read().orEmpty()).asJsonObject }.getOrNull() ?: return drafts
        if (root.text("owner") != owner) return drafts
        val tickets = root.get("tickets")?.takeIf { it.isJsonObject }?.asJsonObject ?: return drafts
        for ((key, value) in tickets.entrySet()) {
            val ticketId = key.toIntOrNull() ?: continue
            val json = value.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val text = json.text("text")?.takeIf { it.isNotBlank() } ?: continue
            val changedAt = json.number("changedAt")?.toLong() ?: continue
            if (now() - changedAt > MAX_AGE_MS) continue
            // Anything unclear falls back to an internal note, never a reply to the client.
            drafts[ticketId] = Saved(
                ReplyDraft(text, json.flag("public"), json.flag("onsite"), json.number("statusId")?.toInt()),
                changedAt,
            )
        }
        return drafts
    }

    private fun store(owner: String, drafts: Map<Int, Saved>, removing: Boolean) {
        val tickets = JsonObject()
        for ((ticketId, saved) in drafts) {
            tickets.add(ticketId.toString(), JsonObject().also {
                it.addProperty("text", saved.draft.text)
                it.addProperty("public", saved.draft.isPublic)
                it.addProperty("onsite", saved.draft.onsite)
                saved.draft.statusId?.let { id -> it.addProperty("statusId", id) }
                it.addProperty("changedAt", saved.changedAt)
            })
        }
        val value = JsonObject().also { it.addProperty("owner", owner); it.add("tickets", tickets) }
        write(value.toString(), removing)
    }

    private fun JsonObject.primitive(name: String) = get(name)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
    private fun JsonObject.text(name: String) = primitive(name)?.takeIf { it.isString }?.asString
    private fun JsonObject.number(name: String) = primitive(name)?.takeIf { it.isNumber }?.asNumber
    private fun JsonObject.flag(name: String) = primitive(name)?.let { it.isBoolean && it.asBoolean } == true

    companion object {
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        private const val SIGNED_OUT = "{}"
    }
}
