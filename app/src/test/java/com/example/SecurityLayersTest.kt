package com.example

import com.example.security.PasscodeHasher
import com.example.security.SecurityValidator
import com.example.security.TokenVaultCrypto
import com.example.security.VaultKeyProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.SecretKey

class SecurityLayersTest {

    private fun testCrypto(): TokenVaultCrypto {
        val inMemoryKey: SecretKey = TokenVaultCrypto.generateRandomAes256Key()
        return TokenVaultCrypto(
            keyProvider = object : VaultKeyProvider {
                override fun getOrCreateKey(): SecretKey = inMemoryKey
            },
            base64Encode = { bytes -> Base64.getEncoder().encodeToString(bytes) },
            base64Decode = { encoded -> Base64.getDecoder().decode(encoded) }
        )
    }

    @Test
    fun `AES-256-GCM token vault encrypts with random IV, decrypts accurately, and detects tampering`() {
        val crypto = testCrypto()
        val rawToken = "IGQVJXYz1234567890_SECRET_TOKEN_SAMPLE"

        val cipher1 = crypto.encrypt(rawToken)
        val cipher2 = crypto.encrypt(rawToken)

        assertTrue(crypto.isEncryptedPayload(cipher1))
        assertNotEquals("Each encryption must use a fresh random IV", cipher1, cipher2)
        assertFalse(cipher1.contains(rawToken))
        assertEquals(rawToken, crypto.decrypt(cipher1))
        assertEquals(rawToken, crypto.decrypt(cipher2))

        // Flip a character in the ciphertext to verify GCM auth tag rejects tampered data
        val tampered = cipher1.dropLast(1) + if (cipher1.last() == 'A') 'B' else 'A'
        assertNull("Tampered ciphertext must fail GCM integrity verification", crypto.decrypt(tampered))

        // Unencrypted plaintext must not be accepted as a valid vault payload
        assertNull(crypto.decrypt(rawToken))
    }

    @Test
    fun `PBKDF2 passcode hasher enforces strength, unique salts, verification, and exponential lockout`() {
        assertTrue(PasscodeHasher.validatePasscodeStrength("12345") != null)
        assertTrue(PasscodeHasher.validatePasscodeStrength("111111") != null)
        assertTrue(PasscodeHasher.validatePasscodeStrength("123456") != null)
        assertNull(PasscodeHasher.validatePasscodeStrength("739204"))

        val record1 = PasscodeHasher.hashPasscode("739204", iterations = 10_000)
        val record2 = PasscodeHasher.hashPasscode("739204", iterations = 10_000)

        assertNotEquals("Salts must be unique per hash", record1.saltHex, record2.saltHex)
        assertNotEquals("Hashes must differ with unique salts", record1.hashHex, record2.hashHex)
        assertTrue(PasscodeHasher.verifyPasscode("739204", record1))
        assertFalse(PasscodeHasher.verifyPasscode("739205", record1))

        assertEquals(0L, PasscodeHasher.computeLockoutDurationMs(4))
        assertEquals(30_000L, PasscodeHasher.computeLockoutDurationMs(5))
        assertEquals(300_000L, PasscodeHasher.computeLockoutDurationMs(8))
        assertEquals(900_000L, PasscodeHasher.computeLockoutDurationMs(10))
    }

    @Test
    fun `security validator blocks dangerous schemes, loopback and metadata IPs, and token header injection`() {
        assertTrue(SecurityValidator.isSafeExternalUrl("https://example.com/newspaper-analysis"))
        assertTrue(SecurityValidator.isSafeExternalUrl("example.com/news"))
        assertTrue(SecurityValidator.isSafeExternalUrl(""))

        assertFalse(SecurityValidator.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(SecurityValidator.isSafeExternalUrl("data:text/html,<script>alert(1)</script>"))
        assertFalse(SecurityValidator.isSafeExternalUrl("file:///etc/passwd"))
        assertFalse(SecurityValidator.isSafeExternalUrl("http://127.0.0.1/admin"))
        assertFalse(SecurityValidator.isSafeExternalUrl("http://localhost:8080/secret"))
        assertFalse(SecurityValidator.isSafeExternalUrl("http://169.254.169.254/latest/meta-data/"))
        assertFalse(SecurityValidator.isSafeExternalUrl("http://192.168.1.1/router"))
        assertFalse(SecurityValidator.isSafeExternalUrl("http://10.0.0.1/internal"))

        assertTrue(SecurityValidator.isSafeAccessToken("IGQWRP1234567890_Valid-Token.abc"))
        assertFalse(SecurityValidator.isSafeAccessToken("short"))
        assertFalse(SecurityValidator.isSafeAccessToken("IGQWRP123456\r\nX-Injected: evil"))
        assertFalse(SecurityValidator.isSafeAccessToken("token with spaces"))

        val sanitized = SecurityValidator.sanitizeUserText("Hello\u200B\u0000 World\u202E", 50)
        assertEquals("Hello World", sanitized)
    }
}
