package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.model.InstagramSession
import com.example.model.ReelAutomation
import com.example.model.TriggerMode
import com.example.model.UiState
import com.example.security.SecuritySettings
import com.example.security.UnlockOutcome
import com.example.ui.auth.AppLockScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.ReelEditorScreen
import com.example.ui.screens.ReelsDashboardScreen
import com.example.ui.theme.ReelRelayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReelRelayRobolectricUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name resource is ReelRelay`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ReelRelay", context.getString(R.string.app_name))
    }

    @Test
    fun `dashboard renders reels and opens add reel link sheet`() {
        val sampleReel = ReelAutomation(
            id = "reel_1",
            title = "Daily Newspaper Breakdown",
            reelUrl = "https://www.instagram.com/reel/AbCdEf12345/",
            shortcode = "AbCdEf12345",
            automationEnabled = true,
            triggerMode = TriggerMode.SPECIFIC_WORDS.name,
            triggerKeywords = listOf("news"),
            dmMessage = "Here is the analysis link:",
            dmLink = "https://example.com/news",
            sentCount = 12L
        )
        var toggledState: Boolean? = null

        composeTestRule.setContent {
            ReelRelayTheme {
                ReelsDashboardScreen(
                    reelsState = UiState.Success(listOf(sampleReel)),
                    instagramSession = InstagramSession(),
                    isSyncing = false,
                    onSyncAndRun = {},
                    onToggleAutomation = { _, enabled -> toggledState = enabled },
                    onOpenReelEditor = {},
                    onOpenConnectTab = {},
                    onAddReelLink = { _, _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Daily Newspaper Breakdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_toggle_reel_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, toggledState)

        composeTestRule.onNodeWithTag("add_reel_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_reel_url_input").assertIsDisplayed()
    }

    @Test
    fun `reel editor supports customizing trigger words, any comment mode, DM link, past comments, and trigger test`() {
        val initialReel = ReelAutomation(
            id = "reel_news",
            title = "Newspaper Analysis Reel",
            reelUrl = "https://www.instagram.com/reel/News12345/",
            shortcode = "News12345",
            automationEnabled = true,
            triggerMode = TriggerMode.SPECIFIC_WORDS.name,
            triggerKeywords = listOf("news"),
            dmMessage = "Initial DM",
            dmLink = "",
            includePastComments = true
        )
        var savedReel: ReelAutomation? = null

        composeTestRule.setContent {
            ReelRelayTheme {
                ReelEditorScreen(
                    reel = initialReel,
                    isSaving = false,
                    onBack = {},
                    onSave = { savedReel = it },
                    onDelete = {},
                    onLogTestTrigger = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify Include Past Comments switch defaults ON
        composeTestRule.onNodeWithTag("include_past_comments_switch")
            .performScrollTo()
            .assertIsOn()

        // Customize DM message and destination link
        composeTestRule.onNodeWithTag("dm_message_input")
            .performScrollTo()
            .performTextClearance()
        composeTestRule.onNodeWithTag("dm_message_input")
            .performTextInput("Here is today's newspaper analysis:")

        composeTestRule.onNodeWithTag("dm_link_input")
            .performScrollTo()
            .performTextInput("https://example.com/newspaper-analysis")

        // Customize Comment Reply toggle + text per Reel
        composeTestRule.onNodeWithTag("public_reply_switch")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("public_reply_input")
            .performScrollTo()
            .performTextClearance()
        composeTestRule.onNodeWithTag("public_reply_input")
            .performTextInput("Check DMs @{username}!")

        // Run inline Trigger Tester with matching comment "news please"
        composeTestRule.onNodeWithTag("sample_comment_input")
            .performScrollTo()
            .performTextInput("news please")
        composeTestRule.onNodeWithTag("run_trigger_test_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("test_result_matched")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_result_comment_reply")
            .performScrollTo()
            .assertIsDisplayed()

        // Switch to Any Comment mode and save
        composeTestRule.onNodeWithTag("mode_any_comment")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("save_automation_button").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(savedReel)
        assertEquals(TriggerMode.ANY_COMMENT.name, savedReel?.triggerMode)
        assertEquals("Here is today's newspaper analysis:", savedReel?.dmMessage)
        assertEquals("https://example.com/newspaper-analysis", savedReel?.dmLink)
        assertTrue(savedReel?.includePastComments == true)
        assertTrue(savedReel?.publicReplyEnabled == true)
        assertEquals("Check DMs @{username}!", savedReel?.publicReplyText)
    }

    @Test
    fun `app lock screen rejects invalid passcode and unlocks on valid passcode`() {
        var unlocked = false

        composeTestRule.setContent {
            ReelRelayTheme {
                AppLockScreen(
                    settings = SecuritySettings(vaultLockEnabled = true),
                    onVerifyPasscode = { candidate ->
                        if (candidate == "948271") {
                            UnlockOutcome.Unlocked
                        } else {
                            UnlockOutcome.InvalidPasscode(failedAttempts = 1, lockoutSeconds = 0)
                        }
                    },
                    onUnlocked = { unlocked = true },
                    onForgotSignOutAndWipe = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Invalid passcode shows error and does not unlock
        composeTestRule.onNodeWithTag("vault_unlock_input").performTextInput("000000")
        composeTestRule.onNodeWithTag("vault_unlock_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vault_lock_error").assertIsDisplayed()
        assertEquals(false, unlocked)

        // Valid passcode unlocks the vault
        composeTestRule.onNodeWithTag("vault_unlock_input").performTextInput("948271")
        composeTestRule.onNodeWithTag("vault_unlock_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(unlocked)
    }

    @Test
    fun `connect screen displays security shield card and opens passcode setup`() {
        var privacyToggledTo: Boolean? = null

        composeTestRule.setContent {
            ReelRelayTheme {
                ConnectScreen(
                    instagramSession = InstagramSession(),
                    securitySettings = SecuritySettings(
                        screenPrivacyEnabled = true,
                        vaultLockEnabled = false
                    ),
                    userEmail = "creator@example.com",
                    userName = "Creator",
                    isConnecting = false,
                    isSyncing = false,
                    onConnectInstagram = {},
                    onDisconnectInstagram = {},
                    onSyncAndRun = {},
                    onToggleScreenPrivacy = { privacyToggledTo = it },
                    onEnableVaultPasscode = { _, done -> done(null) },
                    onDisableVaultPasscode = {},
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("security_shield_card")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("screen_privacy_switch")
            .performScrollTo()
            .assertIsOn()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, privacyToggledTo)

        composeTestRule.onNodeWithTag("vault_lock_switch")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vault_passcode_input").assertIsDisplayed()
    }
}
