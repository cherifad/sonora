// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The DroppedNeedle link, kept apart from the Subsonic credentials: the same server can be
 * reached with a different account, and unlinking requests must not stop playback.
 *
 * The companion token is a bearer credential with the account's full reach, so it lives in
 * EncryptedSharedPreferences. The password is never stored — it is used once, then replaced by
 * that token.
 */
object DroppedNeedleSettings {
    private const val SECURE_PREFS = "droppedneedle_secure"
    private const val MASTER_KEY = "sonora_droppedneedle"
    private const val KEY_URL = "baseUrl"
    private const val KEY_TOKEN = "token"
    private const val KEY_SESSION = "sessionId"
    private const val KEY_EXPIRES = "expiresAt"
    private const val KEY_ACCOUNT = "account"
    private const val KEY_ROLE = "role"

    data class Link(
        val baseUrl: String,
        val token: String,
        val sessionId: String?,
        val expiresAt: Long?,
        /** Display name of the account the token belongs to, for Settings. */
        val accountName: String?,
        /** `admin`, `trusted` or `user`: what the account may do on the server. */
        val role: String? = null,
    ) {
        val canUpgrade: Boolean get() = role == "admin" || role == "trusted"

        fun config(): DroppedNeedleConfig = DroppedNeedleConfig(baseUrl, token)
    }

    @Volatile
    private var cached: SharedPreferences? = null

    private val _changes = MutableStateFlow(0L)

    /** Bumps whenever the link is saved or cleared, so screens holding a read refresh it. */
    val changes: StateFlow<Long> = _changes

    fun load(context: Context): Link? {
        val prefs = prefs(context)
        val url = prefs.getString(KEY_URL, null)?.takeIf { it.isNotBlank() } ?: return null
        val token = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        return Link(
            baseUrl = url,
            token = token,
            sessionId = prefs.getString(KEY_SESSION, null)?.takeIf { it.isNotBlank() },
            expiresAt = prefs.getLong(KEY_EXPIRES, 0L).takeIf { it > 0 },
            accountName = prefs.getString(KEY_ACCOUNT, null)?.takeIf { it.isNotBlank() },
            role = prefs.getString(KEY_ROLE, null)?.takeIf { it.isNotBlank() },
        )
    }

    fun save(context: Context, link: Link) {
        prefs(context).edit()
            .putString(KEY_URL, link.baseUrl.trim().trimEnd('/') + "/")
            .putString(KEY_TOKEN, link.token)
            .putString(KEY_ACCOUNT, link.accountName)
            .putString(KEY_ROLE, link.role)
            .apply {
                if (link.sessionId != null) putString(KEY_SESSION, link.sessionId) else remove(KEY_SESSION)
                if (link.expiresAt != null) putLong(KEY_EXPIRES, link.expiresAt) else remove(KEY_EXPIRES)
            }
            .apply()
        _changes.value++
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        cached = null
        _changes.value++
    }

    private fun prefs(context: Context): SharedPreferences {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val app = context.applicationContext
            val secure = runCatching {
                EncryptedSharedPreferences.create(
                    SECURE_PREFS,
                    MASTER_KEY,
                    app,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            }.getOrNull()
            // A Keystore that cannot be opened (an unusual device) must not take requests down
            // with it; the token is only as sensitive as the account's request history.
            return (secure ?: app.getSharedPreferences("${SECURE_PREFS}_plain", Context.MODE_PRIVATE))
                .also { cached = it }
        }
    }
}
