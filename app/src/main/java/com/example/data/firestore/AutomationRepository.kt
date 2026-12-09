package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.domain.ReelUrlParser
import com.example.model.DeliveryStatus
import com.example.model.DmActivityLog
import com.example.model.KeywordMatchType
import com.example.model.LogMode
import com.example.model.ReelAutomation
import com.example.model.ReelSource
import com.example.model.TriggerMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface AutomationStore {
    fun observeReels(): Flow<List<ReelAutomation>>
    fun observeLogs(): Flow<List<DmActivityLog>>
    suspend fun addManualReel(
        title: String,
        reelUrl: String,
        shortcode: String,
        defaultTriggerWord: String = "news",
        defaultDmMessage: String = "Thanks for commenting! Here is the link you requested:",
        publicReplyEnabled: Boolean = true,
        publicReplyText: String = "Sent to your DM!"
    ): Result<String>
    suspend fun toggleAutomation(reelId: String, enabled: Boolean): Result<Unit>
    suspend fun updateReelRule(reel: ReelAutomation): Result<Unit>
    suspend fun deleteReel(reelId: String): Result<Unit>
    suspend fun upsertInstagramReel(
        existingReels: List<ReelAutomation>,
        instagramMediaId: String,
        title: String,
        permalink: String,
        shortcode: String,
        thumbnailUrl: String?
    ): Result<String>
    suspend fun recordDmDelivery(
        reelId: String,
        newSentCount: Long,
        repliedCommentIds: List<String>
    ): Result<Unit>
    suspend fun addActivityLog(
        reelId: String,
        reelTitle: String,
        commentId: String,
        commenterUsername: String,
        commentText: String,
        matchedTrigger: String,
        sentDmPreview: String,
        mode: LogMode,
        status: DeliveryStatus,
        errorMessage: String? = null
    ): Result<Unit>
    suspend fun deleteLog(logId: String): Result<Unit>
}

