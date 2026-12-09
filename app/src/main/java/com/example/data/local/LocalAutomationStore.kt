package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.firestore.AutomationStore
import com.example.domain.ReelUrlParser
import com.example.model.DeliveryStatus
import com.example.model.DmActivityLog
import com.example.model.KeywordMatchType
import com.example.model.LogMode
import com.example.model.ReelAutomation
import com.example.model.ReelSource
import com.example.model.TriggerMode
import com.example.security.SecurityValidator
import com.google.firebase.Timestamp
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date
import java.util.UUID

private val Context.localAutomationDataStore by preferencesDataStore(name = "reelrelay_local_store")

@JsonClass(generateAdapter = true)
data class LocalReelDto(
    val id: String,
    val instagramMediaId: String? = null,
    val reelUrl: String = "",
    val shortcode: String = "",
    val title: String = "",
    val thumbnailUrl: String? = null,
    val source: String = ReelSource.MANUAL.name,
    val automationEnabled: Boolean = true,
    val triggerMode: String = TriggerMode.SPECIFIC_WORDS.name,
    val triggerKeywords: List<String> = emptyList(),
    val matchType: String = KeywordMatchType.CONTAINS.name,
    val dmMessage: String = "",
    val dmLink: String = "",
    val publicReplyEnabled: Boolean = true,
    val publicReplyText: String = "Sent to your DM!",
    val includePastComments: Boolean = true,
    val sentCount: Long = 0L,
    val repliedCommentIds: List<String> = emptyList(),
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    fun toModel(): ReelAutomation = ReelAutomation(
        id = id,
        userId = "local_device",
        instagramMediaId = instagramMediaId,
        reelUrl = reelUrl,
        shortcode = shortcode,
        title = title,
        thumbnailUrl = thumbnailUrl,
        source = source,
        automationEnabled = automationEnabled,
        triggerMode = triggerMode,
        triggerKeywords = triggerKeywords,
        matchType = matchType,
        dmMessage = dmMessage,
        dmLink = dmLink,
        publicReplyEnabled = publicReplyEnabled,
        publicReplyText = publicReplyText,
        includePastComments = includePastComments,
        sentCount = sentCount,
        repliedCommentIds = repliedCommentIds,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )
}

@JsonClass(generateAdapter = true)
data class LocalLogDto(
    val id: String,
    val reelId: String,
    val reelTitle: String,
    val commentId: String,
    val commenterUsername: String,
    val commentText: String,
    val matchedTrigger: String,
    val sentDmPreview: String,
    val mode: String,
    val status: String,
    val errorMessage: String? = null,
    val createdAtMs: Long = 0L
) {
    fun toModel(): DmActivityLog = DmActivityLog(
        id = id,
        userId = "local_device",
        reelId = reelId,
        reelTitle = reelTitle,
        commentId = commentId,
        commenterUsername = commenterUsername,
        commentText = commentText,
        matchedTrigger = matchedTrigger,
        sentDmPreview = sentDmPreview,
        mode = mode,
        status = status,
        errorMessage = errorMessage,
        createdAt = Timestamp(Date(createdAtMs))
    )
}

class LocalAutomationStore(private val context: Context) : AutomationStore {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val reelsAdapter = moshi.adapter<List<LocalReelDto>>(
        Types.newParameterizedType(List::class.java, LocalReelDto::class.java)
    )
    private val logsAdapter = moshi.adapter<List<LocalLogDto>>(
        Types.newParameterizedType(List::class.java, LocalLogDto::class.java)
    )

    private object Keys {
        val REELS_JSON = stringPreferencesKey("local_reels_json")
        val LOGS_JSON = stringPreferencesKey("local_logs_json")
    }

    override fun observeReels(): Flow<List<ReelAutomation>> =
        context.localAutomationDataStore.data.map { prefs ->
            decodeReels(prefs[Keys.REELS_JSON])
                .sortedByDescending { it.updatedAtMs }
                .map { it.toModel() }
        }

    override fun observeLogs(): Flow<List<DmActivityLog>> =
        context.localAutomationDataStore.data.map { prefs ->
            decodeLogs(prefs[Keys.LOGS_JSON])
                .sortedByDescending { it.createdAtMs }
                .take(100)
                .map { it.toModel() }
        }

