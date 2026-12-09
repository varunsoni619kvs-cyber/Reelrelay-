package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TriggerMode {
    SPECIFIC_WORDS,
    ANY_COMMENT;

    companion object {
        fun fromRaw(raw: String?): TriggerMode =
            entries.firstOrNull { it.name == raw } ?: SPECIFIC_WORDS
    }
}

enum class KeywordMatchType {
    CONTAINS,
    EXACT;

    companion object {
        fun fromRaw(raw: String?): KeywordMatchType =
            entries.firstOrNull { it.name == raw } ?: CONTAINS
    }
}

enum class ReelSource {
    MANUAL,
    INSTAGRAM;

    companion object {
        fun fromRaw(raw: String?): ReelSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class LogMode {
    LIVE,
    TEST;

    companion object {
        fun fromRaw(raw: String?): LogMode =
            entries.firstOrNull { it.name == raw } ?: TEST
    }
}

enum class DeliveryStatus {
    SENT,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): DeliveryStatus =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

@Keep
@IgnoreExtraProperties
data class ReelAutomation(
    @DocumentId val id: String = "",
    val userId: String = "",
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
    val publicReplyEnabled: Boolean = false,
    val publicReplyText: String = "",
    val includePastComments: Boolean = true,
    val sentCount: Long = 0L,
    val repliedCommentIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedTriggerMode(): TriggerMode = TriggerMode.fromRaw(triggerMode)
    fun resolvedMatchType(): KeywordMatchType = KeywordMatchType.fromRaw(matchType)
    fun resolvedSource(): ReelSource = ReelSource.fromRaw(source)
}

@Keep
@IgnoreExtraProperties
data class DmActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reelId: String = "",
    val reelTitle: String = "",
    val commentId: String = "",
    val commenterUsername: String = "",
    val commentText: String = "",
    val matchedTrigger: String = "",
    val sentDmPreview: String = "",
    val mode: String = LogMode.TEST.name,
    val status: String = DeliveryStatus.SENT.name,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedMode(): LogMode = LogMode.fromRaw(mode)
    fun resolvedStatus(): DeliveryStatus = DeliveryStatus.fromRaw(status)
}

data class InstagramSession(
    val accessToken: String = "",
    val instagramUserId: String = "",
    val instagramUsername: String = "",
    val accountType: String = "",
    val lastSyncEpochMs: Long = 0L
) {
    val connected: Boolean
        get() = accessToken.isNotBlank() && instagramUserId.isNotBlank()
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
