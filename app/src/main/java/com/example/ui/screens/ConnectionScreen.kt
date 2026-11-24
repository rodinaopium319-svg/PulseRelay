package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CountryCodeOption
import com.example.data.model.CountryCodes
import com.example.data.model.WhatsAppConnectionStatus
import com.example.ui.MainUiState
import com.example.ui.components.IosCard
import com.example.ui.components.IosPrimaryButton
import com.example.ui.components.IosSecondaryButton
import com.example.ui.components.IosSectionHeader
import com.example.ui.components.IosTextField
import com.example.ui.components.WhatsAppStatusPill
import com.example.ui.theme.IosGreen
import com.example.ui.theme.IosRed
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionScreen(
  uiState: MainUiState,
  onServerUrlChange: (String) -> Unit,
  onEmailChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onSignIn: (Boolean) -> Unit,
  onSignOut: () -> Unit,
  onCountryCodeChange: (String) -> Unit,
  onPhoneNumberChange: (String) -> Unit,
  onConnectClick: () -> Unit,
  onGeneratePairingCodeClick: () -> Unit,
  onDisconnectClick: () -> Unit,
  onOpenAutomationClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCountryPicker by rememberSaveable { mutableStateOf(false) }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  var isRegisterMode by rememberSaveable { mutableStateOf(false) }
  var codeCopied by remember { mutableStateOf(false) }
  val clipboardManager = LocalClipboardManager.current

  val selectedCountry = remember(uiState.countryCode) {
    CountryCodes.list.firstOrNull { it.dialCode == uiState.countryCode }
      ?: CountryCodeOption("Custom", uiState.countryCode, "🌐")
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 620.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Section 1: Remote Backend & Account Authentication
      IosCard {
        if (uiState.isAuthenticated) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = IosGreen.copy(alpha = 0.14f),
                modifier = Modifier.size(42.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CloudDone,
                  contentDescription = stringResource(R.string.server_setup_title),
                  tint = IosGreen,
                  modifier = Modifier.padding(9.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = uiState.userEmail,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = uiState.serverUrl,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            IconButton(
              onClick = onSignOut,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("sign_out_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = stringResource(R.string.btn_sign_out),
                tint = IosRed,
              )
            }
          }
        } else {
          IosSectionHeader(
            title = stringResource(R.string.server_setup_title),
            subtitle = "Connect securely to your remote automation server",
          )
          Spacer(modifier = Modifier.height(14.dp))
          IosTextField(
            value = uiState.serverUrl,
            onValueChange = onServerUrlChange,
            label = stringResource(R.string.server_url_label),
            placeholder = stringResource(R.string.server_url_hint),
            testTag = "server_url_input",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          )
          Spacer(modifier = Modifier.height(12.dp))
          IosTextField(
            value = uiState.emailInput,
            onValueChange = onEmailChange,
            label = stringResource(R.string.account_email_label),
            placeholder = "you@domain.com",
            testTag = "auth_email_input",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          )
          Spacer(modifier = Modifier.height(12.dp))
          IosTextField(
            value = uiState.passwordInput,
            onValueChange = onPasswordChange,
            label = stringResource(R.string.account_password_label),
            placeholder = "Minimum 8 characters",
            testTag = "auth_password_input",
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
              IconButton(
                onClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = "Toggle password visibility",
                )
              }
            },
          )
          Spacer(modifier = Modifier.height(16.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            IosPrimaryButton(
              text = if (isRegisterMode) stringResource(R.string.btn_register) else stringResource(R.string.btn_sign_in),
              onClick = { onSignIn(isRegisterMode) },
              loading = uiState.isAuthLoading,
              testTag = "auth_submit_button",
              modifier = Modifier.weight(1f),
            )
            IosSecondaryButton(
              text = if (isRegisterMode) "Have Account?" else "New User?",
              onClick = { isRegisterMode = !isRegisterMode },
              testTag = "auth_mode_toggle_button",
            )
          }
        }
      }

      // Section 2: WhatsApp Account Connection
      IosCard {
        IosSectionHeader(
          title = stringResource(R.string.wa_linking_title),
          subtitle = if (uiState.hasSavedSession) "Encrypted session saved on server" else "Link via official 8-digit pairing code",
          trailing = {
            WhatsAppStatusPill(status = uiState.waStatus)
          },
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Country Code + Phone Number Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          Column(modifier = Modifier.width(120.dp)) {
            Text(
              text = stringResource(R.string.country_code_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag("country_code_selector")
                .clickable { showCountryPicker = true },
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${selectedCountry.flag} ${selectedCountry.dialCode}",
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                  imageVector = Icons.Filled.KeyboardArrowDown,
                  contentDescription = "Select country code",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          IosTextField(
            value = uiState.phoneNumber,
            onValueChange = onPhoneNumberChange,
            label = stringResource(R.string.phone_number_label),
            placeholder = "555 123 4567",
            testTag = "phone_number_input",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Phone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            },
            modifier = Modifier.weight(1f),
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Connect & Generate Pairing Code Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IosPrimaryButton(
            text = stringResource(R.string.btn_connect),
            onClick = onConnectClick,
            enabled = uiState.isAuthenticated,
            loading = uiState.isWaActionLoading,
            testTag = "connect_whatsapp_button",
            modifier = Modifier.weight(1f),
            icon = {
              Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
          )
          if (uiState.waStatus == WhatsAppConnectionStatus.CONNECTED) {
            IosSecondaryButton(
              text = stringResource(R.string.btn_disconnect),
              onClick = onDisconnectClick,
              tint = IosRed,
              testTag = "disconnect_whatsapp_button",
              icon = {
                Icon(
                  imageVector = Icons.Filled.LinkOff,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        IosSecondaryButton(
          text = stringResource(R.string.btn_generate_pairing_code),
          onClick = onGeneratePairingCodeClick,
          enabled = uiState.isAuthenticated && uiState.waStatus != WhatsAppConnectionStatus.CONNECTED,
          testTag = "generate_pairing_code_button",
          modifier = Modifier.fillMaxWidth(),
          icon = {
            Icon(
              imageVector = Icons.Filled.Key,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
        )

        // Pairing Code Display Card
        AnimatedVisibility(visible = uiState.pairingCode.isNotBlank()) {
          Column(modifier = Modifier.padding(top = 16.dp)) {
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("pairing_code_card"),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(
                  text = stringResource(R.string.pairing_code_title),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = uiState.pairingCode,
                  style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 32.sp,
                    letterSpacing = 3.sp,
                  ),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.testTag("pairing_code_value"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = stringResource(R.string.pairing_code_instructions),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
                IosSecondaryButton(
                  text = if (codeCopied) "Copied!" else stringResource(R.string.btn_copy_code),
                  onClick = {
                    clipboardManager.setText(AnnotatedString(uiState.pairingCode.replace("-", "")))
                    codeCopied = true
                  },
                  testTag = "copy_pairing_code_button",
                  icon = {
                    Icon(
                      imageVector = Icons.Filled.ContentCopy,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                )
              }
            }
          }
        }

        // Optional QR Fallback Info
        AnimatedVisibility(visible = uiState.qrCode.isNotBlank() && uiState.pairingCode.isBlank()) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 14.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.QrCode2,
                contentDescription = "QR session handshake ready",
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Socket handshake active — tap \"Generate WhatsApp Pairing Code\" above to link with your phone number.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Quick CTA to Automation Dashboard once connected
        AnimatedVisibility(visible = uiState.waStatus == WhatsAppConnectionStatus.CONNECTED) {
          Column(modifier = Modifier.padding(top = 16.dp)) {
            IosPrimaryButton(
              text = "Open Automation Control Panel",
              onClick = onOpenAutomationClick,
              containerColor = IosGreen,
              testTag = "open_automation_button",
              modifier = Modifier.fillMaxWidth(),
              icon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }

  if (showCountryPicker) {
    ModalBottomSheet(
      onDismissRequest = { showCountryPicker = false },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      var customDial by rememberSaveable { mutableStateOf("") }
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
          text = "Select Country Code",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IosTextField(
            value = customDial,
            onValueChange = { customDial = it.filter { ch -> ch.isDigit() || ch == '+' }.take(6) },
            label = "Custom Code",
            placeholder = "+213",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f),
          )
          IosPrimaryButton(
            text = "Use",
            enabled = customDial.isNotBlank(),
            onClick = {
              val formatted = if (customDial.startsWith("+")) customDial else "+$customDial"
              onCountryCodeChange(formatted)
              showCountryPicker = false
            },
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
        ) {
          items(CountryCodes.list) { item ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onCountryCodeChange(item.dialCode)
                  showCountryPicker = false
                }
                .padding(horizontal = 8.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "${item.flag}  ${item.name}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = item.dialCode,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}
