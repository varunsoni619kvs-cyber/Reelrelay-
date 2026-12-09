package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.security.SecuritySettings
import com.example.security.UnlockOutcome
import com.example.ui.components.MetallicCard
import com.example.ui.components.SilverPrimaryCta
import com.example.ui.screens.monochromeTextFieldColors
import com.example.ui.theme.BrushedAluminum
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralContainer
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.ReelRelayGradients
import com.example.ui.theme.SteelMuted
import kotlinx.coroutines.delay

@Composable
fun AppLockScreen(
    settings: SecuritySettings,
    onVerifyPasscode: suspend (String) -> UnlockOutcome,
    onUnlocked: () -> Unit,
    onForgotSignOutAndWipe: () -> Unit,
    modifier: Modifier = Modifier
) {
    var passcodeInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    var remainingLockoutSeconds by remember(settings.lockoutUntilEpochMs) {
        mutableLongStateOf(settings.remainingLockoutSeconds())
    }
    var pendingVerify by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(remainingLockoutSeconds) {
        if (remainingLockoutSeconds > 0L) {
            delay(1000L)
            remainingLockoutSeconds = settings.remainingLockoutSeconds()
        }
    }

    LaunchedEffect(pendingVerify) {
        val candidate = pendingVerify ?: return@LaunchedEffect
        verifying = true
        when (val outcome = onVerifyPasscode(candidate)) {
            UnlockOutcome.Unlocked -> {
                passcodeInput = ""
                errorMessage = null
                verifying = false
                pendingVerify = null
                onUnlocked()
            }

            is UnlockOutcome.LockedOut -> {
                remainingLockoutSeconds = outcome.remainingSeconds
                errorMessage = "Too many attempts. Try again in ${outcome.remainingSeconds}s."
                passcodeInput = ""
                verifying = false
                pendingVerify = null
            }

            is UnlockOutcome.InvalidPasscode -> {
                if (outcome.lockoutSeconds > 0) {
                    remainingLockoutSeconds = outcome.lockoutSeconds
                    errorMessage = "Incorrect passcode. Vault locked for ${outcome.lockoutSeconds}s."
                } else {
                    errorMessage = "Incorrect passcode (${outcome.failedAttempts}/5 attempts before cooldown)."
                }
                passcodeInput = ""
                verifying = false
                pendingVerify = null
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReelRelayGradients.ScreenBackground)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        MetallicCard(
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, ReelRelayGradients.MetallicBorderBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "App Vault Locked",
                        tint = PlatinumSilver,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Text(
                    text = "ReelRelay Vault Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PlatinumSilver
                )

                Text(
                    text = "Enter your salted PBKDF2 Vault Passcode to access your Instagram automations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedAluminum
                )

                OutlinedTextField(
                    value = passcodeInput,
                    onValueChange = { passcodeInput = it },
                    label = { Text("Vault Passcode") },
                    singleLine = true,
                    enabled = !verifying && remainingLockoutSeconds == 0L,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = monochromeTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_unlock_input")
                )

                if (errorMessage != null || remainingLockoutSeconds > 0L) {
                    Surface(
                        color = ErrorCoralContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_lock_error")
                    ) {
                        Text(
                            text = if (remainingLockoutSeconds > 0L) {
                                "Cooldown active: try again in ${remainingLockoutSeconds}s."
                            } else {
                                errorMessage.orEmpty()
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCoral,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                SilverPrimaryCta(
                    text = if (verifying) "Verifying..." else "Unlock Vault",
                    enabled = !verifying && remainingLockoutSeconds == 0L && passcodeInput.isNotBlank(),
                    onClick = { pendingVerify = passcodeInput },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_unlock_button")
                )

                Spacer(modifier = Modifier.height(4.dp))

                TextButton(
                    onClick = onForgotSignOutAndWipe,
                    modifier = Modifier.testTag("vault_reset_sign_out_button")
                ) {
                    Text(
                        text = "Forgot passcode? Sign out & clear local token",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelMuted
                    )
                }
            }
        }
    }
}
