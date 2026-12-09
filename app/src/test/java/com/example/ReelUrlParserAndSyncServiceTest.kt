package com.example

import com.example.data.firestore.AutomationStore
import com.example.data.instagram.IgCommentItem
import com.example.data.instagram.IgCommentListResponse
import com.example.data.instagram.IgConversationItem
import com.example.data.instagram.IgConversationListResponse
import com.example.data.instagram.IgCursors
import com.example.data.instagram.IgMediaItem
import com.example.data.instagram.IgMediaListResponse
import com.example.data.instagram.IgMessageItem
import com.example.data.instagram.IgMessagesWrapper
import com.example.data.instagram.IgPaging
import com.example.data.instagram.IgParticipant
import com.example.data.instagram.IgParticipantsWrapper
import com.example.data.instagram.IgProfileResponse
import com.example.data.instagram.InstagramGraphApi
import com.example.data.instagram.InstagramSyncService
import com.example.data.instagram.PrivateReplyRequest
import com.example.data.instagram.PrivateReplyResponse
import com.example.data.instagram.PublicCommentReplyResponse
import com.example.domain.ReelUrlParser
import com.example.model.DeliveryStatus
import com.example.model.DmActivityLog
import com.example.model.InstagramSession
import com.example.model.LogMode
import com.example.model.ReelAutomation
import com.example.model.TriggerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelUrlParserAndSyncServiceTest {

    @Test
    fun `parses valid Instagram Reel URLs across standard formats`() {
        val standard = ReelUrlParser.parse("https://www.instagram.com/reel/C8xYz12AbCd/?igsh=abc123")
        assertNotNull(standard)
        assertEquals("C8xYz12AbCd", standard?.shortcode)
        assertEquals("https://www.instagram.com/reel/C8xYz12AbCd/", standard?.canonicalUrl)

        val reelsPath = ReelUrlParser.parse("instagram.com/reels/D9mNpQrStUv/")
        assertEquals("D9mNpQrStUv", reelsPath?.shortcode)

        val creatorPath = ReelUrlParser.parse("https://instagram.com/dailynews/reel/XyZ9876543/")
        assertEquals("XyZ9876543", creatorPath?.shortcode)

        assertNull(ReelUrlParser.parse("https://youtube.com/watch?v=12345"))
        assertNull(ReelUrlParser.parse(""))
    }

    @Test
    fun `validates and normalizes destination links`() {
        assertEquals("https://example.com/news", ReelUrlParser.normalizeDestinationLink("example.com/news"))
        assertTrue(ReelUrlParser.isValidDestinationLink("example.com/newspaper-analysis"))
        assertTrue(ReelUrlParser.isValidDestinationLink(""))
        assertFalse(ReelUrlParser.isValidDestinationLink("not a link"))
    }

    @Test
    fun `syncAndRunAutomations paginates past comments and skips already DMed comments`() = runTest {
        val fakeApi = FakeInstagramGraphApi()
        val fakeStore = FakeAutomationStore()
        val service = InstagramSyncService(api = fakeApi, store = fakeStore)

        val session = InstagramSession(
            accessToken = "IG_TEST_TOKEN_1234567890",
            instagramUserId = "ig_user_999",
            instagramUsername = "news_creator",
            accountType = "CREATOR"
        )

        val reel = ReelAutomation(
            id = "reel_doc_1",
            userId = "uid_1",
            instagramMediaId = "media_reel_1",
            title = "Morning Newspaper Analysis",
            reelUrl = "https://www.instagram.com/reel/C8xYz12AbCd/",
            shortcode = "C8xYz12AbCd",
            automationEnabled = true,
            triggerMode = TriggerMode.SPECIFIC_WORDS.name,
            triggerKeywords = listOf("news"),
            dmMessage = "Here is your newspaper analysis:",
            dmLink = "https://example.com/analysis",
            publicReplyEnabled = true,
            publicReplyText = "Sent to your DM!",
            includePastComments = true,
            sentCount = 1L,
            repliedCommentIds = listOf("comment_already_replied")
        )

        val nowMs = 1_765_000_000_000L // fixed clock for deterministic age check
        val result = service.syncAndRunAutomations(
            session = session,
            currentReels = listOf(reel),
            nowMillis = nowMs
        )

        assertTrue(result.isSuccess)
        val summary = result.getOrThrow()

        // 2 pages = 4 comments total:
        // 1) comment_already_replied ("news") -> skipped (ALREADY_REPLIED)
        // 2) comment_new_1 ("Please send news") -> SENT
        // 3) comment_irrelevant ("Great video!") -> skipped (KEYWORD_NOT_MATCHED)
        // 4) comment_past_page2 ("NEWS link please") -> SENT (past comment on page 2!)
        assertEquals(4, summary.scannedCommentsCount)
        assertEquals(2, summary.sentDmsCount)
        assertEquals(2, summary.sentCommentRepliesCount)
        assertEquals(1, summary.skippedAlreadyRepliedCount)
        assertEquals(0, summary.failedDmsCount)

        // Verify exact comment_ids sent via Private Reply endpoint
        assertEquals(
            listOf("comment_new_1", "comment_past_page2"),
            fakeApi.sentPrivateReplies.map { it.recipient.commentId }
        )
        assertEquals(
            "Here is your newspaper analysis:\n\nhttps://example.com/analysis",
            fakeApi.sentPrivateReplies.first().message.text
        )
        // Verify public replies also dispatched
        assertEquals(listOf("comment_new_1", "comment_past_page2"), fakeApi.sentPublicReplies)
        // Verify deduplication list and sentCount updated in repository
        assertEquals(3L, fakeStore.lastRecordedSentCount)
        assertEquals(
            listOf("comment_already_replied", "comment_new_1", "comment_past_page2"),
            fakeStore.lastRecordedRepliedIds
        )
        assertEquals(2, fakeStore.recordedLogs.size)
    }

    @Test
    fun `sync skips commenters already messaged manually in Instagram DMs even without comment reply`() = runTest {
        val fakeApi = FakeInstagramGraphApi().apply {
            conversations = listOf(
                IgConversationItem(
                    id = "conv_1",
                    participants = IgParticipantsWrapper(
                        data = listOf(
                            IgParticipant(id = "ig_user_999", username = "news_creator"),
                            IgParticipant(id = "ig_reader_1", username = "reader_one")
                        )
                    ),
                    messages = IgMessagesWrapper(
                        data = listOf(
                            IgMessageItem(
                                id = "m_1",
                                from = IgParticipant(id = "ig_user_999", username = "news_creator")
                            )
                        )
                    )
                )
            )
        }
        val fakeStore = FakeAutomationStore()
        val service = InstagramSyncService(api = fakeApi, store = fakeStore)
        val session = InstagramSession(
            accessToken = "IG_TEST_TOKEN_1234567890",
            instagramUserId = "ig_user_999",
            instagramUsername = "news_creator",
            accountType = "CREATOR"
        )
        val reel = ReelAutomation(
            id = "reel_doc_1",
            userId = "uid_1",
            instagramMediaId = "media_reel_1",
            title = "Morning Newspaper Analysis",
            reelUrl = "https://www.instagram.com/reel/C8xYz12AbCd/",
            shortcode = "C8xYz12AbCd",
            automationEnabled = true,
            triggerMode = TriggerMode.SPECIFIC_WORDS.name,
            triggerKeywords = listOf("news"),
            dmMessage = "Here is your newspaper analysis:",
            dmLink = "https://example.com/analysis",
            publicReplyEnabled = true,
            publicReplyText = "Sent to your DM!",
            includePastComments = true,
            repliedCommentIds = listOf("comment_already_replied")
        )

        val nowMs = 1_765_000_000_000L
        val summary = service.syncAndRunAutomations(
            session = session,
            currentReels = listOf(reel),
            nowMillis = nowMs
        ).getOrThrow()

        // reader_one ("comment_new_1") was already DMed manually -> skipped!
        // Only past_reader ("comment_past_page2") receives DM + comment reply.
        assertEquals(1, summary.sentDmsCount)
        assertEquals(1, summary.sentCommentRepliesCount)
        assertEquals(2, summary.skippedAlreadyRepliedCount)
        assertEquals(listOf("comment_past_page2"), fakeApi.sentPrivateReplies.map { it.recipient.commentId })
        assertEquals(listOf("comment_past_page2"), fakeApi.sentPublicReplies)
    }

    private class FakeInstagramGraphApi : InstagramGraphApi {
        val sentPrivateReplies = mutableListOf<PrivateReplyRequest>()
        val sentPublicReplies = mutableListOf<String>()
        var conversations: List<IgConversationItem> = emptyList()

        override suspend fun getProfile(bearerToken: String, fields: String): IgProfileResponse {
            return IgProfileResponse(id = "ig_user_999", username = "news_creator", accountType = "CREATOR")
        }

        override suspend fun getUserMedia(
            bearerToken: String,
            fields: String,
            limit: Int
        ): IgMediaListResponse {
            return IgMediaListResponse(
                data = listOf(
                    IgMediaItem(
                        id = "media_reel_1",
                        caption = "Morning Newspaper Analysis\nComment news!",
                        mediaType = "VIDEO",
                        mediaProductType = "REELS",
                        permalink = "https://www.instagram.com/reel/C8xYz12AbCd/"
                    )
                )
            )
        }

        override suspend fun getMediaComments(
            bearerToken: String,
            mediaId: String,
            fields: String,
            limit: Int,
            after: String?
        ): IgCommentListResponse {
            return if (after == null) {
                IgCommentListResponse(
                    data = listOf(
                        IgCommentItem(
                            id = "comment_already_replied",
                            text = "news",
                            username = "old_user",
                            timestamp = "2025-12-05T10:00:00+0000"
                        ),
                        IgCommentItem(
                            id = "comment_new_1",
                            text = "Please send news",
                            username = "reader_one",
                            timestamp = "2025-12-06T08:00:00+0000"
                        )
                    ),
                    paging = IgPaging(
                        cursors = IgCursors(after = "cursor_page_2"),
                        next = "https://graph.instagram.com/v26.0/media_reel_1/comments?after=cursor_page_2"
                    )
                )
            } else {
                IgCommentListResponse(
                    data = listOf(
                        IgCommentItem(
                            id = "comment_irrelevant",
                            text = "Great video!",
                            username = "viewer_two",
                            timestamp = "2025-12-04T09:00:00+0000"
                        ),
                        IgCommentItem(
                            id = "comment_past_page2",
                            text = "NEWS link please",
                            username = "past_reader",
                            timestamp = "2025-12-03T12:00:00+0000"
                        )
                    ),
                    paging = null
                )
            }
        }

        override suspend fun sendPrivateReply(
            bearerToken: String,
            igUserId: String,
            request: PrivateReplyRequest
        ): PrivateReplyResponse {
            sentPrivateReplies.add(request)
            return PrivateReplyResponse(recipientId = "rcpt_${request.recipient.commentId}", messageId = "mid_1")
        }

        override suspend fun sendPublicCommentReply(
            bearerToken: String,
            commentId: String,
            message: String
        ): PublicCommentReplyResponse {
            sentPublicReplies.add(commentId)
            return PublicCommentReplyResponse(id = "reply_$commentId")
        }

        override suspend fun getConversations(
            bearerToken: String,
            igUserId: String,
            platform: String,
            fields: String,
            limit: Int,
            after: String?
        ): IgConversationListResponse {
            return IgConversationListResponse(data = conversations)
        }
    }

    private class FakeAutomationStore : AutomationStore {
        var lastRecordedSentCount: Long = 0L
        var lastRecordedRepliedIds: List<String> = emptyList()
        val recordedLogs = mutableListOf<DmActivityLog>()

        override fun observeReels(): Flow<List<ReelAutomation>> = MutableStateFlow(emptyList())
        override fun observeLogs(): Flow<List<DmActivityLog>> = MutableStateFlow(emptyList())
        override suspend fun addManualReel(
            title: String,
            reelUrl: String,
            shortcode: String,
            defaultTriggerWord: String,
            defaultDmMessage: String,
            publicReplyEnabled: Boolean,
            publicReplyText: String
        ): Result<String> = Result.success("reel_new")

        override suspend fun toggleAutomation(reelId: String, enabled: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun updateReelRule(reel: ReelAutomation): Result<Unit> = Result.success(Unit)
        override suspend fun deleteReel(reelId: String): Result<Unit> = Result.success(Unit)
        override suspend fun upsertInstagramReel(
            existingReels: List<ReelAutomation>,
            instagramMediaId: String,
            title: String,
            permalink: String,
            shortcode: String,
            thumbnailUrl: String?
        ): Result<String> = Result.success("reel_doc_1")

        override suspend fun recordDmDelivery(
            reelId: String,
            newSentCount: Long,
            repliedCommentIds: List<String>
        ): Result<Unit> {
            lastRecordedSentCount = newSentCount
            lastRecordedRepliedIds = repliedCommentIds
            return Result.success(Unit)
        }

        override suspend fun addActivityLog(
            reelId: String,
            reelTitle: String,
            commentId: String,
            commenterUsername: String,
            commentText: String,
            matchedTrigger: String,
            sentDmPreview: String,
            mode: LogMode,
            status: DeliveryStatus,
            errorMessage: String?
        ): Result<Unit> {
            recordedLogs.add(
                DmActivityLog(
                    reelId = reelId,
                    reelTitle = reelTitle,
                    commentId = commentId,
                    commenterUsername = commenterUsername,
                    commentText = commentText,
                    matchedTrigger = matchedTrigger,
                    sentDmPreview = sentDmPreview,
                    mode = mode.name,
                    status = status.name,
                    errorMessage = errorMessage
                )
            )
            return Result.success(Unit)
        }

        override suspend fun deleteLog(logId: String): Result<Unit> = Result.success(Unit)
    }
}