class AutomationRepository(private val db: FirebaseFirestore) : AutomationStore {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    override fun observeReels(): Flow<List<ReelAutomation>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/reels"
        emitAll(
            db.collection("users").document(uid).collection("reels")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReelAutomation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeLogs(): Flow<List<DmActivityLog>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/dm_logs"
        emitAll(
            db.collection("users").document(uid).collection("dm_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DmActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addManualReel(
        title: String,
        reelUrl: String,
        shortcode: String,
        defaultTriggerWord: String,
        defaultDmMessage: String,
        publicReplyEnabled: Boolean,
        publicReplyText: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels"
        return try {
            val uid = requireUserId()
            val cleanTitle = com.example.security.SecurityValidator.sanitizeUserText(title, 140)
            require(cleanTitle.isNotEmpty()) { "Reel title cannot be empty." }
            val cleanUrl = reelUrl.trim().take(500)
            val cleanShortcode = shortcode.trim().take(64)
            val cleanPublicReply = com.example.security.SecurityValidator.sanitizeUserText(publicReplyText, 300)
                .ifEmpty { "Sent to your DM!" }
            val docRef = db.collection("users").document(uid).collection("reels").document()
            docPath = docRef.path

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "reelUrl" to cleanUrl,
                "shortcode" to cleanShortcode,
                "source" to ReelSource.MANUAL.name,
                "automationEnabled" to true,
                "triggerMode" to TriggerMode.SPECIFIC_WORDS.name,
                "triggerKeywords" to listOf(com.example.security.SecurityValidator.sanitizeUserText(defaultTriggerWord, 60)).filter { it.isNotEmpty() },
                "matchType" to KeywordMatchType.CONTAINS.name,
                "dmMessage" to com.example.security.SecurityValidator.sanitizeUserText(defaultDmMessage, 1000).ifEmpty { "Here is your link!" },
                "dmLink" to "",
                "publicReplyEnabled" to publicReplyEnabled,
                "publicReplyText" to cleanPublicReply,
                "includePastComments" to true,
                "sentCount" to 0L,
                "repliedCommentIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleAutomation(reelId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID is required." }
            val docRef = db.collection("users").document(uid).collection("reels").document(reelId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "automationEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateReelRule(reel: ReelAutomation): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels/${reel.id}"
        return try {
            val uid = requireUserId()
            require(reel.id.isNotBlank()) { "Reel ID is required." }
            val cleanTitle = com.example.security.SecurityValidator.sanitizeUserText(reel.title, 140)
            val cleanMessage = com.example.security.SecurityValidator.sanitizeUserText(reel.dmMessage, 1000)
            require(cleanTitle.isNotEmpty()) { "Reel title is required." }
            require(cleanMessage.isNotEmpty()) { "DM message cannot be empty." }

            val cleanKeywords = reel.triggerKeywords
                .map { com.example.security.SecurityValidator.sanitizeUserText(it, 60) }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .take(20)

            require(ReelUrlParser.isValidDestinationLink(reel.dmLink)) {
                "Destination link must be a valid public HTTPS/HTTP URL."
            }
            val normalizedLink = ReelUrlParser.normalizeDestinationLink(reel.dmLink).take(500)
            val parsedLink = ReelUrlParser.parse(reel.reelUrl)
            val cleanUrl = (parsedLink?.canonicalUrl ?: reel.reelUrl.trim()).take(500)
            val cleanShortcode = (parsedLink?.shortcode ?: reel.shortcode.trim()).take(64)

            val cleanPublicReply = com.example.security.SecurityValidator.sanitizeUserText(reel.publicReplyText, 300)
            if (reel.publicReplyEnabled) {
                require(cleanPublicReply.isNotEmpty()) {
                    "Enter a custom comment reply or turn off Comment Reply."
                }
            }

            val docRef = db.collection("users").document(uid).collection("reels").document(reel.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "reelUrl" to cleanUrl,
                    "shortcode" to cleanShortcode,
                    "automationEnabled" to reel.automationEnabled,
                    "triggerMode" to reel.resolvedTriggerMode().name,
                    "triggerKeywords" to cleanKeywords,
                    "matchType" to reel.resolvedMatchType().name,
                    "dmMessage" to cleanMessage,
                    "dmLink" to normalizedLink,
                    "publicReplyEnabled" to reel.publicReplyEnabled,
                    "publicReplyText" to cleanPublicReply,
                    "includePastComments" to reel.includePastComments,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteReel(reelId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID is required." }
            val docRef = db.collection("users").document(uid).collection("reels").document(reelId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun upsertInstagramReel(
        existingReels: List<ReelAutomation>,
        instagramMediaId: String,
        title: String,
        permalink: String,
        shortcode: String,
        thumbnailUrl: String?
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140).ifEmpty { "Instagram Reel" }
            val cleanPermalink = permalink.trim().take(500)
            val cleanShortcode = shortcode.trim().take(64)
            val cleanThumb = thumbnailUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

            val matchedExisting = existingReels.firstOrNull { existing ->
                existing.instagramMediaId == instagramMediaId ||
                    (cleanShortcode.isNotEmpty() && existing.shortcode.equals(cleanShortcode, ignoreCase = true))
            }

            if (matchedExisting != null) {
                val docRef = db.collection("users").document(uid).collection("reels").document(matchedExisting.id)
                docPath = docRef.path
                val updateMap = mutableMapOf<String, Any>(
                    "instagramMediaId" to instagramMediaId.take(128),
                    "title" to matchedExisting.title.ifBlank { cleanTitle }.take(140),
                    "reelUrl" to cleanPermalink,
                    "shortcode" to cleanShortcode,
                    "source" to ReelSource.INSTAGRAM.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanThumb != null) {
                    updateMap["thumbnailUrl"] = cleanThumb
                }
                docRef.update(updateMap).await()
                Result.success(matchedExisting.id)
            } else {
                val docRef = db.collection("users").document(uid).collection("reels").document()
                docPath = docRef.path
                val createMap = mapOf<String, Any?>(
                    "userId" to uid,
                    "instagramMediaId" to instagramMediaId.take(128),
                    "title" to cleanTitle,
                    "reelUrl" to cleanPermalink,
                    "shortcode" to cleanShortcode,
                    "thumbnailUrl" to cleanThumb,
                    "source" to ReelSource.INSTAGRAM.name,
                    "automationEnabled" to false,
                    "triggerMode" to TriggerMode.SPECIFIC_WORDS.name,
                    "triggerKeywords" to listOf("link"),
                    "matchType" to KeywordMatchType.CONTAINS.name,
                    "dmMessage" to "Thanks for commenting! Here is the link you asked for:",
                    "dmLink" to "",
                    "publicReplyEnabled" to false,
                    "publicReplyText" to "Sent to your DM!",
                    "includePastComments" to true,
                    "sentCount" to 0L,
                    "repliedCommentIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun recordDmDelivery(
        reelId: String,
        newSentCount: Long,
        repliedCommentIds: List<String>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID is required." }
            val docRef = db.collection("users").document(uid).collection("reels").document(reelId)
            docPath = docRef.path
            val boundedIds = repliedCommentIds.distinct().takeLast(500)
            docRef.update(
                mapOf(
                    "sentCount" to newSentCount.coerceAtLeast(0L),
                    "repliedCommentIds" to boundedIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/dm_logs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("dm_logs").document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "reelId" to reelId.take(128).ifBlank { "manual_reel" },
                "reelTitle" to reelTitle.trim().take(140).ifBlank { "Untitled Reel" },
                "commentId" to commentId.trim().take(128).ifBlank { "test_${System.currentTimeMillis()}" },
                "commenterUsername" to commenterUsername.trim().take(80).ifBlank { "commenter" },
                "commentText" to commentText.trim().take(500).ifBlank { "(comment)" },
                "matchedTrigger" to matchedTrigger.trim().take(120).ifBlank { "Any Comment" },
                "sentDmPreview" to sentDmPreview.trim().take(1500).ifBlank { "DM sent" },
                "mode" to mode.name,
                "status" to status.name,
                "errorMessage" to errorMessage?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteLog(logId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/dm_logs/$logId"
        return try {
            val uid = requireUserId()
            require(logId.isNotBlank()) { "Log ID is required." }
            val docRef = db.collection("users").document(uid).collection("dm_logs").document(logId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
