package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CommentAutomationEngine
import com.example.domain.EvaluationResult
import com.example.domain.ReelUrlParser
import com.example.model.KeywordMatchType
import com.example.model.ReelAutomation
import com.example.model.TriggerMode
import com.example.ui.components.DmPreviewBubble
import com.example.ui.components.MetallicCard
import com.example.ui.components.SilverPrimaryCta
import com.example.ui.theme.BrushedAluminum
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralContainer
import com.example.ui.theme.LiveSilverSage
import com.example.ui.theme.LiveSilverSageContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.SteelMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelEditorScreen(
    reel: ReelAutomation,
    isSaving: Boolean,
    isInstagramConnected: Boolean = false,
    isSyncing: Boolean = false,
    onBack: () -> Unit,
    onSave: (ReelAutomation) -> Unit,
    onDelete: (String) -> Unit,
    onLogTestTrigger: (ReelAutomation, String, EvaluationResult.Matched) -> Unit,
    onScanPastComments: (ReelAutomation) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var title by remember(reel.id) { mutableStateOf(reel.title) }
    var reelUrl by remember(reel.id) { mutableStateOf(reel.reelUrl) }
    var automationEnabled by remember(reel.id) { mutableStateOf(reel.automationEnabled) }
    var triggerMode by remember(reel.id) { mutableStateOf(reel.resolvedTriggerMode()) }
    var keywords by remember(reel.id) { mutableStateOf(reel.triggerKeywords) }
    var keywordDraft by remember { mutableStateOf("") }
    var matchType by remember(reel.id) { mutableStateOf(reel.resolvedMatchType()) }
    var dmMessage by remember(reel.id) { mutableStateOf(reel.dmMessage) }
    var dmLink by remember(reel.id) { mutableStateOf(reel.dmLink) }
    var publicReplyEnabled by remember(reel.id) { mutableStateOf(reel.publicReplyEnabled) }
    var publicReplyText by remember(reel.id) { mutableStateOf(reel.publicReplyText.ifBlank { "Sent to your DM!" }) }
    var includePastComments by remember(reel.id) { mutableStateOf(reel.includePastComments) }

    var sampleComment by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<EvaluationResult?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val draftReel = remember(
        reel, title, reelUrl, automationEnabled, triggerMode, keywords,
        matchType, dmMessage, dmLink, publicReplyEnabled, publicReplyText, includePastComments
    ) {
        reel.copy(
            title = title.trim().ifEmpty { reel.title },
            reelUrl = reelUrl.trim(),
            automationEnabled = automationEnabled,
            triggerMode = triggerMode.name,
            triggerKeywords = keywords,
            matchType = matchType.name,
            dmMessage = dmMessage,
            dmLink = dmLink,
            publicReplyEnabled = publicReplyEnabled,
            publicReplyText = publicReplyText,
            includePastComments = includePastComments
        )
    }

    val previewDmText = remember(dmMessage, dmLink) {
        CommentAutomationEngine.formatDmPayload(dmMessage, dmLink)
    }
    val previewPublicReply = remember(publicReplyEnabled, publicReplyText) {
        if (publicReplyEnabled && publicReplyText.isNotBlank()) {
            CommentAutomationEngine.formatPublicReply(publicReplyText, "follower")
        } else {
            null
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PlatinumSilver
                        )
                    }
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = "Reel Automation",
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumSilver
                        )
                        Text(
                            text = reel.shortcode.ifBlank { "Custom Reel Rule" },
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = automationEnabled,
                        onCheckedChange = { automationEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = DarkInk,
                            checkedTrackColor = PlatinumSilver
                        ),
                        modifier = Modifier.testTag("editor_active_switch")
                    )
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete Reel",
                            tint = BrushedAluminum
                        )
                    }
                }
            }

            // Scrollable Editor Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 0. Reel Identity
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "REEL DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reel Title") },
                        singleLine = true,
                        colors = monochromeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_title_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reelUrl,
                        onValueChange = { reelUrl = it },
                        label = { Text("Reel Link") },
                        singleLine = true,
                        colors = monochromeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_url_input")
                    )
                }

                // 1. Trigger Configuration
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "1. COMMENT TRIGGER",
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Choose when this automation fires on a comment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrushedAluminum
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Segmented Trigger Mode Switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBlack)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SegmentedOption(
                            label = stringResource(R.string.trigger_specific_words),
                            selected = triggerMode == TriggerMode.SPECIFIC_WORDS,
                            onClick = {
                                triggerMode = TriggerMode.SPECIFIC_WORDS
                                testResult = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_specific_words")
                        )
                        SegmentedOption(
                            label = stringResource(R.string.trigger_any_comment),
                            selected = triggerMode == TriggerMode.ANY_COMMENT,
                            onClick = {
                                triggerMode = TriggerMode.ANY_COMMENT
                                testResult = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_any_comment")
                        )
                    }

                    AnimatedVisibility(visible = triggerMode == TriggerMode.SPECIFIC_WORDS) {
                        Column(
                            modifier = Modifier.padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = keywordDraft,
                                    onValueChange = { keywordDraft = it },
                                    label = { Text("Add trigger word") },
                                    placeholder = { Text("e.g., news") },
                                    singleLine = true,
                                    colors = monochromeTextFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("keyword_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = keywordDraft.trim()
                                        if (clean.isNotEmpty() && keywords.none { it.equals(clean, ignoreCase = true) }) {
                                            keywords = (keywords + clean).take(20)
                                            keywordDraft = ""
                                            testResult = null
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("add_keyword_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add trigger word",
                                        tint = PlatinumSilver
                                    )
                                }
                            }

                            if (keywords.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    keywords.forEach { word ->
                                        InputChip(
                                            selected = true,
                                            onClick = {
                                                keywords = keywords.filterNot { it == word }
                                                testResult = null
                                            },
                                            label = {
                                                Text(
                                                    text = word,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove $word",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            colors = InputChipDefaults.inputChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                selectedLabelColor = PlatinumSilver,
                                                selectedTrailingIconColor = BrushedAluminum
                                            )
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = matchType == KeywordMatchType.CONTAINS,
                                    onClick = { matchType = KeywordMatchType.CONTAINS },
                                    label = { Text(stringResource(R.string.match_contains)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PlatinumSilver,
                                        selectedLabelColor = DarkInk
                                    ),
                                    modifier = Modifier.testTag("match_contains_chip")
                                )
                                FilterChip(
                                    selected = matchType == KeywordMatchType.EXACT,
                                    onClick = { matchType = KeywordMatchType.EXACT },
                                    label = { Text(stringResource(R.string.match_exact)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PlatinumSilver,
                                        selectedLabelColor = DarkInk
                                    ),
                                    modifier = Modifier.testTag("match_exact_chip")
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = triggerMode == TriggerMode.ANY_COMMENT) {
                        Text(
                            text = "Every matching comment on this Reel will automatically trigger your DM (once per comment).",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrushedAluminum,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Include past comments",
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumSilver
                            )
                            Text(
                                text = "Also DM unreplied comments already posted on this Reel (within Meta's 7-day window; automatically skips anyone you've already sent a DM to, with or without a comment reply).",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrushedAluminum
                            )
                        }
                        Switch(
                            checked = includePastComments,
                            onCheckedChange = { includePastComments = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DarkInk,
                                checkedTrackColor = PlatinumSilver
                            ),
                            modifier = Modifier.testTag("include_past_comments_switch")
                        )
                    }

                    if (isInstagramConnected && !reel.instagramMediaId.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onScanPastComments(draftReel) },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scan_past_comments_button")
                        ) {
                            Text(
                                text = if (isSyncing) "Scanning past comments..." else "Scan & Send to Unreplied Past Comments Now",
                                style = MaterialTheme.typography.labelLarge,
                                color = PlatinumSilver
                            )
                        }
                    }
                }

                // 2. DM Message & Link Composer
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "2. AUTOMATIC DM & LINK",
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = dmMessage,
                        onValueChange = { dmMessage = it },
                        label = { Text("Custom DM Message") },
                        placeholder = { Text("Hey! Here is today's newspaper analysis link:") },
                        minLines = 3,
                        maxLines = 6,
                        colors = monochromeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dm_message_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = dmLink,
                        onValueChange = { dmLink = it },
                        label = { Text("Link to Send (optional)") },
                        placeholder = { Text("https://yoursite.com/newspaper-analysis") },
                        singleLine = true,
                        colors = monochromeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dm_link_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    DmPreviewBubble(
                        formattedDm = previewDmText,
                        publicReply = previewPublicReply
                    )
                }

                // 3. Comment Reply (Toggle + Per-Reel Custom Text)
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "3. COMMENT REPLY",
                                style = MaterialTheme.typography.labelSmall,
                                color = SteelMuted
                            )
                            Text(
                                text = "Enable comment reply",
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumSilver
                            )
                            Text(
                                text = "Automatically reply under the commenter's comment on this Reel after sending the DM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrushedAluminum
                            )
                        }
                        Switch(
                            checked = publicReplyEnabled,
                            onCheckedChange = { publicReplyEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DarkInk,
                                checkedTrackColor = PlatinumSilver
                            ),
                            modifier = Modifier.testTag("public_reply_switch")
                        )
                    }

                    AnimatedVisibility(visible = publicReplyEnabled) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = publicReplyText,
                                onValueChange = { publicReplyText = it },
                                label = { Text("Custom Comment Reply") },
                                placeholder = { Text("e.g., Sent to your DM, @{username}!") },
                                supportingText = {
                                    Text(
                                        text = "Tip: Use {username} to mention the commenter automatically.",
                                        color = SteelMuted
                                    )
                                },
                                minLines = 2,
                                maxLines = 4,
                                colors = monochromeTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("public_reply_input")
                            )

                            val quickReplies = listOf(
                                "Sent to your DM!",
                                "Check your DMs!",
                                "Sent @{username}, check DMs!"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickReplies.forEachIndexed { idx, preset ->
                                    FilterChip(
                                        selected = publicReplyText.trim() == preset,
                                        onClick = {
                                            publicReplyText = preset
                                            testResult = null
                                        },
                                        label = {
                                            Text(
                                                text = preset,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PlatinumSilver,
                                            selectedLabelColor = DarkInk
                                        ),
                                        modifier = Modifier.testTag("reply_preset_$idx")
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Inline Quick Trigger Tester
                MetallicCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = "4. TEST THIS AUTOMATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Type any sample comment to verify your trigger rule before running live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrushedAluminum
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = sampleComment,
                            onValueChange = { sampleComment = it },
                            label = { Text("Sample comment") },
                            placeholder = { Text("e.g., news please!") },
                            singleLine = true,
                            colors = monochromeTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sample_comment_input")
                        )
                        OutlinedButton(
                            onClick = {
                                testResult = CommentAutomationEngine.evaluateComment(
                                    rule = draftReel,
                                    commentId = "",
                                    commentText = sampleComment,
                                    ignorePausedState = true,
                                    commenterUsername = "follower"
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("run_trigger_test_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = stringResource(R.string.test_trigger),
                                tint = PlatinumSilver
                            )
                        }
                    }

                    val eval = testResult
                    if (eval != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        when (eval) {
                            is EvaluationResult.Matched -> {
                                Surface(
                                    color = LiveSilverSageContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("test_result_matched")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = LiveSilverSage,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "TRIGGERED • Matched \"${eval.matchedTrigger}\"",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = LiveSilverSage
                                            )
                                        }
                                        Text(
                                            text = eval.formattedDm,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PlatinumSilver
                                        )
                                        if (!eval.publicReply.isNullOrBlank()) {
                                            Text(
                                                text = "Comment Reply: ${eval.publicReply}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = BrushedAluminum,
                                                modifier = Modifier.testTag("test_result_comment_reply")
                                            )
                                        }
                                        TextButton(
                                            onClick = { onLogTestTrigger(draftReel, sampleComment, eval) },
                                            modifier = Modifier.testTag("log_test_run_button")
                                        ) {
                                            Text(
                                                text = "Save Test Run to Activity Log",
                                                color = LiveSilverSage
                                            )
                                        }
                                    }
                                }
                            }

                            is EvaluationResult.Skipped -> {
                                Surface(
                                    color = ErrorCoralContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("test_result_skipped")
                                ) {
                                    Text(
                                        text = "NOT TRIGGERED • ${eval.reason.userMessage}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorCoral,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Surface(
                        color = ErrorCoralContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCoral,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Sticky Bottom Save Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack.copy(alpha = 0.94f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                SilverPrimaryCta(
                    text = if (isSaving) "Saving..." else stringResource(R.string.save_automation),
                    enabled = !isSaving,
                    onClick = {
                        val pendingKeyword = keywordDraft.trim()
                        val finalKeywords = if (pendingKeyword.isNotEmpty() &&
                            keywords.none { it.equals(pendingKeyword, ignoreCase = true) }
                        ) {
                            (keywords + pendingKeyword).take(20)
                        } else {
                            keywords
                        }

                        when {
                            title.isBlank() -> validationError = "Enter a short title for this Reel."
                            triggerMode == TriggerMode.SPECIFIC_WORDS && finalKeywords.isEmpty() ->
                                validationError = "Add at least one trigger word or switch to Any Comment."
                            dmMessage.isBlank() -> validationError = "Enter the DM message to send to commenters."
                            !ReelUrlParser.isValidDestinationLink(dmLink) ->
                                validationError = "Enter a valid website link (e.g., https://example.com/news)."
                            publicReplyEnabled && publicReplyText.isBlank() ->
                                validationError = "Enter a custom comment reply or turn off Comment Reply."
                            else -> {
                                validationError = null
                                keywords = finalKeywords
                                keywordDraft = ""
                                onSave(draftReel.copy(triggerKeywords = finalKeywords))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_automation_button")
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = PlatinumSilver,
            textContentColor = BrushedAluminum,
            title = { Text("Remove Reel Automation?") },
            text = { Text("This deletes the saved trigger and DM template for \"${reel.title}\".") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(reel.id)
                    }
                ) {
                    Text("Remove", color = ErrorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = PlatinumSilver)
                }
            }
        )
    }
}

@Composable
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) PlatinumSilver else ObsidianBlack)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) DarkInk else BrushedAluminum,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
