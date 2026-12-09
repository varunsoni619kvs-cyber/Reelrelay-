package com.example.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reelrelay_security_vault"
)

data class SecuritySettings(
    val vaultLockEnabled: Boolean = false,
    val screenPrivacyEnabled: Boolean = true,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
) {
    fun remainingLockoutSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val diff = lockoutUntilEpochMs - nowMs
        return if (diff > 0) (diff + 999L) / 1000L else 0L
    }
}

sealed interface UnlockOutcome {
    data object Unlocked : UnlockOutcome
    data class LockedOut(val remainingSeconds: Long) : UnlockOutcome
    data class InvalidPasscode(val failedAttempts: Int, val lockoutSeconds: Long) : UnlockOutcome
}

class SecurityVaultStore(private val context: Context) {

    private object Keys {
        val VAULT_LOCK_ENABLED = booleanPreferencesKey("vault_lock_enabled")
        val SCREEN_PRIVACY_ENABLED = booleanPreferencesKey("screen_privacy_enabled")
        val PASSCODE_SALT = stringPreferencesKey("passcode_salt")
        val PASSCODE_HASH = stringPreferencesKey("passcode_hash")
        val PASSCODE_ITERATIONS = intPreferencesKey("passcode_iterations")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL_MS = longPreferencesKey("lockout_until_ms")
    }

    val settingsFlow: Flow<SecuritySettings> = context.applicationContext.securityDataStore.data.map { prefs ->
        SecuritySettings(
            vaultLockEnabled = prefs[Keys.VAULT_LOCK_ENABLED] ?: false,
            screenPrivacyEnabled = prefs[Keys.SCREEN_PRIVACY_ENABLED] ?: true,
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilEpochMs = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L
        )
    }

    suspend fun setScreenPrivacyEnabled(enabled: Boolean) {
        context.applicationContext.securityDataStore.edit { prefs ->
            prefs[Keys.SCREEN_PRIVACY_ENABLED] = enabled
        }
    }

    suspend fun enableVaultPasscode(passcode: String): Result<Unit> {
        val strengthError = PasscodeHasher.validatePasscodeStrength(passcode)
        if (strengthError != null) {
            return Result.failure(IllegalArgumentException(strengthError))
        }
        val hashed = PasscodeHasher.hashPasscode(passcode.trim())
        context.applicationContext.securityDataStore.edit { prefs ->
            prefs[Keys.PASSCODE_SALT] = hashed.saltHex
            prefs[Keys.PASSCODE_HASH] = hashed.hashHex
            prefs[Keys.PASSCODE_ITERATIONS] = hashed.iterations
            prefs[Keys.VAULT_LOCK_ENABLED] = true
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_MS] = 0L
        }
        return Result.success(Unit)
    }

    suspend fun disableVaultPasscode() {
        context.applicationContext.securityDataStore.edit { prefs ->
            prefs.remove(Keys.PASSCODE_SALT)
            prefs.remove(Keys.PASSCODE_HASH)
            prefs.remove(Keys.PASSCODE_ITERATIONS)
            prefs[Keys.VAULT_LOCK_ENABLED] = false
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun verifyPasscode(
        candidate: String,
        nowMs: Long = System.currentTimeMillis()
    ): UnlockOutcome {
        val prefs = context.applicationContext.securityDataStore.data.first()
        val lockoutUntil = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L
        if (lockoutUntil > nowMs) {
            return UnlockOutcome.LockedOut(((lockoutUntil - nowMs) + 999L) / 1000L)
        }

        val salt = prefs[Keys.PASSCODE_SALT].orEmpty()
        val hash = prefs[Keys.PASSCODE_HASH].orEmpty()
        val iterations = prefs[Keys.PASSCODE_ITERATIONS] ?: PasscodeHashRecord.DEFAULT_ITERATIONS
        val record = PasscodeHashRecord(saltHex = salt, hashHex = hash, iterations = iterations)

        return if (PasscodeHasher.verifyPasscode(candidate.trim(), record)) {
            context.applicationContext.securityDataStore.edit { mutable ->
                mutable[Keys.FAILED_ATTEMPTS] = 0
                mutable[Keys.LOCKOUT_UNTIL_MS] = 0L
            }
            UnlockOutcome.Unlocked
        } else {
            val failures = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            val lockoutMs = PasscodeHasher.computeLockoutDurationMs(failures)
            val newLockoutUntil = if (lockoutMs > 0) nowMs + lockoutMs else 0L
            context.applicationContext.securityDataStore.edit { mutable ->
                mutable[Keys.FAILED_ATTEMPTS] = failures
                mutable[Keys.LOCKOUT_UNTIL_MS] = newLockoutUntil
            }
            UnlockOutcome.InvalidPasscode(
                failedAttempts = failures,
                lockoutSeconds = if (lockoutMs > 0) lockoutMs / 1000L else 0L
            )
        }
    }
}
