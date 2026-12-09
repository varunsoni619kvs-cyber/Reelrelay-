package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeliveryStatus
import com.example.model.DmActivityLog
import com.example.model.InstagramSession
import com.example.model.LogMode
import com.example.model.UiState
import com.example.ui.components.MetallicCard
import com.example.ui.components.SilverPrimaryCta
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrushedAluminum
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralContainer
import com.example.ui.theme.LiveSilverSage
import com.example.ui.theme.LiveSilverSageContainer
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.TestSilverBlue
import com.example.ui.theme.TestSilverBlueContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ActivityFilter { ALL, LIVE, TEST }

@Composable
fun ActivityScreen(
    logsState: UiState<List<DmActivityLog>>,
    onDeleteLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(ActivityFilter.ALL) }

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
            Text(
                text = stringResource(R.string.nav_activity),
                style = MaterialTheme.typography.headlineMedium,
                color = PlatinumSilver
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActivityFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = when (filter) {
                                    ActivityFilter.ALL -> "All"
                                    ActivityFilter.LIVE -> "Live DMs"
                                    ActivityFilter.TEST -> "Tests"
                                }
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PlatinumSilver,
                            selectedLabelColor = DarkInk
                        ),
                        modifier = Modifier.testTag("activity_filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (logsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PlatinumSilver)
                    }
                }

                is UiState.Error -> {
                    MetallicCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = logsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorCoral
                        )
                    }
                }

                is UiState.Success -> {
                    val filtered = remember(logsState.data, selectedFilter) {
                        when (selectedFilter) {
                            ActivityFilter.ALL -> logsState.data
                            ActivityFilter.LIVE -> logsState.data.filter { it.resolvedMode() == LogMode.LIVE }
                            ActivityFilter.TEST -> logsState.data.filter { it.resolvedMode() == LogMode.TEST }
                        }
                    }

                    if (filtered.isEmpty()) {
                        MetallicCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = BrushedAluminum,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.empty_activity_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PlatinumSilver
                                )
                                Text(
                                    text = stringResource(R.string.empty_activity_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrushedAluminum
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("activity_logs_list"),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            items(filtered, key = { it.id }) { log ->
                                ActivityLogCard(log = log, onDelete = { onDeleteLog(log.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogCard(
    log: DmActivityLog,
    onDelete: () -> Unit
) {
    val timestampLabel = remember(log.createdAt) {
        val date = log.createdAt?.toDate() ?: return@remember "Just now"
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(date)
    }

    MetallicCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    label = if (log.resolvedMode() == LogMode.LIVE) "LIVE" else "TEST",
                    containerColor = if (log.resolvedMode() == LogMode.LIVE) LiveSilverSageContainer else TestSilverBlueContainer,
                    contentColor = if (log.resolvedMode() == LogMode.LIVE) LiveSilverSage else TestSilverBlue
                )
                StatusPill(
                    label = log.status,
                    containerColor = if (log.resolvedStatus() == DeliveryStatus.SENT)
                        MaterialTheme.colorScheme.surfaceContainerHighest else ErrorCoralContainer,
                    contentColor = if (log.resolvedStatus() == DeliveryStatus.SENT)
                        PlatinumSilver else ErrorCoral
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete log entry",
                    tint = SteelMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = log.reelTitle,
            style = MaterialTheme.typography.titleMedium,
            color = PlatinumSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "@${log.commenterUsername} commented: \"${log.commentText}\"",
            style = MaterialTheme.typography.bodySmall,
            color = BrushedAluminum
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Matched: ${log.matchedTrigger} • $timestampLabel",
            style = MaterialTheme.typography.labelSmall,
            color = SteelMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = log.sentDmPreview,
            style = MaterialTheme.typography.bodySmall,
            color = PlatinumSilver,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        if (!log.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = log.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = ErrorCoral
            )
        }
    }
}

@Composable
fun ConnectScreen(
    instagramSession: InstagramSession,
    securitySettings: com.example.security.SecuritySettings = com.example.security.SecuritySettings(),
    userEmail: String?,
    userName: String?,
    isConnecting: Boolean,
    isSyncing: Boolean,
    onConnectInstagram: (String) -> Unit,
    onDisconnectInstagram: () -> Unit,
    onSyncAndRun: () -> Unit,
    onToggleScreenPrivacy: (Boolean) -> Unit = {},
    onEnableVaultPasscode: (String, (String?) -> Unit) -> Unit = { _, _ -> },
    onDisableVaultPasscode: () -> Unit = {},
    onSignOut: () -> Unit,
    isLocalMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    var tokenInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(!instagramSession.connected) }
    var showPasscodeDialog by remember { mutableStateOf(false) }
    val integrityStatus = remember { com.example.security.SecurityValidator.checkDeviceIntegrity() }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.nav_connect),
                style = MaterialTheme.typography.headlineMedium,
                color = PlatinumSilver
            )

            // Instagram Graph API Card
            MetallicCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.connect_instagram_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = PlatinumSilver
                    )
                    StatusPill(
                        label = if (instagramSession.connected) "CONNECTED" else "FREE API",
                        containerColor = if (instagramSession.connected) LiveSilverSageContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (instagramSession.connected) LiveSilverSage else BrushedAluminum,
                        showDot = instagramSession.connected
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.connect_instagram_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedAluminum
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (instagramSession.connected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = LiveSilverSage,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "@${instagramSession.instagramUsername}",
                                style = MaterialTheme.typography.titleMedium,
                                color = PlatinumSilver
                            )
                            Text(
                                text = "${instagramSession.accountType} • AES-256-GCM hardware-encrypted on device",
                                style = MaterialTheme.typography.bodySmall,
                                color = SteelMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SilverPrimaryCta(
                            text = if (isSyncing) "Syncing..." else stringResource(R.string.sync_and_run),
                            enabled = !isSyncing,
                            onClick = onSyncAndRun,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_sync_now_button")
                        )
                        OutlinedButton(
                            onClick = onDisconnectInstagram,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("disconnect_instagram_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LinkOff,
                                contentDescription = stringResource(R.string.disconnect_instagram),
                                tint = BrushedAluminum,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Instagram Access Token") },
                        placeholder = { Text("Paste your free Meta Graph API token") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showToken = !showToken }) {
                                Text(
                                    text = if (showToken) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrushedAluminum
                                )
                            }
                        },
                        colors = monochromeTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("instagram_token_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SilverPrimaryCta(
                        text = if (isConnecting) "Verifying..." else stringResource(R.string.verify_and_connect),
                        enabled = !isConnecting && tokenInput.isNotBlank(),
                        onClick = { onConnectInstagram(tokenInput) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_connect_button")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = { showGuide = !showGuide },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.testTag("toggle_free_setup_guide")
                ) {
                    Text(
                        text = "How to get a free Instagram token (3 steps)",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrushedAluminum
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = BrushedAluminum
                    )
                }

                AnimatedVisibility(visible = showGuide) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        GuideStep("1", "Switch your Instagram account to Creator or Business (free in Instagram settings).")
                        GuideStep("2", "In Meta for Developers (free), create an app and add 'Instagram API with Instagram Login'.")
                        GuideStep("3", "Generate a User Token with instagram_business_basic, instagram_business_manage_comments, and instagram_business_manage_messages, then paste it above.")
                    }
                }
            }

            // Multi-Layer Security Shield Card
            MetallicCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_shield_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Security Shield",
                        style = MaterialTheme.typography.titleLarge,
                        color = PlatinumSilver
                    )
                    StatusPill(
                        label = if (securitySettings.vaultLockEnabled) "6 LAYERS ACTIVE" else "5 LAYERS ACTIVE",
                        containerColor = LiveSilverSageContainer,
                        contentColor = LiveSilverSage,
                        showDot = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SecurityLayerRow("Hardware Keystore", "Instagram tokens encrypted via AES-256-GCM")
                    SecurityLayerRow("Passwordless Auth", "Google Sign-In + per-user cloud isolation")
                    SecurityLayerRow("Strict HTTPS & Host Guard", "TLS 1.2+ only, graph.instagram.com allowlist, zero log leaks")
                    SecurityLayerRow("Backup & Injection Guard", "ADB backup disabled, unsafe links & control chars blocked")
                    SecurityLayerRow(
                        label = "Device Integrity",
                        detail = integrityStatus.advisoryMessage,
                        isWarning = !integrityStatus.deviceSecure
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
                            text = "Screen Privacy Shield",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumSilver
                        )
                        Text(
                            text = "Blocks screenshots, recording, and hides previews in Recent Apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrushedAluminum
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = securitySettings.screenPrivacyEnabled,
                        onCheckedChange = onToggleScreenPrivacy,
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedThumbColor = DarkInk,
                            checkedTrackColor = PlatinumSilver
                        ),
                        modifier = Modifier.testTag("screen_privacy_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "App Vault Passcode Lock",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumSilver
                        )
                        Text(
                            text = "Salted PBKDF2-SHA256 lock on launch/resume with brute-force cooldown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrushedAluminum
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = securitySettings.vaultLockEnabled,
                        onCheckedChange = { enable ->
                            if (enable) showPasscodeDialog = true else onDisableVaultPasscode()
                        },
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedThumbColor = DarkInk,
                            checkedTrackColor = PlatinumSilver
                        ),
                        modifier = Modifier.testTag("vault_lock_switch")
                    )
                }
            }

            // Google Account Card
            MetallicCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = PlatinumSilver,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = if (isLocalMode) {
                                    "On-Device Storage"
                                } else {
                                    userName?.takeIf { it.isNotBlank() } ?: "Google Account"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = PlatinumSilver
                            )
                            Text(
                                text = if (isLocalMode) {
                                    "Saved locally on tablet (add GOOGLE_SERVICES_JSON in GitHub Secrets for cloud sync)"
                                } else {
                                    userEmail.orEmpty().ifBlank { "Cloud backup active" }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BrushedAluminum,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isLocalMode) {
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = PlatinumSilver,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sign_out),
                                color = PlatinumSilver
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showPasscodeDialog) {
        VaultPasscodeSetupDialog(
            onDismiss = { showPasscodeDialog = false },
            onSavePasscode = { passcode, onError ->
                onEnableVaultPasscode(passcode) { error ->
                    if (error == null) {
                        showPasscodeDialog = false
                    } else {
                        onError(error)
                    }
                }
            }
        )
    }
}

