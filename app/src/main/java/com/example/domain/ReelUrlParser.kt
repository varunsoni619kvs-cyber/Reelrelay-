package com.example.domain

data class ParsedReelLink(
    val canonicalUrl: String,
    val shortcode: String
)

object ReelUrlParser {

    private val reelUrlRegex = Regex(
        pattern = """(?:https?://)?(?:www\.|m\.)?(?:instagram\.com|instagr\.am)/(?:(?:[A-Za-z0-9._]+)/)?(?:reel|reels|p|tv)/([A-Za-z0-9_-]{5,40})/?(?:\?.*)?$""",
        option = RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String): ParsedReelLink? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val match = reelUrlRegex.find(trimmed) ?: return null
        val shortcode = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        return ParsedReelLink(
            canonicalUrl = "https://www.instagram.com/reel/$shortcode/",
            shortcode = shortcode
        )
    }

    fun normalizeDestinationLink(rawLink: String): String {
        val trimmed = rawLink.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun isValidDestinationLink(rawLink: String): Boolean =
        com.example.security.SecurityValidator.isSafeExternalUrl(rawLink)
}
