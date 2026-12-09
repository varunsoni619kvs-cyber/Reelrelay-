package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasscodeHashRecord(
    val saltHex: String,
    val hashHex: String,
    val iterations: Int = DEFAULT_ITERATIONS
) {
    companion object {
        const val DEFAULT_ITERATIONS = 120_000
    }
}

object PasscodeHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256
    private val secureRandom = SecureRandom()

    fun validatePasscodeStrength(passcode: String): String? {
        val trimmed = passcode.trim()
        return when {
            trimmed.length < 6 -> "Use at least 6 digits or characters for your Vault Passcode."
            trimmed.length > 64 -> "Passcode must be 64 characters or fewer."
            trimmed.toSet().size <= 1 -> "Avoid repeating a single character (e.g., 111111)."
            trimmed in setOf("123456", "654321", "000000", "12345678", "password") ->
                "Choose a stronger passcode that cannot be easily guessed."
            else -> null
        }
    }

    fun hashPasscode(
        passcode: String,
        iterations: Int = PasscodeHashRecord.DEFAULT_ITERATIONS
    ): PasscodeHashRecord {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = deriveKey(passcode.toCharArray(), salt, iterations)
        return PasscodeHashRecord(
            saltHex = bytesToHex(salt),
            hashHex = bytesToHex(derived),
            iterations = iterations
        )
    }

    fun verifyPasscode(passcode: String, record: PasscodeHashRecord): Boolean {
        if (record.saltHex.isBlank() || record.hashHex.isBlank()) return false
        val salt = hexToBytes(record.saltHex) ?: return false
        val expectedHash = hexToBytes(record.hashHex) ?: return false
        val candidateHash = deriveKey(passcode.toCharArray(), salt, record.iterations)
        return MessageDigest.isEqual(candidateHash, expectedHash)
    }

    fun computeLockoutDurationMs(consecutiveFailures: Int): Long = when {
        consecutiveFailures >= 10 -> 15L * 60L * 1000L // 15 minutes
        consecutiveFailures >= 8 -> 5L * 60L * 1000L   // 5 minutes
        consecutiveFailures >= 5 -> 30L * 1000L        // 30 seconds
        else -> 0L
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { idx ->
                hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        } catch (_: Exception) {
            null
        }
    }
}
