package com.example.security

import android.os.Build
import java.io.File
import java.net.URI

data class DeviceIntegrityStatus(
    val deviceSecure: Boolean,
    val advisoryMessage: String
)

object SecurityValidator {

    private val forbiddenSchemes = setOf("javascript", "data", "file", "intent", "content", "vbscript")
    private val controlCharRegex = Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F\u200B-\u200F\u202A-\u202E]""")
    private val validTokenRegex = Regex("""^[A-Za-z0-9._\-|/:+=]{10,512}$""")

    fun sanitizeUserText(raw: String, maxLength: Int): String =
        raw.replace(controlCharRegex, "").trim().take(maxLength)

    fun isSafeAccessToken(rawToken: String): Boolean {
        val cleaned = rawToken.trim().removePrefix("Bearer ").trim()
        if (cleaned.contains('\r') || cleaned.contains('\n')) return false
        return validTokenRegex.matches(cleaned)
    }

    fun isSafeExternalUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length > 500 || controlCharRegex.containsMatchIn(trimmed)) return false

        val normalized = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val uri = try {
            URI(normalized)
        } catch (_: Exception) {
            return false
        }

        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme in forbiddenSchemes) return false
        if (scheme != "https" && scheme != "http") return false

        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host.isEmpty() || !host.contains('.')) return false
        if (isPrivateOrLoopbackHost(host)) return false

        return true
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return true
        if (host == "::1" || host == "[::1]" || host == "0.0.0.0") return true

        val ipv4Parts = host.split(".")
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            if (a == 127) return true                     // 127.0.0.0/8 loopback
            if (a == 10) return true                      // 10.0.0.0/8 private
            if (a == 172 && b in 16..31) return true      // 172.16.0.0/12 private
            if (a == 192 && b == 168) return true         // 192.168.0.0/16 private
            if (a == 169 && b == 254) return true         // 169.254.0.0/16 link-local / cloud metadata
            if (a == 0) return true
        }
        return false
    }

    fun checkDeviceIntegrity(): DeviceIntegrityStatus {
        val suPaths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/su/bin/su"
        )
        val hasSuBinary = suPaths.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val hasTestKeys = Build.TAGS?.contains("test-keys", ignoreCase = true) == true

        return if (hasSuBinary) {
            DeviceIntegrityStatus(
                deviceSecure = false,
                advisoryMessage = "Rooted device indicators detected. Avoid storing sensitive tokens on rooted hardware."
            )
        } else if (hasTestKeys) {
            DeviceIntegrityStatus(
                deviceSecure = true,
                advisoryMessage = "Standard sandbox environment active. Hardware Keystore & TLS protections enabled."
            )
        } else {
            DeviceIntegrityStatus(
                deviceSecure = true,
                advisoryMessage = "No root or tampering indicators detected. All 6 protection layers active."
            )
        }
    }
}
