package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AutomationRunStatus
import com.example.data.model.WhatsAppConnectionStatus
import com.example.ui.theme.IosGreen
import com.example.ui.theme.IosOrange
import com.example.ui.theme.IosRed

@Composable
fun IosCard(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(18.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    tonalElevation = 0.dp,
  ) {
    Column(modifier = Modifier.padding(contentPadding), content = content)
  }
}

@Composable
fun IosSectionHeader(
  title: String,
  subtitle: String? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (trailing != null) {
      Spacer(modifier = Modifier.width(12.dp))
      trailing()
    }
  }
}

@Composable
fun IosTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  placeholder: String,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  singleLine: Boolean = true,
  minLines: Int = 1,
  maxLines: Int = if (singleLine) 1 else 8,
  textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  leadingIcon: (@Composable () -> Unit)? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      modifier = Modifier
        .fillMaxWidth()
        .let { if (testTag != null) it.testTag(testTag) else it },
      placeholder = {
        Text(
          text = placeholder,
          style = textStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        )
      },
      singleLine = singleLine,
      minLines = minLines,
      maxLines = maxLines,
      textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
      shape = RoundedCornerShape(14.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        cursorColor = MaterialTheme.colorScheme.primary,
      ),
      keyboardOptions = keyboardOptions,
      keyboardActions = keyboardActions,
      visualTransformation = visualTransformation,
      leadingIcon = leadingIcon,
      trailingIcon = trailingIcon,
    )
  }
}

@Composable
fun IosPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  enabled: Boolean = true,
  loading: Boolean = false,
  containerColor: Color = MaterialTheme.colorScheme.primary,
  contentColor: Color = MaterialTheme.colorScheme.onPrimary,
  icon: (@Composable () -> Unit)? = null,
) {
  Button(
    onClick = onClick,
    enabled = enabled && !loading,
    modifier = modifier
      .heightIn(min = 50.dp)
      .let { if (testTag != null) it.testTag(testTag) else it },
    shape = RoundedCornerShape(14.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = containerColor,
      contentColor = contentColor,
      disabledContainerColor = containerColor.copy(alpha = 0.35f),
      disabledContentColor = contentColor.copy(alpha = 0.7f),
    ),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
  ) {
    if (loading) {
      CircularProgressIndicator(
        modifier = Modifier.size(18.dp),
        color = contentColor,
        strokeWidth = 2.dp,
      )
      Spacer(modifier = Modifier.width(8.dp))
    } else if (icon != null) {
      icon()
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun IosSecondaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  enabled: Boolean = true,
  tint: Color = MaterialTheme.colorScheme.primary,
  icon: (@Composable () -> Unit)? = null,
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .heightIn(min = 48.dp)
      .let { if (testTag != null) it.testTag(testTag) else it },
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, tint.copy(alpha = if (enabled) 0.45f else 0.2f)),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = tint),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
  ) {
    if (icon != null) {
      icon()
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun WhatsAppStatusPill(
  status: WhatsAppConnectionStatus,
  modifier: Modifier = Modifier,
) {
  val label = when (status) {
    WhatsAppConnectionStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
    WhatsAppConnectionStatus.CONNECTING -> stringResource(R.string.status_connecting)
    WhatsAppConnectionStatus.CONNECTED -> stringResource(R.string.status_connected)
    WhatsAppConnectionStatus.CONNECTION_LOST -> stringResource(R.string.status_connection_lost)
  }

  val targetColor = when (status) {
    WhatsAppConnectionStatus.CONNECTED -> IosGreen
    WhatsAppConnectionStatus.CONNECTING -> IosOrange
    WhatsAppConnectionStatus.CONNECTION_LOST -> IosRed
    WhatsAppConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  val animatedColor by animateColorAsState(targetValue = targetColor, label = "waStatusColor")

  val infiniteTransition = rememberInfiniteTransition(label = "pulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = if (status == WhatsAppConnectionStatus.CONNECTING) 0.3f else 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(700),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulseAlpha",
  )

  Surface(
    modifier = modifier.testTag("whatsapp_status_pill"),
    shape = CircleShape,
    color = animatedColor.copy(alpha = 0.13f),
    border = BorderStroke(1.dp, animatedColor.copy(alpha = 0.3f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .alpha(pulseAlpha)
          .background(animatedColor, CircleShape),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = animatedColor,
      )
    }
  }
}

@Composable
fun AutomationStatusBadge(
  status: AutomationRunStatus,
  modifier: Modifier = Modifier,
) {
  val label = when (status) {
    AutomationRunStatus.IDLE -> stringResource(R.string.auto_status_idle)
    AutomationRunStatus.RUNNING -> stringResource(R.string.auto_status_running)
    AutomationRunStatus.PAUSED -> stringResource(R.string.auto_status_paused)
    AutomationRunStatus.STOPPED -> stringResource(R.string.auto_status_stopped)
    AutomationRunStatus.COMPLETED -> stringResource(R.string.auto_status_completed)
    AutomationRunStatus.INTERRUPTED -> stringResource(R.string.auto_status_interrupted)
  }

  val color = when (status) {
    AutomationRunStatus.RUNNING -> IosGreen
    AutomationRunStatus.PAUSED -> IosOrange
    AutomationRunStatus.INTERRUPTED -> IosRed
    AutomationRunStatus.COMPLETED -> MaterialTheme.colorScheme.primary
    AutomationRunStatus.IDLE, AutomationRunStatus.STOPPED -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Surface(
    modifier = modifier.testTag("automation_status_badge"),
    shape = CircleShape,
    color = color.copy(alpha = 0.14f),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      color = color,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}
