package com.example.domain

import com.example.model.KeywordMatchType
import com.example.model.ReelAutomation
import com.example.model.TriggerMode

sealed interface EvaluationResult {
    data class Matched(
        val matchedTrigger: String,
        val formattedDm: String,
        val publicReply: String?
    ) : EvaluationResult

    data class Skipped(val reason: SkipReason) : EvaluationResult
}

enum class SkipReason(val userMessage: String) {
    AUTOMATION_PAUSED("Automation is currently paused for this Reel."),
    EMPTY_COMMENT("Comment text is empty."),
    ALREADY_REPLIED("A DM has already been sent for this comment."),
    USER_ALREADY_MESSAGED("You have already sent a DM to this user."),
    WINDOW_EXPIRED("Comment is older than Meta's 7-day private reply window."),
    PAST_COMMENT_EXCLUDED("Past comments are excluded for this Reel rule."),
    NO_KEYWORDS_CONFIGURED("Add at least one trigger word or switch to Any Comment mode."),
    EMPTY_DM_MESSAGE("Enter a DM message before running this automation."),
    KEYWORD_NOT_MATCHED("Comment did not match any configured trigger words.")
}

object CommentAutomationEngine {

    const val SEVEN_DAYS_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L

    fun evaluateComment(
        rule: ReelAutomation,
        commentId: String,
        commentText: String,
        commentAgeMillis: Long? = null,
        commentTimestampMillis: Long? = null,
        ruleCreatedAtMillis: Long? = null,
        ignorePausedState: Boolean = false,
        commenterUsername: String = "",
        alreadyMessagedUsernames: Set<String> = emptySet()
    ): EvaluationResult {
        if (!ignorePausedState && !rule.automationEnabled) {
            return EvaluationResult.Skipped(SkipReason.AUTOMATION_PAUSED)
        }

        val cleanedComment = commentText.trim()
        if (cleanedComment.isEmpty()) {
            return EvaluationResult.Skipped(SkipReason.EMPTY_COMMENT)
        }

        if (commentId.isNotBlank() && rule.repliedCommentIds.contains(commentId)) {
            return EvaluationResult.Skipped(SkipReason.ALREADY_REPLIED)
        }

        val normalizedCommenter = commenterUsername.trim().removePrefix("@").lowercase()
        if (normalizedCommenter.isNotEmpty() && normalizedCommenter in alreadyMessagedUsernames) {
            return EvaluationResult.Skipped(SkipReason.USER_ALREADY_MESSAGED)
        }

        if (!rule.includePastComments &&
            commentTimestampMillis != null &&
            ruleCreatedAtMillis != null &&
            commentTimestampMillis < ruleCreatedAtMillis
        ) {
            return EvaluationResult.Skipped(SkipReason.PAST_COMMENT_EXCLUDED)
        }

        if (commentAgeMillis != null && commentAgeMillis > SEVEN_DAYS_MILLIS) {
            return EvaluationResult.Skipped(SkipReason.WINDOW_EXPIRED)
        }

        if (rule.dmMessage.isBlank()) {
            return EvaluationResult.Skipped(SkipReason.EMPTY_DM_MESSAGE)
        }

        val matchedTrigger: String = when (rule.resolvedTriggerMode()) {
            TriggerMode.ANY_COMMENT -> "Any Comment"
            TriggerMode.SPECIFIC_WORDS -> {
                val cleanedKeywords = rule.triggerKeywords
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (cleanedKeywords.isEmpty()) {
                    return EvaluationResult.Skipped(SkipReason.NO_KEYWORDS_CONFIGURED)
                }
                findMatchingKeyword(
                    commentText = cleanedComment,
                    keywords = cleanedKeywords,
                    matchType = rule.resolvedMatchType()
                ) ?: return EvaluationResult.Skipped(SkipReason.KEYWORD_NOT_MATCHED)
            }
        }

        val formattedDm = formatDmPayload(rule.dmMessage, rule.dmLink)
        val publicReply = if (rule.publicReplyEnabled && rule.publicReplyText.isNotBlank()) {
            formatPublicReply(rule.publicReplyText, commenterUsername)
        } else {
            null
        }

        return EvaluationResult.Matched(
            matchedTrigger = matchedTrigger,
            formattedDm = formattedDm,
            publicReply = publicReply
        )
    }

    fun formatPublicReply(template: String, commenterUsername: String = ""): String {
        val cleanTemplate = com.example.security.SecurityValidator.sanitizeUserText(template, 300)
        if (cleanTemplate.isEmpty()) return ""
        val cleanUser = com.example.security.SecurityValidator.sanitizeUserText(commenterUsername, 60)
            .removePrefix("@")
            .ifEmpty { "there" }
        return cleanTemplate.replace(Regex("""\{username\}""", RegexOption.IGNORE_CASE), cleanUser)
    }

    fun formatDmPayload(dmMessage: String, dmLink: String): String {
        val cleanMessage = dmMessage.trim()
        val cleanLink = ReelUrlParser.normalizeDestinationLink(dmLink)
        return when {
            cleanLink.isEmpty() -> cleanMessage
            cleanMessage.contains(cleanLink, ignoreCase = true) -> cleanMessage
            cleanMessage.isEmpty() -> cleanLink
            else -> "$cleanMessage\n\n$cleanLink"
        }
    }

    private fun findMatchingKeyword(
        commentText: String,
        keywords: List<String>,
        matchType: KeywordMatchType
    ): String? {
        val normalizedComment = normalizeText(commentText)
        val strippedComment = stripOuterPunctuation(normalizedComment)

        for (keyword in keywords) {
            val normalizedKeyword = normalizeText(keyword)
            val strippedKeyword = stripOuterPunctuation(normalizedKeyword)
            if (strippedKeyword.isEmpty()) continue

            val matched = when (matchType) {
                KeywordMatchType.EXACT -> {
                    strippedComment.equals(strippedKeyword, ignoreCase = true)
                }
                KeywordMatchType.CONTAINS -> {
                    val isWordKeyword = strippedKeyword.all { it.isLetterOrDigit() || it == '_' || it == ' ' }
                    if (isWordKeyword) {
                        val pattern = Regex(
                            """(?i)(?:^|[^\p{L}\p{N}_])${Regex.escape(strippedKeyword)}(?:$|[^\p{L}\p{N}_])"""
                        )
                        pattern.containsMatchIn(normalizedComment)
                    } else {
                        normalizedComment.contains(normalizedKeyword, ignoreCase = true)
                    }
                }
            }
            if (matched) return keyword
        }
        return null
    }

    private fun normalizeText(input: String): String =
        input.trim().replace(Regex("""\s+"""), " ")

    private fun stripOuterPunctuation(input: String): String =
        input.trim { ch -> !ch.isLetterOrDigit() && ch != '#' && ch != '@' && !Character.isSurrogate(ch) }
}
