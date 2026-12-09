package com.example.data.instagram

import com.example.data.firestore.AutomationStore
import com.example.domain.CommentAutomationEngine
import com.example.domain.EvaluationResult
import com.example.domain.ReelUrlParser
import com.example.domain.SkipReason
import com.example.model.DeliveryStatus
import com.example.model.InstagramSession
import com.example.model.LogMode
import com.example.model.ReelAutomation
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class SyncRunSummary(
    val syncedReelsCount: Int,
    val scannedCommentsCount: Int,
    val sentDmsCount: Int,
    val sentCommentRepliesCount: Int = 0,
    val skippedAlreadyRepliedCount: Int = 0,
    val skippedExpiredCount: Int = 0,
    val failedDmsCount: Int = 0
)

class InstagramSyncService(
    private val api: InstagramGraphApi,
    private val store: AutomationStore
) {

    suspend fun verifyAccessToken(rawToken: String): Result<InstagramSession> {
        val cleanToken = rawToken.trim().removePrefix("Bearer ").trim()
        if (!com.example.security.SecurityValidator.isSafeAccessToken(cleanToken)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid Instagram Graph API access token (no spaces or control characters).")
            )
        }
        return try {
            val profile = api.getProfile(bearerToken = "Bearer $cleanToken")
            val session = InstagramSession(
                accessToken = cleanToken,
                instagramUserId = profile.id,
                instagramUsername = profile.username?.takeIf { it.isNotBlank() } ?: "instagram_creator",
                accountType = profile.accountType?.takeIf { it.isNotBlank() } ?: "CREATOR",
                lastSyncEpochMs = System.currentTimeMillis()
            )
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Result.failure(
                IllegalStateException(
                    "Instagram API rejected token (HTTP ${e.code()}). Confirm your Professional account token has basic, comments, and messages permissions."
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncReels(
        session: InstagramSession,
        existingReels: List<ReelAutomation>
    ): Result<Int> {
        if (!session.connected) {
            return Result.failure(IllegalStateException("Connect your Instagram page first."))
        }
        return try {
            val response = api.getUserMedia(bearerToken = "Bearer ${session.accessToken}")
            val reels = response.data.filter { item ->
                item.mediaProductType.equals("REELS", ignoreCase = true) ||
                    item.mediaType.equals("VIDEO", ignoreCase = true)
            }
            var synced = 0
            for (item in reels) {
                val permalink = item.permalink.orEmpty()
                val shortcode = ReelUrlParser.parse(permalink)?.shortcode.orEmpty()
                val title = item.caption
                    ?.lineSequence()
                    ?.firstOrNull { it.isNotBlank() }
                    ?.trim()
                    ?.take(120)
                    ?: "Reel ${shortcode.ifBlank { item.id.takeLast(6) }}"

                val upsert = store.upsertInstagramReel(
                    existingReels = existingReels,
                    instagramMediaId = item.id,
                    title = title,
                    permalink = permalink,
                    shortcode = shortcode,
                    thumbnailUrl = item.thumbnailUrl ?: item.mediaUrl
                )
                if (upsert.isSuccess) synced++
            }
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Result.failure(IllegalStateException("Failed to fetch Reels from Instagram (HTTP ${e.code()})."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runAutomationForSingleReel(
        session: InstagramSession,
        reel: ReelAutomation,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SyncRunSummary> {
        if (!session.connected) {
            return Result.failure(IllegalStateException("Connect your Instagram page first."))
        }
        if (reel.instagramMediaId.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Sync your Instagram page first so this Reel links to its Instagram media ID.")
            )
        }
        return try {
            val result = processReelComments(
                bearer = "Bearer ${session.accessToken}",
                igUserId = session.instagramUserId,
                igUsername = session.instagramUsername,
                reel = reel,
                nowMillis = nowMillis,
                maxPages = 5,
                alreadyMessagedUsernames = fetchAlreadyMessagedUsernames(
                    bearer = "Bearer ${session.accessToken}",
                    igUserId = session.instagramUserId,
                    igUsername = session.instagramUsername
                )
            )
            Result.success(result.copy(syncedReelsCount = 1))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAndRunAutomations(
        session: InstagramSession,
        currentReels: List<ReelAutomation>,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SyncRunSummary> {
        if (!session.connected) {
            return Result.failure(IllegalStateException("Connect your Instagram page first."))
        }
        return try {
            val syncedCount = syncReels(session, currentReels).getOrElse { 0 }
            val bearer = "Bearer ${session.accessToken}"
            val alreadyMessagedUsernames = fetchAlreadyMessagedUsernames(
                bearer = bearer,
                igUserId = session.instagramUserId,
                igUsername = session.instagramUsername
            )
            var scannedComments = 0
            var sentDms = 0
            var sentCommentReplies = 0
            var skippedAlreadyReplied = 0
            var skippedExpired = 0
            var failedDms = 0

            val activeLinkedReels = currentReels.filter {
                it.automationEnabled && !it.instagramMediaId.isNullOrBlank()
            }

            for (reel in activeLinkedReels) {
                val perReel = processReelComments(
                    bearer = bearer,
                    igUserId = session.instagramUserId,
                    igUsername = session.instagramUsername,
                    reel = reel,
                    nowMillis = nowMillis,
                    maxPages = 5,
                    alreadyMessagedUsernames = alreadyMessagedUsernames
                )
                scannedComments += perReel.scannedCommentsCount
                sentDms += perReel.sentDmsCount
                sentCommentReplies += perReel.sentCommentRepliesCount
                skippedAlreadyReplied += perReel.skippedAlreadyRepliedCount
                skippedExpired += perReel.skippedExpiredCount
                failedDms += perReel.failedDmsCount
            }

            Result.success(
                SyncRunSummary(
                    syncedReelsCount = syncedCount,
                    scannedCommentsCount = scannedComments,
                    sentDmsCount = sentDms,
                    sentCommentRepliesCount = sentCommentReplies,
                    skippedAlreadyRepliedCount = skippedAlreadyReplied,
                    skippedExpiredCount = skippedExpired,
                    failedDmsCount = failedDms
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun processReelComments(
        bearer: String,
        igUserId: String,
        igUsername: String,
        reel: ReelAutomation,
        nowMillis: Long,
        maxPages: Int,
        alreadyMessagedUsernames: MutableSet<String>
    ): SyncRunSummary {
        val mediaId = reel.instagramMediaId ?: return SyncRunSummary(0, 0, 0)
        val comments = fetchCommentsPaginated(bearer, mediaId, maxPages)

        val repliedSet = reel.repliedCommentIds.toMutableList()
        var runningSentCount = reel.sentCount
        var updatedReel = false
        var scanned = 0
        var sent = 0
        var sentReplies = 0
        var alreadyReplied = 0
        var expired = 0
        var failed = 0

        val ruleCreatedMillis = reel.createdAt?.toDate()?.time

        for (comment in comments) {
            scanned++
            val commentText = comment.text.orEmpty()
            val commentEpochMs = parseCommentTimestampMillis(comment.timestamp)
            val ageMillis = commentEpochMs?.let { (nowMillis - it).coerceAtLeast(0L) }
            val commenterUsername = comment.username.orEmpty()

            val eval = CommentAutomationEngine.evaluateComment(
                rule = reel.copy(repliedCommentIds = repliedSet),
                commentId = comment.id,
                commentText = commentText,
                commentAgeMillis = ageMillis,
                commentTimestampMillis = commentEpochMs,
                ruleCreatedAtMillis = ruleCreatedMillis,
                commenterUsername = commenterUsername,
                alreadyMessagedUsernames = alreadyMessagedUsernames
            )

            when (eval) {
                is EvaluationResult.Skipped -> {
                    when (eval.reason) {
                        SkipReason.ALREADY_REPLIED,
                        SkipReason.USER_ALREADY_MESSAGED -> alreadyReplied++
                        SkipReason.WINDOW_EXPIRED -> expired++
                        else -> Unit
                    }
                }

                is EvaluationResult.Matched -> {
                    try {
                        api.sendPrivateReply(
                            bearerToken = bearer,
                            igUserId = igUserId,
                            request = PrivateReplyRequest(
                                recipient = PrivateReplyRecipient(commentId = comment.id),
                                message = PrivateReplyMessage(text = eval.formattedDm)
                            )
                        )

                        if (!eval.publicReply.isNullOrBlank()) {
                            val replyResult = runCatching {
                                api.sendPublicCommentReply(
                                    bearerToken = bearer,
                                    commentId = comment.id,
                                    message = eval.publicReply
                                )
                            }
                            if (replyResult.isSuccess) {
                                sentReplies++
                            }
                        }

                        repliedSet.add(comment.id)
                        val normalizedUser = commenterUsername.trim().removePrefix("@").lowercase()
                        if (normalizedUser.isNotEmpty() && !normalizedUser.equals(igUsername.trim().removePrefix("@"), ignoreCase = true)) {
                            alreadyMessagedUsernames.add(normalizedUser)
                        }
                        runningSentCount++
                        sent++
                        updatedReel = true

                        store.addActivityLog(
                            reelId = reel.id,
                            reelTitle = reel.title,
                            commentId = comment.id,
                            commenterUsername = comment.username?.ifBlank { "instagram_user" } ?: "instagram_user",
                            commentText = commentText,
                            matchedTrigger = eval.matchedTrigger,
                            sentDmPreview = eval.formattedDm,
                            mode = LogMode.LIVE,
                            status = DeliveryStatus.SENT
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed++
                        store.addActivityLog(
                            reelId = reel.id,
                            reelTitle = reel.title,
                            commentId = comment.id,
                            commenterUsername = comment.username?.ifBlank { "instagram_user" } ?: "instagram_user",
                            commentText = commentText,
                            matchedTrigger = eval.matchedTrigger,
                            sentDmPreview = eval.formattedDm,
                            mode = LogMode.LIVE,
                            status = DeliveryStatus.FAILED,
                            errorMessage = e.localizedMessage ?: "Private reply failed"
                        )
                    }
                }
            }
        }

        if (updatedReel) {
            store.recordDmDelivery(
                reelId = reel.id,
                newSentCount = runningSentCount,
                repliedCommentIds = repliedSet
            )
        }

        return SyncRunSummary(
            syncedReelsCount = 0,
            scannedCommentsCount = scanned,
            sentDmsCount = sent,
            sentCommentRepliesCount = sentReplies,
            skippedAlreadyRepliedCount = alreadyReplied,
            skippedExpiredCount = expired,
            failedDmsCount = failed
        )
    }

    private suspend fun fetchCommentsPaginated(
        bearer: String,
        mediaId: String,
        maxPages: Int
    ): List<IgCommentItem> {
        val allComments = mutableListOf<IgCommentItem>()
        var cursor: String? = null
        var page = 0
        while (page < maxPages) {
            val response = try {
                api.getMediaComments(
                    bearerToken = bearer,
                    mediaId = mediaId,
                    limit = 50,
                    after = cursor
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                break
            }
            allComments.addAll(response.data)
            val nextCursor = response.paging?.cursors?.after
            val hasNext = !response.paging?.next.isNullOrBlank() && !nextCursor.isNullOrBlank()
            if (!hasNext || nextCursor == cursor) break
            cursor = nextCursor
            page++
        }
        return allComments
    }

    private suspend fun fetchAlreadyMessagedUsernames(
        bearer: String,
        igUserId: String,
        igUsername: String,
        maxPages: Int = 5
    ): MutableSet<String> {
        val messaged = mutableSetOf<String>()
        val cleanSelfUsername = igUsername.trim().removePrefix("@").lowercase()
        var cursor: String? = null
        var page = 0

        while (page < maxPages) {
            val response = try {
                api.getConversations(
                    bearerToken = bearer,
                    igUserId = igUserId,
                    limit = 50,
                    after = cursor
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                break
            }

            for (conversation in response.data) {
                val messages = conversation.messages?.data.orEmpty()
                val creatorHasSentMessage = messages.any { msg ->
                    val senderId = msg.from?.id.orEmpty()
                    val senderUser = msg.from?.username.orEmpty().trim().removePrefix("@").lowercase()
                    (senderId.isNotEmpty() && senderId == igUserId) ||
                        (cleanSelfUsername.isNotEmpty() && senderUser == cleanSelfUsername)
                }
                if (creatorHasSentMessage) {
                    conversation.participants?.data.orEmpty().forEach { participant ->
                        val pId = participant.id.orEmpty()
                        val pUser = participant.username.orEmpty().trim().removePrefix("@").lowercase()
                        val isSelf = (pId.isNotEmpty() && pId == igUserId) ||
                            (cleanSelfUsername.isNotEmpty() && pUser == cleanSelfUsername)
                        if (!isSelf && pUser.isNotEmpty()) {
                            messaged.add(pUser)
                        }
                    }
                }
            }

            val nextCursor = response.paging?.cursors?.after
            val hasNext = !response.paging?.next.isNullOrBlank() && !nextCursor.isNullOrBlank()
            if (!hasNext || nextCursor == cursor) break
            cursor = nextCursor
            page++
        }
        return messaged
    }

    private fun parseCommentTimestampMillis(rawTimestamp: String?): Long? {
        if (rawTimestamp.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ"
        )
        val normalized = rawTimestamp.trim().replace(Regex("""([+-]\d{2}):(\d{2})$"""), "$1$2")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try next ISO pattern
            }
        }
        return null
    }
}
