package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface VaultKeyProvider {
    fun getOrCreateKey(): SecretKey
}

class AndroidKeyStoreKeyProvider(
    private val keyAlias: String = "reelrelay_token_vault_aes256_v1"
) : VaultKeyProvider {

    override fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}

class TokenVaultCrypto(
    private val keyProvider: VaultKeyProvider = AndroidKeyStoreKeyProvider(),
    private val base64Encode: (ByteArray) -> String = { bytes ->
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    },
    private val base64Decode: (String) -> ByteArray = { encoded ->
        Base64.decode(encoded, Base64.NO_WRAP)
    }
) {

    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val key = keyProvider.getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return "$FORMAT_PREFIX${base64Encode(iv)}:${base64Encode(ciphertext)}"
    }

    fun decrypt(encodedPayload: String): String? {
        if (encodedPayload.isEmpty()) return ""
        if (!encodedPayload.startsWith(FORMAT_PREFIX)) return null
        val body = encodedPayload.removePrefix(FORMAT_PREFIX)
        val parts = body.split(":")
        if (parts.size != 2) return null

        return try {
            val iv = base64Decode(parts[0])
            val ciphertext = base64Decode(parts[1])
            if (iv.size != GCM_IV_LENGTH_BYTES || ciphertext.isEmpty()) return null

            val key = keyProvider.getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun isEncryptedPayload(value: String): Boolean = value.startsWith(FORMAT_PREFIX)

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_PREFIX = "enc_v1:"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128

        fun generateRandomAes256Key(): SecretKey {
            val gen = KeyGenerator.getInstance("AES")
            gen.init(256, SecureRandom())
            return gen.generateKey()
        }
    }
}
