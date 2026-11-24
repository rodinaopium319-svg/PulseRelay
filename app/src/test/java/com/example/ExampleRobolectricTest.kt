package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AutomationRunStatus
import com.example.data.model.WhatsAppConnectionStatus
import com.example.ui.MainUiState
import com.example.ui.screens.AutomationDashboardScreen
import com.example.ui.screens.ConnectionScreen
import com.example.ui.theme.PulseRelayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `app name matches PulseRelay`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("PulseRelay", context.getString(R.string.app_name))
  }

  @Test
  fun `connection screen renders pairing code and status pill`() {
    composeTestRule.setContent {
      PulseRelayTheme {
        ConnectionScreen(
          uiState = MainUiState(
            authToken = "jwt-token",
            userEmail = "operator@pulserelay.io",
            serverUrl = "https://relay.example.com",
            waStatus = WhatsAppConnectionStatus.CONNECTING,
            pairingCode = "ABCD-EFGH",
          ),
          onServerUrlChange = {},
          onEmailChange = {},
          onPasswordChange = {},
          onSignIn = {},
          onSignOut = {},
          onCountryCodeChange = {},
          onPhoneNumberChange = {},
          onConnectClick = {},
          onGeneratePairingCodeClick = {},
          onDisconnectClick = {},
          onOpenAutomationClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("whatsapp_status_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pairing_code_value").assertTextContains("ABCD-EFGH")
  }

  @Test
  fun `automation dashboard displays queued sentence count, suffix preview, and telemetry`() {
    composeTestRule.setContent {
      PulseRelayTheme {
        AutomationDashboardScreen(
          uiState = MainUiState(
            authToken = "jwt-token",
            waStatus = WhatsAppConnectionStatus.CONNECTED,
            targetJid = "15551234567@s.whatsapp.net",
            scriptText = "Hello everyone.\nHow are you today?\nWelcome back.",
            suffix = "🔥",
            delayMsInput = "100",
            automationStatus = AutomationRunStatus.PAUSED,
            messagesSent = 1,
            currentIndex = 1,
            totalMessages = 3,
          ),
          onNavigateToConnection = {},
          onTargetJidChange = {},
          onLoadChats = {},
          onScriptTextChange = {},
          onSuffixChange = {},
          onSecretKeywordChange = {},
          onClearSecretKeyword = {},
          onCaseSensitiveChange = {},
          onAllowSelfTriggerChange = {},
          onAllowTargetChatTriggerChange = {},
          onDelayMsChange = {},
          onSaveConfigClick = {},
          onStartClick = {},
          onPauseClick = {},
          onStopClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("queued_count_badge").assertTextContains("3 queued")
    composeTestRule.onNodeWithTag("messages_sent_counter").assertTextContains("1")
    composeTestRule.onNodeWithTag("current_position_counter").assertTextContains("1 / 3")
    composeTestRule.onNodeWithTag("next_message_preview").assertTextContains("How are you today? 🔥")
    composeTestRule.onNodeWithTag("start_automation_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pause_automation_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stop_automation_button").assertIsDisplayed()
  }
}
