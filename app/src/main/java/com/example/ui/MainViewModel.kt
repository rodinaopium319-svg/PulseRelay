package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AuthRequest
import com.example.data.model.AutomationRunStatus
import com.example.data.model.AutomationStateResponse
import com.example.data.model.ConfigUpdateRequest
import com.example.data.model.PairingCodeRequest
import com.example.data.model.ScriptParser
import com.example.data.model.WhatsAppChatDto
import com.example.data.model.WhatsAppConnectionStatus
import com.example.data.model.WhatsAppStatusDto
import com.example.data.network.BackendClient
import com.example.data.network.RealtimeEvent
import com.example.data.prefs.PreferencesStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
  // Backend & Account
  val serverUrl: String = "http://10.0.2.2:8080",
  val emailInput: String = "",
  val passwordInput: String = "",
  val authToken: String = "",
  val userEmail: String = "",
  val isAuthLoading: Boolean = false,
  val wsConnected: Boolean = false,
  val darkMode: Boolean = false,

  // WhatsApp Connection
  val waStatus: WhatsAppConnectionStatus = WhatsAppConnectionStatus.DISCONNECTED,
  val countryCode: String = "+1",
  val phoneNumber: String = "",
  val pairingCode: String = "",
  val qrCode: String = "",
  val hasSavedSession: Boolean = false,
  val isWaActionLoading: Boolean = false,
  val chats: List<WhatsAppChatDto> = emptyList(),
  val isChatsLoading: Boolean = false,

  // Automation Config & Telemetry
  val targetJid: String = "",
  val scriptText: String = "",
  val suffix: String = "",
  val secretKeywordInput: String = "",
  val hasSecretKeywordSaved: Boolean = false,
  val caseSensitive: Boolean = true,
  val allowSelfTrigger: Boolean = true,
  val allowTargetChatTrigger: Boolean = false,
  val delayMsInput: String = "500",
  val automationStatus: AutomationRunStatus = AutomationRunStatus.IDLE,
  val messagesSent: Int = 0,
  val currentIndex: Int = 0,
  val totalMessages: Int = 0,
  val lastError: String = "",
  val isAutomationActionLoading: Boolean = false,
  val isConfigSaving: Boolean = false,

  // UI feedback
  val bannerMessage: String? = null,
  val bannerIsError: Boolean = false,
) {
  val isAuthenticated: Boolean
    get() = authToken.isNotBlank()

  val parsedSentences: List<String>
    get() = ScriptParser.parseSentences(scriptText)

  val nextMessagePreview: String?
    get() {
      val list = parsedSentences
      if (list.isEmpty()) return null
      val idx = currentIndex.coerceIn(0, list.lastIndex)
      return ScriptParser.applySuffix(list[idx], suffix)
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = PreferencesStore(application.applicationContext)
  private val client = BackendClient()

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private var delaySyncJob: Job? = null
  private var bannerClearJob: Job? = null

  init {
    observePreferences()
    observeWebSocketStatus()
    observeRealtimeEvents()
  }

  private fun observePreferences() {
    viewModelScope.launch {
      prefs.sessionFlow.collect { stored ->
        val wasAuthenticated = _uiState.value.authToken.isNotBlank()
        _uiState.update { state ->
          state.copy(
            serverUrl = if (state.serverUrl == "http://10.0.2.2:8080" || state.authToken != stored.authToken) {
              stored.serverUrl
            } else {
              state.serverUrl
            },
            authToken = stored.authToken,
            userEmail = stored.userEmail,
            emailInput = state.emailInput.ifBlank { stored.userEmail },
            countryCode = stored.countryCode,
            phoneNumber = state.phoneNumber.ifBlank { stored.phoneNumber },
            darkMode = stored.darkMode,
          )
        }
        client.configure(stored.serverUrl, stored.authToken)
        if (!wasAuthenticated && stored.authToken.isNotBlank()) {
          refreshAllFromServer()
        }
      }
    }
  }

  private fun observeWebSocketStatus() {
    viewModelScope.launch {
      client.wsConnected.collect { connected ->
        _uiState.update { it.copy(wsConnected = connected) }
      }
    }
  }

  private fun observeRealtimeEvents() {
    viewModelScope.launch {
      client.events.collect { event ->
        when (event) {
          is RealtimeEvent.Snapshot -> {
            applyWhatsAppStatus(event.whatsapp)
            applyAutomationState(event.automation)
          }
          is RealtimeEvent.WhatsAppStatus -> applyWhatsAppStatus(event.status)
          is RealtimeEvent.PairingCode -> {
            _uiState.update { it.copy(pairingCode = event.code) }
          }
          is RealtimeEvent.QrCode -> {
            _uiState.update { it.copy(qrCode = event.qr) }
          }
          is RealtimeEvent.AutomationState -> applyAutomationState(event.state)
          is RealtimeEvent.Error -> showBanner(event.message, isError = true)
        }
      }
    }
  }

  private fun applyWhatsAppStatus(dto: WhatsAppStatusDto) {
    _uiState.update { state ->
      state.copy(
        waStatus = WhatsAppConnectionStatus.fromWire(dto.status),
        pairingCode = dto.pairingCode.ifBlank { state.pairingCode.takeIf { dto.status == "connecting" }.orEmpty() },
        qrCode = dto.qrCode,
        hasSavedSession = dto.hasSavedSession,
      )
    }
  }

  private fun applyAutomationState(dto: AutomationStateResponse) {
    _uiState.update { state ->
      state.copy(
        targetJid = dto.config.targetJid,
        scriptText = dto.config.scriptText,
        suffix = dto.config.suffix,
        delayMsInput = dto.config.delayMs.toString(),
        hasSecretKeywordSaved = dto.config.hasSecretKeyword,
        caseSensitive = dto.config.caseSensitive,
        allowSelfTrigger = dto.config.allowSelfTrigger,
        allowTargetChatTrigger = dto.config.allowTargetChatTrigger,
        automationStatus = AutomationRunStatus.fromWire(dto.runtime.status),
        messagesSent = dto.runtime.messagesSent,
        currentIndex = dto.runtime.currentIndex,
        totalMessages = dto.runtime.totalMessages,
        lastError = dto.runtime.lastError,
      )
    }
  }

  fun toggleDarkMode() {
    val next = !_uiState.value.darkMode
    _uiState.update { it.copy(darkMode = next) }
    viewModelScope.launch { prefs.setDarkMode(next) }
  }

  fun updateServerUrl(value: String) {
    _uiState.update { it.copy(serverUrl = value) }
  }

  fun updateEmailInput(value: String) {
    _uiState.update { it.copy(emailInput = value) }
  }

  fun updatePasswordInput(value: String) {
    _uiState.update { it.copy(passwordInput = value) }
  }

  fun updateCountryCode(code: String) {
    _uiState.update { it.copy(countryCode = code) }
    viewModelScope.launch { prefs.savePhoneInput(code, _uiState.value.phoneNumber) }
  }

  fun updatePhoneNumber(value: String) {
    val filtered = value.filter { it.isDigit() || it == ' ' || it == '-' }
    _uiState.update { it.copy(phoneNumber = filtered) }
    viewModelScope.launch { prefs.savePhoneInput(_uiState.value.countryCode, filtered) }
  }

  fun signIn(isRegister: Boolean) {
    val state = _uiState.value
    val url = BackendClient.sanitizeBaseUrl(state.serverUrl)
    val email = state.emailInput.trim()
    val password = state.passwordInput

    if (email.isBlank() || !email.contains("@")) {
      showBanner("Enter a valid email address.", isError = true)
      return
    }
    if (password.length < 8) {
      showBanner("Password must be at least 8 characters.", isError = true)
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isAuthLoading = true) }
      try {
        client.configure(url, "")
        val response = if (isRegister) {
          client.api().register(AuthRequest(email, password))
        } else {
          client.api().login(AuthRequest(email, password))
        }

        if (response.isSuccessful && response.body() != null) {
          val body = response.body()!!
          prefs.saveAuthSession(url, body.token, body.user.email)
          client.configure(url, body.token)
          _uiState.update {
            it.copy(
              serverUrl = url,
              authToken = body.token,
              userEmail = body.user.email,
              passwordInput = "",
              isAuthLoading = false,
            )
          }
          showBanner(if (isRegister) "Account created & connected." else "Signed in to backend.")
          refreshAllFromServer()
        } else {
          _uiState.update { it.copy(isAuthLoading = false) }
          showBanner(client.parseError(response), isError = true)
        }
      } catch (e: Exception) {
        _uiState.update { it.copy(isAuthLoading = false) }
        showBanner("Cannot reach backend: ${e.localizedMessage ?: "Network error"}", isError = true)
      }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      client.disconnectWebSocket()
      prefs.clearAuthSession()
      _uiState.update {
        it.copy(
          authToken = "",
          userEmail = "",
          waStatus = WhatsAppConnectionStatus.DISCONNECTED,
          pairingCode = "",
          qrCode = "",
          chats = emptyList(),
          automationStatus = AutomationRunStatus.IDLE,
          messagesSent = 0,
          currentIndex = 0,
          totalMessages = 0,
        )
      }
      showBanner("Signed out.")
    }
  }

  fun refreshAllFromServer() {
    if (_uiState.value.authToken.isBlank()) return
    viewModelScope.launch {
      try {
        val waRes = client.api().getWhatsAppStatus()
        if (waRes.isSuccessful && waRes.body() != null) {
          applyWhatsAppStatus(waRes.body()!!)
        }
        val autoRes = client.api().getAutomationState()
        if (autoRes.isSuccessful && autoRes.body() != null) {
          applyAutomationState(autoRes.body()!!)
        }
      } catch (e: Exception) {
        showBanner("Sync error: ${e.localizedMessage ?: "Offline"}", isError = true)
      }
    }
  }

  fun connectWhatsApp() {
    if (!ensureAuthenticated()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isWaActionLoading = true) }
      try {
        val res = client.api().connectWhatsApp()
        if (res.isSuccessful && res.body() != null) {
          applyWhatsAppStatus(res.body()!!)
          showBanner("WhatsApp session connecting...")
        } else {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Connect failed: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isWaActionLoading = false) }
      }
    }
  }

  fun generatePairingCode() {
    if (!ensureAuthenticated()) return
    val state = _uiState.value
    val fullDigits = (state.countryCode + state.phoneNumber).filter { it.isDigit() }
    if (fullDigits.length < 7) {
      showBanner("Enter a valid phone number with country code.", isError = true)
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isWaActionLoading = true) }
      try {
        val res = client.api().requestPairingCode(PairingCodeRequest(fullDigits))
        if (res.isSuccessful && res.body() != null) {
          val code = res.body()!!.pairingCode
          _uiState.update { it.copy(pairingCode = code) }
          showBanner("Pairing code ready: $code")
        } else {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Pairing request failed: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isWaActionLoading = false) }
      }
    }
  }

  fun disconnectWhatsApp() {
    if (!ensureAuthenticated()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isWaActionLoading = true) }
      try {
        val res = client.api().disconnectWhatsApp()
        if (res.isSuccessful && res.body() != null) {
          applyWhatsAppStatus(res.body()!!)
          _uiState.update { it.copy(pairingCode = "", qrCode = "", chats = emptyList()) }
          showBanner("WhatsApp session disconnected.")
        } else {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Disconnect failed: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isWaActionLoading = false) }
      }
    }
  }

  fun loadChats() {
    if (!ensureAuthenticated()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isChatsLoading = true) }
      try {
        val res = client.api().getWhatsAppChats()
        if (res.isSuccessful && res.body() != null) {
          _uiState.update { it.copy(chats = res.body()!!.chats) }
        } else {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Failed to fetch chats: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isChatsLoading = false) }
      }
    }
  }

  fun updateTargetJid(value: String) {
    _uiState.update { it.copy(targetJid = value) }
  }

  fun updateScriptText(value: String) {
    _uiState.update { it.copy(scriptText = value) }
  }

  fun updateSuffix(value: String) {
    _uiState.update { it.copy(suffix = value) }
  }

  fun updateSecretKeywordInput(value: String) {
    _uiState.update { it.copy(secretKeywordInput = value) }
  }

  fun updateCaseSensitive(enabled: Boolean) {
    _uiState.update { it.copy(caseSensitive = enabled) }
    if (_uiState.value.isAuthenticated) {
      pushConfigPatch(ConfigUpdateRequest(caseSensitive = enabled), silent = true)
    }
  }

  fun updateAllowSelfTrigger(enabled: Boolean) {
    _uiState.update { it.copy(allowSelfTrigger = enabled) }
    if (_uiState.value.isAuthenticated) {
      pushConfigPatch(ConfigUpdateRequest(allowSelfTrigger = enabled), silent = true)
    }
  }

  fun updateAllowTargetChatTrigger(enabled: Boolean) {
    _uiState.update { it.copy(allowTargetChatTrigger = enabled) }
    if (_uiState.value.isAuthenticated) {
      pushConfigPatch(ConfigUpdateRequest(allowTargetChatTrigger = enabled), silent = true)
    }
  }

  /**
   * Applies Sending Delay changes immediately while automation is running without restarting.
   */
  fun updateDelayMsInput(value: String) {
    val digitsOnly = value.filter { it.isDigit() }.take(7)
    _uiState.update { it.copy(delayMsInput = digitsOnly) }

    val parsedDelay = digitsOnly.toLongOrNull() ?: return
    if (!_uiState.value.isAuthenticated) return

    delaySyncJob?.cancel()
    delaySyncJob = viewModelScope.launch {
      delay(150)
      val sentViaWs = client.sendWsConfigDelay(parsedDelay)
      if (!sentViaWs) {
        pushConfigPatch(ConfigUpdateRequest(delayMs = parsedDelay), silent = true)
      }
    }
  }

  fun saveFullAutomationConfig(onSuccess: (() -> Unit)? = null) {
    if (!ensureAuthenticated()) return
    val state = _uiState.value
    val delayMs = state.delayMsInput.toLongOrNull()?.coerceIn(0L, 3600000L) ?: 500L
    val patch = ConfigUpdateRequest(
      targetJid = state.targetJid,
      scriptText = state.scriptText,
      suffix = state.suffix,
      delayMs = delayMs,
      secretKeyword = state.secretKeywordInput.takeIf { it.isNotEmpty() },
      caseSensitive = state.caseSensitive,
      allowSelfTrigger = state.allowSelfTrigger,
      allowTargetChatTrigger = state.allowTargetChatTrigger,
    )
    pushConfigPatch(patch, silent = false, onSuccess = onSuccess)
  }

  fun clearSecretKeyword() {
    if (!ensureAuthenticated()) return
    _uiState.update { it.copy(secretKeywordInput = "", hasSecretKeywordSaved = false) }
    pushConfigPatch(ConfigUpdateRequest(secretKeyword = ""), silent = false)
  }

  private fun pushConfigPatch(
    patch: ConfigUpdateRequest,
    silent: Boolean,
    onSuccess: (() -> Unit)? = null,
  ) {
    viewModelScope.launch {
      if (!silent) _uiState.update { it.copy(isConfigSaving = true) }
      try {
        val res = client.api().updateAutomationConfig(patch)
        if (res.isSuccessful && res.body() != null) {
          applyAutomationState(res.body()!!)
          if (!silent) {
            if (patch.secretKeyword != null) {
              _uiState.update { it.copy(secretKeywordInput = "") }
            }
            showBanner("Automation settings saved.")
          }
          onSuccess?.invoke()
        } else if (!silent) {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        if (!silent) {
          showBanner("Save failed: ${e.localizedMessage ?: "Network error"}", isError = true)
        }
      } finally {
        if (!silent) _uiState.update { it.copy(isConfigSaving = false) }
      }
    }
  }

  fun startAutomation() {
    if (!ensureAuthenticated()) return
    val state = _uiState.value
    if (state.targetJid.isBlank()) {
      showBanner("Select or enter a Target Chat / Phone Number first.", isError = true)
      return
    }
    if (state.parsedSentences.isEmpty()) {
      showBanner("Add at least one sentence to the Message Script.", isError = true)
      return
    }

    // Persist latest editor fields first, then start
    viewModelScope.launch {
      _uiState.update { it.copy(isAutomationActionLoading = true) }
      try {
        val delayMs = state.delayMsInput.toLongOrNull()?.coerceIn(0L, 3600000L) ?: 500L
        val saveRes = client.api().updateAutomationConfig(
          ConfigUpdateRequest(
            targetJid = state.targetJid,
            scriptText = state.scriptText,
            suffix = state.suffix,
            delayMs = delayMs,
            secretKeyword = state.secretKeywordInput.takeIf { it.isNotEmpty() },
            caseSensitive = state.caseSensitive,
            allowSelfTrigger = state.allowSelfTrigger,
            allowTargetChatTrigger = state.allowTargetChatTrigger,
          ),
        )
        if (!saveRes.isSuccessful) {
          showBanner(client.parseError(saveRes), isError = true)
          return@launch
        }
        val startRes = client.api().startAutomation()
        if (startRes.isSuccessful && startRes.body() != null) {
          applyAutomationState(startRes.body()!!)
          if (state.secretKeywordInput.isNotEmpty()) {
            _uiState.update { it.copy(secretKeywordInput = "") }
          }
          showBanner("Automation running.")
        } else {
          showBanner(client.parseError(startRes), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Start failed: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isAutomationActionLoading = false) }
      }
    }
  }

  fun pauseAutomation() {
    if (!ensureAuthenticated()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isAutomationActionLoading = true) }
      try {
        val res = client.api().pauseAutomation()
        if (res.isSuccessful && res.body() != null) {
          applyAutomationState(res.body()!!)
          showBanner("Paused — message position preserved.")
        } else {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Pause failed: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isAutomationActionLoading = false) }
      }
    }
  }

  fun stopAutomation() {
    if (!ensureAuthenticated()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isAutomationActionLoading = true) }
      try {
        val res = client.api().stopAutomation()
        if (res.isSuccessful && res.body() != null) {
          applyAutomationState(res.body()!!)
          showBanner("Automation stopped.")
        } else {
          showBanner(client.parseError(res), isError = true)
        }
      } catch (e: Exception) {
        showBanner("Stop failed: ${e.localizedMessage ?: "Network error"}", isError = true)
      } finally {
        _uiState.update { it.copy(isAutomationActionLoading = false) }
      }
    }
  }

  fun dismissBanner() {
    bannerClearJob?.cancel()
    _uiState.update { it.copy(bannerMessage = null) }
  }

  private fun showBanner(message: String, isError: Boolean = false) {
    bannerClearJob?.cancel()
    _uiState.update { it.copy(bannerMessage = message, bannerIsError = isError) }
    bannerClearJob = viewModelScope.launch {
      delay(4000)
      _uiState.update { it.copy(bannerMessage = null) }
    }
  }

  private fun ensureAuthenticated(): Boolean {
    if (_uiState.value.authToken.isBlank()) {
      showBanner("Sign in to your remote backend server first.", isError = true)
      return false
    }
    return true
  }

  override fun onCleared() {
    super.onCleared()
    client.disconnectWebSocket()
  }
}
