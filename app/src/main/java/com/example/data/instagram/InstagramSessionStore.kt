package com.example.data.instagram

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.InstagramSession
import com.example.security.TokenVaultCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.instagramDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reelrelay_instagram_session"
)

class InstagramSessionStore(
    private val context: Context,
    private val crypto: TokenVaultCrypto = TokenVaultCrypto()
) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("ig_access_token_enc")
        val USER_ID = stringPreferencesKey("ig_user_id")
        val USERNAME = stringPreferencesKey("ig_username")
        val ACCOUNT_TYPE = stringPreferencesKey("ig_account_type")
        val LAST_SYNC_MS = longPreferencesKey("ig_last_sync_ms")
    }

    val sessionFlow: Flow<InstagramSession> = context.applicationContext.instagramDataStore.data.map { prefs ->
        val rawStored = prefs[Keys.ACCESS_TOKEN].orEmpty()
        val decryptedToken = if (rawStored.isBlank()) {
            ""
        } else {
            crypto.decrypt(rawStored).orEmpty()
        }
        InstagramSession(
            accessToken = decryptedToken,
            instagramUserId = prefs[Keys.USER_ID].orEmpty(),
            instagramUsername = prefs[Keys.USERNAME].orEmpty(),
            accountType = prefs[Keys.ACCOUNT_TYPE].orEmpty(),
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: 0L
        )
    }

    suspend fun saveSession(session: InstagramSession) {
        val encryptedToken = if (session.accessToken.isBlank()) {
            ""
        } else {
            crypto.encrypt(session.accessToken)
        }
        context.applicationContext.instagramDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = encryptedToken
            prefs[Keys.USER_ID] = session.instagramUserId
            prefs[Keys.USERNAME] = session.instagramUsername
            prefs[Keys.ACCOUNT_TYPE] = session.accountType
            prefs[Keys.LAST_SYNC_MS] = session.lastSyncEpochMs
        }
    }

    suspend fun updateLastSync(timestampMs: Long) {
        context.applicationContext.instagramDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_MS] = timestampMs
        }
    }

    suspend fun clearSession() {
        context.applicationContext.instagramDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
