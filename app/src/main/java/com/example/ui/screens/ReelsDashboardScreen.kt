package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.InstagramSession
import com.example.model.ReelAutomation
import com.example.model.ReelSource
import com.example.model.TriggerMode
import com.example.model.UiState
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.MetallicCard
import com.example.ui.components.SilverPrimaryCta
import com.example.ui.components.SourcePill
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrushedAluminum
import com.example.ui.theme.DarkInk
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.LiveSilverSage
import com.example.ui.theme.LiveSilverSageContainer
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.SteelMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsDashboardScreen(
    reelsState: UiState<List<ReelAutomation>>,
    instagramSession: InstagramSession,
    isSyncing: Boolean,
    onSyncAndRun: () -> Unit,
    onToggleAutomation: (reelId: String, enabled: Boolean) -> Unit,
    onOpenReelEditor: (reelId: String) -> Unit,
    onOpenConnectTab: () -> Unit,
    onAddReelLink: (url: String, title: String, triggerWord: String, dmMessage: String, publicReplyEnabled: Boolean, publicReplyText: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = PlatinumSilver
                    )
                    if (instagramSession.connected) {
                        StatusPill(
                            label = "@${instagramSession.instagramUsername}",
                            containerColor = LiveSilverSageContainer,
                            contentColor = LiveSilverSage,
                            showDot = true
                        )
                    } else {
                        StatusPill(
                            label = "MANUAL LINK MODE",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = BrushedAluminum
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (instagramSession.connected) {
                        OutlinedButton(
                            onClick = onSyncAndRun,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sync_and_run_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = PlatinumSilver
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = stringResource(R.string.sync_and_run),
                                    modifier = Modifier.size(18.dp),
                                    tint = PlatinumSilver
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sync_and_run),
                                style = MaterialTheme.typography.labelLarge,
                                color = PlatinumSilver
                            )
                        }
                    }

                    Button(
                        onClick = { showAddSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlatinumSilver,
                            contentColor = DarkInk
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_reel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_reel_link),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.add_reel_link),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (reelsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PlatinumSilver)
                    }
                }

                is UiState.Error -> {
                    MetallicCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Could not load Reels",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = reelsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrushedAluminum
                        )
                    }
                }

                is UiState.Success -> {
                    val reels = reelsState.data
                    val activeCount = reels.count { it.automationEnabled }
                    val totalDmsSent = reels.sumOf { it.sentCount }

                    // Compact 2-Metric Strip
                    MetallicCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetricBlock(
                                label = "ACTIVE REELS",
                                value = "$activeCount / ${reels.size}",
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(32.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            MetricBlock(
                                label = "AUTOMATED DMS",
                                value = totalDmsSent.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (reels.isEmpty()) {
                        EmptyReelsState(
                            onAddReelClick = { showAddSheet = true },
                            onConnectClick = onOpenConnectTab
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("reels_list"),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            items(reels, key = { it.id }) { reel ->
                                ReelAutomationCard(
                                    reel = reel,
                                    onClick = { onOpenReelEditor(reel.id) },
                                    onToggle = { enabled -> onToggleAutomation(reel.id, enabled) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddReelLinkBottomSheet(
            onDismiss = { showAddSheet = false },
            onSubmit = { url, title, triggerWord, dmMessage, replyEnabled, replyText ->
                showAddSheet = false
                onAddReelLink(url, title, triggerWord, dmMessage, replyEnabled, replyText)
            }
        )
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = PlatinumSilver,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SteelMuted
        )
    }
}

@Composable
private fun ReelAutomationCard(
    reel: ReelAutomation,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val triggerSummary = when (reel.resolvedTriggerMode()) {
        TriggerMode.ANY_COMMENT -> "Any comment"
        TriggerMode.SPECIFIC_WORDS -> {
            if (reel.triggerKeywords.isEmpty()) "No keywords set"
            else reel.triggerKeywords.take(3).joinToString(", ") { "\"$it\"" } +
                if (reel.triggerKeywords.size > 3) " +${reel.triggerKeywords.size - 3}" else ""
        }
    }

    MetallicCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reel_card_${reel.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GraphiteSurface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                if (!reel.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = reel.thumbnailUrl,
                        contentDescription = reel.title,
                        placeholder = painterResource(R.drawable.img_reel_placeholder_1796838253212),
                        error = painterResource(R.drawable.img_reel_placeholder_1796838253212),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_reel_placeholder_1796838253212),
                        contentDescription = reel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveStatusPill(enabled = reel.automationEnabled)
                    SourcePill(isInstagram = reel.resolvedSource() == ReelSource.INSTAGRAM)
                }

                Text(
                    text = reel.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PlatinumSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = BrushedAluminum,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = triggerSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = BrushedAluminum,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Switch(
                checked = reel.automationEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DarkInk,
                    checkedTrackColor = PlatinumSilver,
                    uncheckedThumbColor = BrushedAluminum,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                modifier = Modifier.testTag("reel_toggle_${reel.id}")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val replySummary = if (reel.publicReplyEnabled && reel.publicReplyText.isNotBlank()) {
                "Reply ON"
            } else {
                "Reply OFF"
            }
            val footerPrefix = if (reel.dmLink.isNotBlank()) "DM + Link ready" else "Tap to customize DM"
            Text(
                text = "$footerPrefix • $replySummary • ${reel.sentCount} sent",
                style = MaterialTheme.typography.bodySmall,
                color = SteelMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Customize automation",
                tint = BrushedAluminum,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyReelsState(
    onAddReelClick: () -> Unit,
    onConnectClick: () -> Unit
) {
    MetallicCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Movie,
                contentDescription = null,
                tint = BrushedAluminum,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.empty_reels_title),
                style = MaterialTheme.typography.titleLarge,
                color = PlatinumSilver
            )
            Text(
                text = stringResource(R.string.empty_reels_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = BrushedAluminum
            )
            Spacer(modifier = Modifier.height(4.dp))
            SilverPrimaryCta(
                text = "Paste a Reel Link",
                onClick = onAddReelClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_add_reel_cta")
            )
            TextButton(
                onClick = onConnectClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_connect_instagram_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
                    contentDescription = null,
                    tint = BrushedAluminum,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Or Connect Instagram Page (Free)",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrushedAluminum
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReelLinkBottomSheet(
    onDismiss: () -> Unit,
    onSubmit: (url: String, title: String, triggerWord: String, dmMessage: String, publicReplyEnabled: Boolean, publicReplyText: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var reelUrl by remember { mutableStateOf("") }
    var reelTitle by remember { mutableStateOf("") }
    var triggerWord by remember { mutableStateOf("news") }
    var dmMessage by remember { mutableStateOf("Here is the link you requested:") }
    var publicReplyEnabled by remember { mutableStateOf(true) }
    var publicReplyText by remember { mutableStateOf("Sent to your DM!") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = PlatinumSilver
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Instagram Reel",
                style = MaterialTheme.typography.headlineSmall,
                color = PlatinumSilver
            )
            Text(
                text = "Paste your Reel link to customize its trigger word, DM, and comment reply right away.",
                style = MaterialTheme.typography.bodySmall,
                color = BrushedAluminum
            )

            OutlinedTextField(
                value = reelUrl,
                onValueChange = { reelUrl = it },
                label = { Text("Instagram Reel URL") },
                placeholder = { Text("https://www.instagram.com/reel/...") },
                singleLine = true,
                colors = monochromeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_reel_url_input")
            )

            OutlinedTextField(
                value = reelTitle,
                onValueChange = { reelTitle = it },
                label = { Text("Reel Title (optional)") },
                placeholder = { Text("e.g., Daily Newspaper Analysis") },
                singleLine = true,
                colors = monochromeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_reel_title_input")
            )

            OutlinedTextField(
                value = triggerWord,
                onValueChange = { triggerWord = it },
                label = { Text("Starter Trigger Word") },
                placeholder = { Text("e.g., news") },
                singleLine = true,
                colors = monochromeTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_reel_trigger_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Enable Comment Reply",
                        style = MaterialTheme.typography.titleSmall,
                        color = PlatinumSilver
                    )
                    Text(
                        text = "Reply publicly under the comment after DMing",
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
                    modifier = Modifier.testTag("add_reel_reply_switch")
                )
            }

            if (publicReplyEnabled) {
                OutlinedTextField(
                    value = publicReplyText,
                    onValueChange = { publicReplyText = it },
                    label = { Text("Custom Comment Reply") },
                    placeholder = { Text("Sent to your DM!") },
                    singleLine = true,
                    colors = monochromeTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_reel_reply_input")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            SilverPrimaryCta(
                text = "Add & Customize DM",
                onClick = {
                    onSubmit(
                        reelUrl,
                        reelTitle,
                        triggerWord,
                        dmMessage,
                        publicReplyEnabled,
                        publicReplyText
                    )
                },
                enabled = reelUrl.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_add_reel_button")
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun monochromeTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PlatinumSilver,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = PlatinumSilver,
    unfocusedLabelColor = BrushedAluminum,
    focusedTextColor = PlatinumSilver,
    unfocusedTextColor = PlatinumSilver,
    cursorColor = PlatinumSilver,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
)
