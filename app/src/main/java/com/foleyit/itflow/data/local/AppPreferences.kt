package com.foleyit.itflow.data.local

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.foleyit.itflow.data.api.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "itflow_prefs")

class AppPreferences(context: Context) {
    private val ctx = context.applicationContext

    companion object {
        val SERVER_URL        = stringPreferencesKey("server_url")
        val USER_NAME         = stringPreferencesKey("user_name")
        val USER_EMAIL        = stringPreferencesKey("user_email")
        val USER_ID           = intPreferencesKey("user_id")
        val USER_TYPE         = intPreferencesKey("user_type")
        val TRUSTED_CERT_SHA  = stringPreferencesKey("trusted_cert_sha")
        val BIOMETRIC_LOCK    = booleanPreferencesKey("biometric_lock")
        val THEME_MODE        = stringPreferencesKey("theme_mode")
        val COLOR_SEED        = stringPreferencesKey("color_seed")
        val NOTIF_PROMPTED    = booleanPreferencesKey("notification_permission_prompted")
        private const val REPLY_DRAFTS = "reply_drafts"
    }

    private fun createSecurePrefs(): android.content.SharedPreferences {
        val masterKey = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            ctx,
            "itflow_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // If the keystore key was invalidated (restore, OS update) the encrypted file is
    // unreadable: reset it and the master key so the user simply signs in again
    // instead of crash-looping.
    private val securePrefs: android.content.SharedPreferences? = try {
        createSecurePrefs()
    } catch (_: Exception) {
        try {
            ctx.deleteSharedPreferences("itflow_secure")
            val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            runCatching { ks.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS) }
            createSecurePrefs()
        } catch (_: Exception) {
            // Last resort: no token persistence (user signs in each launch); never plaintext.
            null
        }
    }

    val serverUrl: Flow<String>        = ctx.dataStore.data.map { it[SERVER_URL] ?: "" }
    val userName: Flow<String?>        = ctx.dataStore.data.map { it[USER_NAME] }
    val userEmail: Flow<String?>       = ctx.dataStore.data.map { it[USER_EMAIL] }
    val trustedCertSha: Flow<String?>  = ctx.dataStore.data.map { it[TRUSTED_CERT_SHA] }
    val biometricLock: Flow<Boolean>   = ctx.dataStore.data.map { it[BIOMETRIC_LOCK] ?: false }
    // "system" (follow device setting), "light", or "dark" — never Material You dynamic/
    // wallpaper-derived color, always one of the fixed brand seeds below.
    val themeMode: Flow<String>        = ctx.dataStore.data.map { it[THEME_MODE] ?: "system" }
    // One of ColorSeed's ids ("foleyit"/"teal"/"sunset"/"forest"/"violet"); "foleyit" is default.
    val colorSeed: Flow<String>        = ctx.dataStore.data.map { it[COLOR_SEED] ?: "foleyit" }

    // Whether we have already shown the Android 13+ POST_NOTIFICATIONS prompt (ask once, not on every launch).
    val notificationPrompted: Flow<Boolean> = ctx.dataStore.data.map { it[NOTIF_PROMPTED] ?: false }

    val authToken: Flow<String?> = flow {
        emit(securePrefs?.getString("auth_token", null))
    }

    suspend fun saveServerUrl(url: String) {
        val new = url.trimEnd('/')
        val old = ctx.dataStore.data.first()[SERVER_URL]
        if (!old.isNullOrEmpty() && old != new) com.foleyit.itflow.crash.CrashReporter.discardPending(ctx)
        ctx.dataStore.edit { it[SERVER_URL] = new }
    }

    suspend fun saveAuthData(token: String, user: UserInfo) {
        securePrefs?.edit()?.putString("auth_token", token)?.apply()
        // Before the person is recorded as signed in, so nobody else's draft can be shown to them.
        val owner = "${user.id}@${ctx.dataStore.data.first()[SERVER_URL]}"
        drafts?.signedIn(owner)
        WorkClock.show(owner)
        ctx.dataStore.edit {
            it[USER_NAME]  = user.name
            it[USER_EMAIL] = user.email
            it[USER_ID]    = user.id
            it[USER_TYPE]  = user.type
        }
    }

    // Reply drafts hold ticket text, so they sit in the encrypted file. Without that file there is
    // nowhere safe to put them, and they stay in memory only. See [ReplyDrafts] for who keeps them.
    private val drafts: ReplyDrafts? = securePrefs?.let { prefs ->
        ReplyDrafts(
            read = { runCatching { prefs.getString(REPLY_DRAFTS, null) }.getOrNull() },
            write = { value, removing ->
                val editor = prefs.edit().putString(REPLY_DRAFTS, value)
                if (removing) editor.commit() else editor.apply()
            },
        )
    }

    /** Who drafts belong to right now: person and server. Null when nobody is signed in. */
    suspend fun replyDraftOwner(): String? =
        ctx.dataStore.data.first().let { data -> data[USER_ID]?.let { "$it@${data[SERVER_URL]}" } }

    fun loadReplyDraft(owner: String, ticketId: Int): ReplyDraft? = drafts?.load(owner, ticketId)

    fun saveReplyDraft(owner: String, ticketId: Int, draft: ReplyDraft?) {
        drafts?.save(owner, ticketId, draft)
    }

    /**
     * Sign out. [keepDrafts] is only for a session the server ended (401): the person did not ask to
     * leave, so their unsent replies wait, unseen, for them to sign in again.
     */
    suspend fun clearAuth(keepDrafts: Boolean = false) {
        securePrefs?.edit()?.remove("auth_token")?.apply()
        if (!keepDrafts) drafts?.signedOut()
        // The home screen widget must not keep showing the signed-out account's ticket counts.
        ctx.getSharedPreferences("widget_cache", Context.MODE_PRIVATE).edit().clear().apply()
        runCatching { com.foleyit.itflow.widget.TicketCountWidget().updateAll(ctx) }
        WorkClock.show(null)
        ctx.dataStore.edit {
            it.remove(USER_NAME)
            it.remove(USER_EMAIL)
            it.remove(USER_ID)
            it.remove(USER_TYPE)
        }
    }

    suspend fun saveTrustedCert(sha256: String) {
        ctx.dataStore.edit { it[TRUSTED_CERT_SHA] = sha256 }
    }

    suspend fun clearTrustedCert() {
        ctx.dataStore.edit { it.remove(TRUSTED_CERT_SHA) }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        ctx.dataStore.edit { it[BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setThemeMode(mode: String) {
        ctx.dataStore.edit { it[THEME_MODE] = mode }
    }

    suspend fun setColorSeed(seed: String) {
        ctx.dataStore.edit { it[COLOR_SEED] = seed }
    }

    suspend fun setNotificationPrompted() {
        ctx.dataStore.edit { it[NOTIF_PROMPTED] = true }
    }
}
