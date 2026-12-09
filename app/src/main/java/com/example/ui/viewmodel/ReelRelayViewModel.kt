package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.AutomationStore
import com.example.data.instagram.InstagramSessionStore
import com.example.data.instagram.InstagramSyncService
import com.example.domain.EvaluationResult
import com.example.domain.ReelUrlParser
import com.example.model.DeliveryStatus
import com.example.model.DmActivityLog
import com.example.model.InstagramSession
import com.example.model.LogMode
import com.example.model.ReelAutomation
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActionFeedbackState(
    val busy: Boolean = false,
    val connectingInstagram: Boolean = false,
    val syncingInstagram: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

class ReelRelayViewModel(
    private val store: AutomationStore,
    private val sessionStore: InstagramSessionStore,
    private val syncService: InstagramSyncService
) : ViewModel() {

    val reelsState: StateFlow<UiState<List<ReelAutomation>>> = store.observeReels()
        .map<List<ReelAutomation>, UiState<List<ReelAutomation>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to load your Reels."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val logsState: StateFlow<UiState<List<DmActivityLog>>> = store.observeLogs()
        .map<List<DmActivityLog>, UiState<List<DmActivityLog>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to load activity logs."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val instagramSession: StateFlow<InstagramSession> = sessionStore.sessionFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = InstagramSession()
        )

    private val _actionState = MutableStateFlow(ActionFeedbackState())
    val actionState: StateFlow<ActionFeedbackState> = _actionState.asStateFlow()

    fun clearMessage() {
        _actionState.update { it.copy(message = null, isError = false) }
    }

    fun addReelByLink(
        rawUrl: String,
        rawTitle: String,
        defaultTriggerWord: String,
        defaultDmMessage: String,
        publicReplyEnabled: Boolean = true,
        publicReplyText: String = "Sent to your DM!",
        onCreated: (String) -> Unit
    ) {
        val parsed = ReelUrlParser.parse(rawUrl)
        if (parsed == null) {
            setMessage("Paste a valid Instagram Reel link (e.g., instagram.com/reel/...)", isError = true)
            return
        }

        val currentReels = (reelsState.value as? UiState.Success)?.data.orEmpty()
        val existing = currentReels.firstOrNull {
            it.shortcode.equals(parsed.shortcode, ignoreCase = true)
        }
        if (existing != null) {
            setMessage("This Reel is already in your list — opening its automation.", isError = false)
            onCreated(existing.id)
            return
        }

        val title = rawTitle.trim().ifEmpty { "Reel ${parsed.shortcode}" }

        viewModelScope.launch {
            _actionState.update { it.copy(busy = true) }
            val result = store.addManualReel(
                title = title,
                reelUrl = parsed.canonicalUrl,
                shortcode = parsed.shortcode,
                defaultTriggerWord = defaultTriggerWord.trim().ifEmpty { "news" },
                defaultDmMessage = defaultDmMessage.trim().ifEmpty {
                    "Here is the link you requested:"
                },
                publicReplyEnabled = publicReplyEnabled,
                publicReplyText = publicReplyText.trim().ifEmpty { "Sent to your DM!" }
            )
            _actionState.update { it.copy(busy = false) }
            result.onSuccess { reelId ->
                setMessage("Reel added! Customize its trigger, DM, and comment reply below.", isError = false)
                onCreated(reelId)
            }.onFailure { err ->
                setMessage(err.localizedMessage ?: "Failed to add Reel.", isError = true)
            }
        }
    }

    fun toggleAutomation(reelId: String, enabled: Boolean) {
        viewModelScope.launch {
            val result = store.toggleAutomation(reelId, enabled)
            result.onFailure { err ->
                setMessage(err.localizedMessage ?: "Failed to update automation status.", isError = true)
            }
        }
    }

    fun saveReelRule(updatedReel: ReelAutomation, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _actionState.update { it.copy(busy = true) }
            val result = store.updateReelRule(updatedReel)
            _actionState.update { it.copy(busy = false) }
            result.onSuccess {
                setMessage("Automation saved.", isError = false)
                onSaved()
            }.onFailure { err ->
                setMessage(err.localizedMessage ?: "Failed to save automation.", isError = true)
            }
        }
    }

    fun deleteReel(reelId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _actionState.update { it.copy(busy = true) }
            val result = store.deleteReel(reelId)
            _actionState.update { it.copy(busy = false) }
            result.onSuccess {
                setMessage("Reel removed.", isError = false)
                onDeleted()
            }.onFailure { err ->
                setMessage(err.localizedMessage ?: "Failed to remove Reel.", isError = true)
            }
        }
    }

    fun logTestTrigger(
        reel: ReelAutomation,
        sampleComment: String,
        result: EvaluationResult.Matched
    ) {
        viewModelScope.launch {
            val res = store.addActivityLog(
                reelId = reel.id,
                reelTitle = reel.title,
                commentId = "test_${System.currentTimeMillis()}",
                commenterUsername = "test_follower",
                commentText = sampleComment.trim(),
                matchedTrigger = result.matchedTrigger,
                sentDmPreview = result.formattedDm,
                mode = LogMode.TEST,
                status = DeliveryStatus.SENT
            )
            res.onSuccess {
                setMessage("Test trigger recorded in Activity.", isError = false)
            }.onFailure { err ->
                setMessage(err.localizedMessage ?: "Could not log test run.", isError = true)
            }
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            store.deleteLog(logId).onFailure { err ->
                setMessage(err.localizedMessage ?: "Failed to delete log entry.", isError = true)
            }
        }
    }

    fun connectInstagram(rawToken: String) {
        viewModelScope.launch {
            _actionState.update { it.copy(connectingInstagram = true, message = null, isError = false) }
            val verifyResult = syncService.verifyAccessToken(rawToken)
            verifyResult.onSuccess { verifiedSession ->
                sessionStore.saveSession(verifiedSession)
                val existingReels = (reelsState.value as? UiState.Success)?.data.orEmpty()
                val syncResult = syncService.syncReels(verifiedSession, existingReels)
                val syncedCount = syncResult.getOrElse { 0 }
                sessionStore.updateLastSync(System.currentTimeMillis())
                _actionState.update { it.copy(connectingInstagram = false) }
                setMessage(
                    "Connected @${verifiedSession.instagramUsername} • Synced $syncedCount Reels",
                    isError = false
                )
            }.onFailure { err ->
                _actionState.update { it.copy(connectingInstagram = false) }
                setMessage(err.localizedMessage ?: "Could not connect Instagram account.", isError = true)
            }
        }
    }

    fun disconnectInstagram() {
        viewModelScope.launch {
            sessionStore.clearSession()
            setMessage("Instagram page disconnected. Your saved rules remain intact.", isError = false)
        }
    }

    fun syncAndRunNow() {
        val session = instagramSession.value
        if (!session.connected) {
            setMessage("Connect your Instagram page in the Connect tab to sync live comments.", isError = true)
            return
        }
        viewModelScope.launch {
            _actionState.update { it.copy(syncingInstagram = true) }
            val existingReels = (reelsState.value as? UiState.Success)?.data.orEmpty()
            val result = syncService.syncAndRunAutomations(session, existingReels)
            sessionStore.updateLastSync(System.currentTimeMillis())
            _actionState.update { it.copy(syncingInstagram = false) }
            result.onSuccess { summary ->
                val replyNote = if (summary.sentCommentRepliesCount > 0) {
                    " • ${summary.sentCommentRepliesCount} replies"
                } else ""
                val alreadyNote = if (summary.skippedAlreadyRepliedCount > 0) {
                    " • ${summary.skippedAlreadyRepliedCount} already messaged"
                } else ""
                setMessage(
                    "Synced ${summary.syncedReelsCount} Reels • Checked ${summary.scannedCommentsCount} comments • Sent ${summary.sentDmsCount} DMs$replyNote$alreadyNote",
                    isError = false
                )
            }.onFailure { err ->
                setMessage(err.localizedMessage ?: "Instagram sync failed.", isError = true)
            }
        }
    }

    fun scanPastCommentsForReel(reel: ReelAutomation) {
        val session = instagramSession.value
        if (!session.connected) {
            setMessage("Connect your Instagram page in the Connect tab to scan past comments.", isError = true)
            return
        }
        viewModelScope.launch {
            _actionState.update { it.copy(syncingInstagram = true) }
            val result = syncService.runAutomationForSingleReel(session, reel)
            sessionStore.updateLastSync(System.currentTimeMillis())
            _actionState.update { it.copy(syncingInstagram = false) }
            result.onSuccess { summary ->
                val replyNote = if (summary.sentCommentRepliesCount > 0) {
                    " • ${summary.sentCommentRepliesCount} replies"
                } else ""
                val dedupNote = if (summary.skippedAlreadyRepliedCount > 0) {
                    " • ${summary.skippedAlreadyRepliedCount} already DMed"
                } else ""
                setMessage(
                    "Scanned ${summary.scannedCommentsCount} past & recent comments • Sent ${summary.sentDmsCount} DMs$replyNote$dedupNote",
                    isError = false
                )
            }.onFailure { err ->
                setMessage(err.localizedMessage ?: "Failed to scan past comments.", isError = true)
            }
        }
    }

    private fun setMessage(text: String, isError: Boolean) {
        _actionState.update { it.copy(message = text, isError = isError) }
    }
}
