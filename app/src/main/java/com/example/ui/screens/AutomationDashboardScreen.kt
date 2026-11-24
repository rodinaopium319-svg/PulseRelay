package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AutomationRunStatus
import com.example.data.model.WhatsAppConnectionStatus
import com.example.ui.MainUiState
import com.example.ui.components.AutomationStatusBadge
import com.example.ui.components.IosCard
import com.example.ui.components.IosPrimaryButton
import com.example.ui.components.IosSecondaryButton
import com.example.ui.components.IosSectionHeader
import com.example.ui.components.IosTextField
import com.example.ui.components.WhatsAppStatusPill
import com.example.ui.theme.IosGreen
import com.example.ui.theme.IosOrange
import com.example.ui.theme.IosRed
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationDashboardScreen(
  uiState: MainUiState,
  onNavigateToConnection: () -> Unit,
  onTargetJidChange: (String) -> Unit,
  onLoadChats: () -> Unit,
  onScriptTextChange: (String) -> Unit,
  onSuffixChange: (String) -> Unit,
  onSecretKeywordChange: (String) -> Unit,
  onClearSecretKeyword: () -> Unit,
  onCaseSensitiveChange: (Boolean) -> Unit,
  onAllowSelfTriggerChange: (Boolean) -> Unit,
  onAllowTargetChatTriggerChange: (Boolean) -> Unit,
  onDelayMsChange: (String) -> Unit,
  onSaveConfigClick: () -> Unit,
  onStartClick: () -> Unit,
  onPauseClick: () -> Unit,
  onStopClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showChatPicker by rememberSaveable { mutableStateOf(false) }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    val isWideLayout = maxWidth >= 840.dp

    if (isWideLayout) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier.weight(1.15f),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          ConnectionAndTelemetrySection(
            uiState = uiState,
            onNavigateToConnection = onNavigateToConnection,
          )
          TargetAndScriptSection(
            uiState = uiState,
            onTargetJidChange = onTargetJidChange,
            onOpenChatPicker = {
              onLoadChats()
              showChatPicker = true
            },
            onScriptTextChange = onScriptTextChange,
          )
        }
        Column(
          modifier = Modifier.weight(0.85f),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          SuffixAndKeywordSection(
            uiState = uiState,
            onSuffixChange = onSuffixChange,
            onSecretKeywordChange = onSecretKeywordChange,
            onClearSecretKeyword = onClearSecretKeyword,
            onCaseSensitiveChange = onCaseSensitiveChange,
            onAllowSelfTriggerChange = onAllowSelfTriggerChange,
            onAllowTargetChatTriggerChange = onAllowTargetChatTriggerChange,
          )
          SpeedAndControlsSection(
            uiState = uiState,
            onDelayMsChange = onDelayMsChange,
            onSaveConfigClick = onSaveConfigClick,
            onStartClick = onStartClick,
            onPauseClick = onPauseClick,
            onStopClick = onStopClick,
          )
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .align(Alignment.TopCenter),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        ConnectionAndTelemetrySection(
          uiState = uiState,
          onNavigateToConnection = onNavigateToConnection,
        )
        TargetAndScriptSection(
          uiState = uiState,
          onTargetJidChange = onTargetJidChange,
          onOpenChatPicker = {
            onLoadChats()
            showChatPicker = true
          },
          onScriptTextChange = onScriptTextChange,
        )
        SuffixAndKeywordSection(
          uiState = uiState,
          onSuffixChange = onSuffixChange,
          onSecretKeywordChange = onSecretKeywordChange,
          onClearSecretKeyword = onClearSecretKeyword,
          onCaseSensitiveChange = onCaseSensitiveChange,
          onAllowSelfTriggerChange = onAllowSelfTriggerChange,
          onAllowTargetChatTriggerChange = onAllowTargetChatTriggerChange,
        )
        SpeedAndControlsSection(
          uiState = uiState,
          onDelayMsChange = onDelayMsChange,
          onSaveConfigClick = onSaveConfigClick,
          onStartClick = onStartClick,
          onPauseClick = onPauseClick,
          onStopClick = onStopClick,
        )
        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }

  if (showChatPicker) {
    ModalBottomSheet(
      onDismissRequest = { showChatPicker = false },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        IosSectionHeader(
          title = "Select Target Chat or Group",
          subtitle = "Recent chats from your linked WhatsApp session",
          trailing = {
            if (uiState.isChatsLoading) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
          },
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (uiState.chats.isEmpty() && !uiState.isChatsLoading) {
          Text(
            text = "No recent chats cached yet. Enter a phone number with country code directly in the Target field, or open a chat on WhatsApp.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 20.dp),
          )
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 360.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
          ) {
            items(uiState.chats) { chat ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    onTargetJidChange(chat.jid)
                    showChatPicker = false
                  }
                  .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                  modifier = Modifier.size(40.dp),
                ) {
                  Icon(
                    imageVector = if (chat.isGroup) Icons.Filled.Group else Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(9.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = chat.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = chat.jid,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConnectionAndTelemetrySection(
  uiState: MainUiState,
  onNavigateToConnection: () -> Unit,
) {
  val total = uiState.totalMessages.coerceAtLeast(uiState.parsedSentences.size)
  val rawProgress = if (total > 0) uiState.currentIndex.toFloat() / total.toFloat() else 0f
  val animatedProgress by animateFloatAsState(
    targetValue = rawProgress.coerceIn(0f, 1f),
    label = "automationProgress",
  )

  IosCard {
    // 1. WhatsApp Connection Status Banner
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable { onNavigateToConnection() }
        .padding(vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "WhatsApp Session",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (uiState.waStatus == WhatsAppConnectionStatus.CONNECTED) {
            "Ready to dispatch & monitor silently"
          } else {
            "Tap to link or reconnect WhatsApp"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      WhatsAppStatusPill(status = uiState.waStatus)
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 7, 8, 9. Automation Status + Messages Sent Counter + Current Message Position
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TelemetryTile(
        label = stringResource(R.string.metric_status),
        modifier = Modifier.weight(1.1f),
      ) {
        AutomationStatusBadge(status = uiState.automationStatus)
      }
      TelemetryTile(
        label = stringResource(R.string.metric_sent),
        modifier = Modifier.weight(0.95f),
      ) {
        Text(
          text = uiState.messagesSent.toString(),
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("messages_sent_counter"),
        )
      }
      TelemetryTile(
        label = stringResource(R.string.metric_position),
        modifier = Modifier.weight(0.95f),
      ) {
        Text(
          text = "${uiState.currentIndex} / $total",
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("current_position_counter"),
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))
    LinearProgressIndicator(
      progress = { animatedProgress },
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
        .clip(CircleShape),
      color = when (uiState.automationStatus) {
        AutomationRunStatus.RUNNING -> IosGreen
        AutomationRunStatus.PAUSED -> IosOrange
        AutomationRunStatus.INTERRUPTED -> IosRed
        else -> MaterialTheme.colorScheme.primary
      },
      trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )

    AnimatedVisibility(visible = uiState.lastError.isNotBlank()) {
      Text(
        text = uiState.lastError,
        style = MaterialTheme.typography.bodyMedium,
        color = IosRed,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}

@Composable
private fun TelemetryTile(
  label: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      content()
    }
  }
}

@Composable
private fun TargetAndScriptSection(
  uiState: MainUiState,
  onTargetJidChange: (String) -> Unit,
  onOpenChatPicker: () -> Unit,
  onScriptTextChange: (String) -> Unit,
) {
  val sentenceCount = uiState.parsedSentences.size

  IosCard {
    IosSectionHeader(
      title = "Message Script & Target",
      subtitle = "Each line or sentence is queued individually in order",
      trailing = {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        ) {
          Text(
            text = "$sentenceCount queued",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("queued_count_badge"),
          )
        }
      },
    )

    Spacer(modifier = Modifier.height(14.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      IosTextField(
        value = uiState.targetJid,
        onValueChange = onTargetJidChange,
        label = stringResource(R.string.target_chat_label),
        placeholder = stringResource(R.string.target_chat_hint),
        testTag = "target_chat_input",
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Forum,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        },
        modifier = Modifier.weight(1f),
      )
      IosSecondaryButton(
        text = stringResource(R.string.btn_pick_chat),
        onClick = onOpenChatPicker,
        enabled = uiState.waStatus == WhatsAppConnectionStatus.CONNECTED,
        testTag = "pick_chat_button",
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 2. Large Multiline Message / Script Editor
    IosTextField(
      value = uiState.scriptText,
      onValueChange = onScriptTextChange,
      label = stringResource(R.string.script_editor_label),
      placeholder = stringResource(R.string.script_editor_hint),
      testTag = "script_editor_input",
      singleLine = false,
      minLines = 6,
      maxLines = 12,
    )

    AnimatedVisibility(visible = uiState.nextMessagePreview != null) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = "Next outgoing preview",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = uiState.nextMessagePreview.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("next_message_preview"),
          )
        }
      }
    }
  }
}

@Composable
private fun SuffixAndKeywordSection(
  uiState: MainUiState,
  onSuffixChange: (String) -> Unit,
  onSecretKeywordChange: (String) -> Unit,
  onClearSecretKeyword: () -> Unit,
  onCaseSensitiveChange: (Boolean) -> Unit,
  onAllowSelfTriggerChange: (Boolean) -> Unit,
  onAllowTargetChatTriggerChange: (Boolean) -> Unit,
) {
  var keywordVisible by rememberSaveable { mutableStateOf(false) }
  val suffixPresets = listOf("@everyone", "🔥", "❤️", "Abdo Police")

  IosCard {
    // 3. Automatic Suffix
    IosTextField(
      value = uiState.suffix,
      onValueChange = onSuffixChange,
      label = stringResource(R.string.automatic_suffix_label),
      placeholder = stringResource(R.string.automatic_suffix_hint),
      testTag = "automatic_suffix_input",
      leadingIcon = {
        Icon(
          imageVector = Icons.Filled.AlternateEmail,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon = if (uiState.suffix.isNotEmpty()) {
        {
          TextButton(onClick = { onSuffixChange("") }) {
            Text("Clear", style = MaterialTheme.typography.labelMedium)
          }
        }
      } else null,
    )

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      suffixPresets.forEach { preset ->
        FilterChip(
          selected = uiState.suffix == preset,
          onClick = { onSuffixChange(if (uiState.suffix == preset) "" else preset) },
          label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            selectedLabelColor = MaterialTheme.colorScheme.primary,
          ),
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 4. Secret Control Keyword
    IosSectionHeader(
      title = stringResource(R.string.secret_keyword_label),
      subtitle = "Silently toggles START / PAUSE with zero bot replies",
      trailing = if (uiState.hasSecretKeywordSaved) {
        {
          Surface(
            shape = CircleShape,
            color = IosGreen.copy(alpha = 0.14f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = IosGreen,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Armed",
                style = MaterialTheme.typography.labelSmall,
                color = IosGreen,
              )
            }
          }
        }
      } else null,
    )
    Spacer(modifier = Modifier.height(10.dp))

    IosTextField(
      value = uiState.secretKeywordInput,
      onValueChange = onSecretKeywordChange,
      label = if (uiState.hasSecretKeywordSaved) "Update Secret Control Keyword" else stringResource(R.string.secret_keyword_label),
      placeholder = if (uiState.hasSecretKeywordSaved) "Saved securely (enter new to replace)" else stringResource(R.string.secret_keyword_hint),
      testTag = "secret_keyword_input",
      visualTransformation = if (keywordVisible) VisualTransformation.None else PasswordVisualTransformation(),
      leadingIcon = {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { keywordVisible = !keywordVisible },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = if (keywordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = "Toggle keyword visibility",
            )
          }
          if (uiState.hasSecretKeywordSaved) {
            TextButton(onClick = onClearSecretKeyword) {
              Text("Reset", color = IosRed, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      },
    )

    Spacer(modifier = Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.case_sensitive_label),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Switch(
        checked = uiState.caseSensitive,
        onCheckedChange = onCaseSensitiveChange,
        modifier = Modifier.testTag("case_sensitive_switch"),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Allow self messages (Your Account)",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Switch(
        checked = uiState.allowSelfTrigger,
        onCheckedChange = onAllowSelfTriggerChange,
        modifier = Modifier.testTag("allow_self_trigger_switch"),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Allow target chat messages",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Switch(
        checked = uiState.allowTargetChatTrigger,
        onCheckedChange = onAllowTargetChatTriggerChange,
        modifier = Modifier.testTag("allow_target_chat_switch"),
      )
    }
  }
}

@Composable
private fun SpeedAndControlsSection(
  uiState: MainUiState,
  onDelayMsChange: (String) -> Unit,
  onSaveConfigClick: () -> Unit,
  onStartClick: () -> Unit,
  onPauseClick: () -> Unit,
  onStopClick: () -> Unit,
) {
  val delayPresets = listOf("0", "20", "100", "500", "1000")
  val isRunning = uiState.automationStatus == AutomationRunStatus.RUNNING
  val isPaused = uiState.automationStatus == AutomationRunStatus.PAUSED ||
    uiState.automationStatus == AutomationRunStatus.INTERRUPTED

  IosCard {
    // 5. Sending Delay (Milliseconds)
    IosSectionHeader(
      title = stringResource(R.string.sending_delay_label),
      subtitle = "Changes apply live while running — no restart needed",
    )
    Spacer(modifier = Modifier.height(10.dp))

    IosTextField(
      value = uiState.delayMsInput,
      onValueChange = onDelayMsChange,
      label = "Delay (ms)",
      placeholder = stringResource(R.string.sending_delay_hint),
      testTag = "sending_delay_input",
      textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      leadingIcon = {
        Icon(
          imageVector = Icons.Filled.Speed,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon = {
        Text(
          text = "ms",
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(end = 12.dp),
        )
      },
    )

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      delayPresets.forEach { ms ->
        FilterChip(
          selected = uiState.delayMsInput == ms,
          onClick = { onDelayMsChange(ms) },
          label = {
            Text(
              text = "${ms}ms",
              style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            selectedLabelColor = MaterialTheme.colorScheme.primary,
          ),
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    IosSecondaryButton(
      text = if (uiState.isConfigSaving) "Saving..." else "Save Script & Rules",
      onClick = onSaveConfigClick,
      enabled = uiState.isAuthenticated && !uiState.isConfigSaving,
      testTag = "save_config_button",
      modifier = Modifier.fillMaxWidth(),
      icon = {
        Icon(
          imageVector = Icons.Filled.Save,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      },
    )

    Spacer(modifier = Modifier.height(16.dp))

    // 6. START / PAUSE / STOP Controls
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      IosPrimaryButton(
        text = if (isPaused) stringResource(R.string.btn_resume) else stringResource(R.string.btn_start),
        onClick = onStartClick,
        enabled = uiState.isAuthenticated && !isRunning && !uiState.isAutomationActionLoading,
        loading = uiState.isAutomationActionLoading && !isRunning,
        testTag = "start_automation_button",
        modifier = Modifier.weight(1f),
        icon = {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
      )

      IosPrimaryButton(
        text = stringResource(R.string.btn_pause),
        onClick = onPauseClick,
        enabled = uiState.isAuthenticated && isRunning && !uiState.isAutomationActionLoading,
        containerColor = IosOrange,
        testTag = "pause_automation_button",
        modifier = Modifier.weight(1f),
        icon = {
          Icon(
            imageVector = Icons.Filled.Pause,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
      )

      IosPrimaryButton(
        text = stringResource(R.string.btn_stop),
        onClick = onStopClick,
        enabled = uiState.isAuthenticated && (isRunning || isPaused) && !uiState.isAutomationActionLoading,
        containerColor = IosRed,
        testTag = "stop_automation_button",
        modifier = Modifier.weight(1f),
        icon = {
          Icon(
            imageVector = Icons.Filled.Stop,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
      )
    }
  }
}