@Composable
private fun SecurityLayerRow(
    label: String,
    detail: String,
    isWarning: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (isWarning) ErrorCoral else LiveSilverSage,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(15.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = PlatinumSilver
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (isWarning) ErrorCoral else BrushedAluminum
            )
        }
    }
}

@Composable
private fun VaultPasscodeSetupDialog(
    onDismiss: () -> Unit,
    onSavePasscode: (passcode: String, onError: (String) -> Unit) -> Unit
) {
    var passcode by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = PlatinumSilver,
        textContentColor = BrushedAluminum,
        title = { Text("Enable App Vault Passcode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set a 6+ digit or character passcode. It is hashed with salted PBKDF2-SHA256 (120,000 rounds) and never stored in plaintext.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedAluminum
                )
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text("Passcode (6+ chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = monochromeTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passcode_input")
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Passcode") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = monochromeTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_confirm_passcode_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCoral
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (passcode != confirm) {
                        errorMsg = "Passcodes do not match."
                    } else {
                        onSavePasscode(passcode) { err -> errorMsg = err }
                    }
                },
                modifier = Modifier.testTag("vault_save_passcode_button")
            ) {
                Text("Enable Lock", color = PlatinumSilver)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BrushedAluminum)
            }
        }
    )
}

@Composable
private fun GuideStep(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$number.",
            style = MaterialTheme.typography.labelMedium,
            color = PlatinumSilver
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = BrushedAluminum
        )
    }
}
