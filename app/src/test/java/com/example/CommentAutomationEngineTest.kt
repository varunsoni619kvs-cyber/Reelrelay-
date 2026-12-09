package com.example

import com.example.domain.CommentAutomationEngine
import com.example.domain.EvaluationResult
import com.example.domain.SkipReason
import com.example.model.KeywordMatchType
import com.example.model.ReelAutomation
import com.example.model.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentAutomationEngineTest {

    private fun newspaperRule(
        triggerMode: TriggerMode = TriggerMode.SPECIFIC_WORDS,
        keywords: List<String> = listOf("news", "analysis"),
        matchType: KeywordMatchType = KeywordMatchType.CONTAINS,
        includePastComments: Boolean = true,
        repliedIds: List<String> = emptyList(),
        enabled: Boolean = true
    ): ReelAutomation = ReelAutomation(
        id = "reel_newspaper",
        userId = "user_1",
        title = "Daily Newspaper Analysis",
        reelUrl = "https://www.instagram.com/reel/AbCdEf12345/",
        shortcode = "AbCdEf12345",
        automationEnabled = enabled,
        triggerMode = triggerMode.name,
        triggerKeywords = keywords,
        matchType = matchType.name,
        dmMessage = "Here is today's full newspaper analysis:",
        dmLink = "https://example.com/newspaper-analysis",
        publicReplyEnabled = true,
        publicReplyText = "Sent to your DM!",
        includePastComments = includePastComments,
        repliedCommentIds = repliedIds
    )

    @Test
    fun `trigger word contains mode matches case-insensitively and formats DM with link`() {
        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(),
            commentId = "c_101",
            commentText = "Please send NEWS link!"
        )
        assertTrue(result is EvaluationResult.Matched)
        val matched = result as EvaluationResult.Matched
        assertEquals("news", matched.matchedTrigger)
        assertEquals(
            "Here is today's full newspaper analysis:\n\nhttps://example.com/newspaper-analysis",
            matched.formattedDm
        )
        assertEquals("Sent to your DM!", matched.publicReply)
    }

    @Test
    fun `contains mode enforces word boundaries so news does not trigger on newsletter`() {
        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(keywords = listOf("news")),
            commentId = "c_102",
            commentText = "I subscribe to your newsletter"
        )
        assertEquals(EvaluationResult.Skipped(SkipReason.KEYWORD_NOT_MATCHED), result)
    }

    @Test
    fun `exact match mode accepts punctuation around trigger word but rejects extra words`() {
        val exactRule = newspaperRule(keywords = listOf("news"), matchType = KeywordMatchType.EXACT)

        val exactHit = CommentAutomationEngine.evaluateComment(exactRule, "c_103", "  NEWS!!! ")
        assertTrue(exactHit is EvaluationResult.Matched)

        val extraWordsMiss = CommentAutomationEngine.evaluateComment(exactRule, "c_104", "send news please")
        assertEquals(EvaluationResult.Skipped(SkipReason.KEYWORD_NOT_MATCHED), extraWordsMiss)
    }

    @Test
    fun `any comment mode triggers on any non-empty comment`() {
        val anyRule = newspaperRule(triggerMode = TriggerMode.ANY_COMMENT, keywords = emptyList())
        val result = CommentAutomationEngine.evaluateComment(anyRule, "c_105", "Loved this reel!")
        assertTrue(result is EvaluationResult.Matched)
        assertEquals("Any Comment", (result as EvaluationResult.Matched).matchedTrigger)
    }

    @Test
    fun `past comments are included when includePastComments is enabled and not yet replied`() {
        val ruleCreatedAt = 1_700_000_000_000L
        val pastCommentTime = ruleCreatedAt - (2L * 24 * 60 * 60 * 1000) // 2 days before rule creation

        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(includePastComments = true),
            commentId = "c_past_1",
            commentText = "news",
            commentAgeMillis = 2L * 24 * 60 * 60 * 1000,
            commentTimestampMillis = pastCommentTime,
            ruleCreatedAtMillis = ruleCreatedAt
        )
        assertTrue(result is EvaluationResult.Matched)
    }

    @Test
    fun `past comments are skipped when includePastComments is disabled`() {
        val ruleCreatedAt = 1_700_000_000_000L
        val pastCommentTime = ruleCreatedAt - (2L * 60 * 60 * 1000) // 2 hours before rule creation

        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(includePastComments = false),
            commentId = "c_past_2",
            commentText = "news",
            commentAgeMillis = 2L * 60 * 60 * 1000,
            commentTimestampMillis = pastCommentTime,
            ruleCreatedAtMillis = ruleCreatedAt
        )
        assertEquals(EvaluationResult.Skipped(SkipReason.PAST_COMMENT_EXCLUDED), result)
    }

    @Test
    fun `already replied past comments are strictly deduplicated`() {
        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(repliedIds = listOf("c_already_sent")),
            commentId = "c_already_sent",
            commentText = "news"
        )
        assertEquals(EvaluationResult.Skipped(SkipReason.ALREADY_REPLIED), result)
    }

    @Test
    fun `comments older than Meta 7-day private reply window are skipped`() {
        val eightDaysMs = 8L * 24 * 60 * 60 * 1000
        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(),
            commentId = "c_old",
            commentText = "news",
            commentAgeMillis = eightDaysMs
        )
        assertEquals(EvaluationResult.Skipped(SkipReason.WINDOW_EXPIRED), result)
    }

    @Test
    fun `paused automation skips live comments`() {
        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(enabled = false),
            commentId = "c_paused",
            commentText = "news"
        )
        assertEquals(EvaluationResult.Skipped(SkipReason.AUTOMATION_PAUSED), result)
    }

    @Test
    fun `custom comment reply supports username placeholder and respects toggle`() {
        val enabledRule = newspaperRule().copy(
            publicReplyEnabled = true,
            publicReplyText = "Sent @{username}, check your DMs!"
        )
        val matched = CommentAutomationEngine.evaluateComment(
            rule = enabledRule,
            commentId = "c_reply_1",
            commentText = "news",
            commenterUsername = "arjun_reads"
        ) as EvaluationResult.Matched
        assertEquals("Sent @arjun_reads, check your DMs!", matched.publicReply)

        val disabledRule = enabledRule.copy(publicReplyEnabled = false)
        val matchedNoReply = CommentAutomationEngine.evaluateComment(
            rule = disabledRule,
            commentId = "c_reply_2",
            commentText = "news",
            commenterUsername = "arjun_reads"
        ) as EvaluationResult.Matched
        assertEquals(null, matchedNoReply.publicReply)
    }

    @Test
    fun `skips user who was already sent a DM even if their comment was not replied to`() {
        val result = CommentAutomationEngine.evaluateComment(
            rule = newspaperRule(),
            commentId = "c_unreplied_99",
            commentText = "news",
            commenterUsername = "priya_manual_dm",
            alreadyMessagedUsernames = setOf("priya_manual_dm")
        )
        assertEquals(EvaluationResult.Skipped(SkipReason.USER_ALREADY_MESSAGED), result)
    }
}