    override suspend fun addManualReel(
        title: String,
        reelUrl: String,
        shortcode: String,
        defaultTriggerWord: String,
        defaultDmMessage: String,
        publicReplyEnabled: Boolean,
        publicReplyText: String
    ): Result<String> = runCatching {
        val cleanTitle = SecurityValidator.sanitizeUserText(title, 140)
        require(cleanTitle.isNotEmpty()) { "Reel title cannot be empty." }
        val cleanTrigger = SecurityValidator.sanitizeUserText(defaultTriggerWord, 60)
        val cleanDm = SecurityValidator.sanitizeUserText(defaultDmMessage, 1000).ifEmpty { "Here is your link!" }
        val cleanReply = SecurityValidator.sanitizeUserText(publicReplyText, 300).ifEmpty { "Sent to your DM!" }
        val now = System.currentTimeMillis()
        val id = "reel_${UUID.randomUUID().toString().take(12)}"

        context.localAutomationDataStore.edit { prefs ->
            val list = decodeReels(prefs[Keys.REELS_JSON]).toMutableList()
            list.add(
                LocalReelDto(
                    id = id,
                    reelUrl = reelUrl.trim().take(500),
                    shortcode = shortcode.trim().take(64),
                    title = cleanTitle,
                    source = ReelSource.MANUAL.name,
                    automationEnabled = true,
                    triggerMode = TriggerMode.SPECIFIC_WORDS.name,
                    triggerKeywords = listOf(cleanTrigger).filter { it.isNotEmpty() },
                    matchType = KeywordMatchType.CONTAINS.name,
                    dmMessage = cleanDm,
                    dmLink = "",
                    publicReplyEnabled = publicReplyEnabled,
                    publicReplyText = cleanReply,
                    includePastComments = true,
                    sentCount = 0L,
                    repliedCommentIds = emptyList(),
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            prefs[Keys.REELS_JSON] = reelsAdapter.toJson(list)
        }
        id
    }

    override suspend fun toggleAutomation(reelId: String, enabled: Boolean): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        context.localAutomationDataStore.edit { prefs ->
            val updated = decodeReels(prefs[Keys.REELS_JSON]).map {
                if (it.id == reelId) it.copy(automationEnabled = enabled, updatedAtMs = now) else it
            }
            prefs[Keys.REELS_JSON] = reelsAdapter.toJson(updated)
        }
    }

    override suspend fun updateReelRule(reel: ReelAutomation): Result<Unit> = runCatching {
        require(reel.id.isNotBlank()) { "Reel ID is required." }
        val cleanTitle = SecurityValidator.sanitizeUserText(reel.title, 140)
        val cleanMessage = SecurityValidator.sanitizeUserText(reel.dmMessage, 1000)
        require(cleanTitle.isNotEmpty()) { "Reel title is required." }
        require(cleanMessage.isNotEmpty()) { "DM message cannot be empty." }
        require(ReelUrlParser.isValidDestinationLink(reel.dmLink)) {
            "Destination link must be a valid public HTTPS/HTTP URL."
        }
        val cleanReply = SecurityValidator.sanitizeUserText(reel.publicReplyText, 300)
        if (reel.publicReplyEnabled) {
            require(cleanReply.isNotEmpty()) { "Enter a custom comment reply or turn off Comment Reply." }
        }
        val cleanKeywords = reel.triggerKeywords
            .map { SecurityValidator.sanitizeUserText(it, 60) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(20)
        val parsed = ReelUrlParser.parse(reel.reelUrl)
        val now = System.currentTimeMillis()

        context.localAutomationDataStore.edit { prefs ->
            val updated = decodeReels(prefs[Keys.REELS_JSON]).map {
                if (it.id == reel.id) {
                    it.copy(
                        title = cleanTitle,
                        reelUrl = (parsed?.canonicalUrl ?: reel.reelUrl.trim()).take(500),
                        shortcode = (parsed?.shortcode ?: reel.shortcode.trim()).take(64),
                        automationEnabled = reel.automationEnabled,
                        triggerMode = reel.resolvedTriggerMode().name,
                        triggerKeywords = cleanKeywords,
                        matchType = reel.resolvedMatchType().name,
                        dmMessage = cleanMessage,
                        dmLink = ReelUrlParser.normalizeDestinationLink(reel.dmLink).take(500),
                        publicReplyEnabled = reel.publicReplyEnabled,
                        publicReplyText = cleanReply,
                        includePastComments = reel.includePastComments,
                        updatedAtMs = now
                    )
                } else {
                    it
                }
            }
            prefs[Keys.REELS_JSON] = reelsAdapter.toJson(updated)
        }
    }

    override suspend fun deleteReel(reelId: String): Result<Unit> = runCatching {
        context.localAutomationDataStore.edit { prefs ->
            val updated = decodeReels(prefs[Keys.REELS_JSON]).filterNot { it.id == reelId }
            prefs[Keys.REELS_JSON] = reelsAdapter.toJson(updated)
        }
    }

    override suspend fun upsertInstagramReel(
        existingReels: List<ReelAutomation>,
        instagramMediaId: String,
        title: String,
        permalink: String,
        shortcode: String,
        thumbnailUrl: String?
    ): Result<String> = runCatching {
        val cleanTitle = title.trim().take(140).ifEmpty { "Instagram Reel" }
        val cleanPermalink = permalink.trim().take(500)
        val cleanShortcode = shortcode.trim().take(64)
        val cleanThumb = thumbnailUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }
        val now = System.currentTimeMillis()
        var targetId = ""

        context.localAutomationDataStore.edit { prefs ->
            val current = decodeReels(prefs[Keys.REELS_JSON]).toMutableList()
            val index = current.indexOfFirst { existing ->
                existing.instagramMediaId == instagramMediaId ||
                    (cleanShortcode.isNotEmpty() && existing.shortcode.equals(cleanShortcode, ignoreCase = true))
            }
            if (index >= 0) {
                val existing = current[index]
                targetId = existing.id
                current[index] = existing.copy(
                    instagramMediaId = instagramMediaId.take(128),
                    title = existing.title.ifBlank { cleanTitle }.take(140),
                    reelUrl = cleanPermalink,
                    shortcode = cleanShortcode,
                    thumbnailUrl = cleanThumb ?: existing.thumbnailUrl,
                    source = ReelSource.INSTAGRAM.name,
                    updatedAtMs = now
                )
            } else {
                targetId = "ig_${UUID.randomUUID().toString().take(12)}"
                current.add(
                    LocalReelDto(
                        id = targetId,
                        instagramMediaId = instagramMediaId.take(128),
                        reelUrl = cleanPermalink,
                        shortcode = cleanShortcode,
                        title = cleanTitle,
                        thumbnailUrl = cleanThumb,
                        source = ReelSource.INSTAGRAM.name,
                        automationEnabled = false,
                        triggerMode = TriggerMode.SPECIFIC_WORDS.name,
                        triggerKeywords = listOf("link"),
                        matchType = KeywordMatchType.CONTAINS.name,
                        dmMessage = "Thanks for commenting! Here is the link you asked for:",
                        dmLink = "",
                        publicReplyEnabled = false,
                        publicReplyText = "Sent to your DM!",
                        includePastComments = true,
                        sentCount = 0L,
                        repliedCommentIds = emptyList(),
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
            }
            prefs[Keys.REELS_JSON] = reelsAdapter.toJson(current)
        }
        targetId
    }

    override suspend fun recordDmDelivery(
        reelId: String,
        newSentCount: Long,
        repliedCommentIds: List<String>
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val boundedIds = repliedCommentIds.distinct().takeLast(500)
        context.localAutomationDataStore.edit { prefs ->
            val updated = decodeReels(prefs[Keys.REELS_JSON]).map {
                if (it.id == reelId) {
                    it.copy(
                        sentCount = newSentCount.coerceAtLeast(0L),
                        repliedCommentIds = boundedIds,
                        updatedAtMs = now
                    )
                } else {
                    it
                }
            }
            prefs[Keys.REELS_JSON] = reelsAdapter.toJson(updated)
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
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        context.localAutomationDataStore.edit { prefs ->
            val logs = decodeLogs(prefs[Keys.LOGS_JSON]).toMutableList()
            logs.add(
                0,
                LocalLogDto(
                    id = "log_${UUID.randomUUID().toString().take(12)}",
                    reelId = reelId.take(128).ifBlank { "manual_reel" },
                    reelTitle = reelTitle.trim().take(140).ifBlank { "Untitled Reel" },
                    commentId = commentId.trim().take(128).ifBlank { "test_$now" },
                    commenterUsername = commenterUsername.trim().take(80).ifBlank { "commenter" },
                    commentText = commentText.trim().take(500).ifBlank { "(comment)" },
                    matchedTrigger = matchedTrigger.trim().take(120).ifBlank { "Any Comment" },
                    sentDmPreview = sentDmPreview.trim().take(1500).ifBlank { "DM sent" },
                    mode = mode.name,
                    status = status.name,
                    errorMessage = errorMessage?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                    createdAtMs = now
                )
            )
            prefs[Keys.LOGS_JSON] = logsAdapter.toJson(logs.take(150))
        }
    }

    override suspend fun deleteLog(logId: String): Result<Unit> = runCatching {
        context.localAutomationDataStore.edit { prefs ->
            val updated = decodeLogs(prefs[Keys.LOGS_JSON]).filterNot { it.id == logId }
            prefs[Keys.LOGS_JSON] = logsAdapter.toJson(updated)
        }
    }

    private fun decodeReels(raw: String?): List<LocalReelDto> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { reelsAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    private fun decodeLogs(raw: String?): List<LocalLogDto> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { logsAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }
}
