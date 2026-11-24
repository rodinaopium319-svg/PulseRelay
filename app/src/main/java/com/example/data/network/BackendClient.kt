package com.example.data.network

import com.example.data.model.ApiErrorDto
import com.example.data.model.AutomationStateResponse
import com.example.data.model.WhatsAppStatusDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response as OkResponse
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

sealed interface RealtimeEvent {
  data class Snapshot(
    val whatsapp: WhatsAppStatusDto,
    val automation: AutomationStateResponse,
  ) : RealtimeEvent

  data class WhatsAppStatus(val status: WhatsAppStatusDto) : RealtimeEvent

  data class PairingCode(val code: String) : RealtimeEvent

  data class QrCode(val qr: String) : RealtimeEvent

  data class AutomationState(val state: AutomationStateResponse) : RealtimeEvent

  data class Error(val message: String) : RealtimeEvent
}

class BackendClient {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val moshi: Moshi = Moshi.Builder()
    .add(KotlinJsonAdapterFactory())
    .build()

  private val errorAdapter = moshi.adapter(ApiErrorDto::class.java)
  private val waStatusAdapter = moshi.adapter(WhatsAppStatusDto::class.java)
  private val automationStateAdapter = moshi.adapter(AutomationStateResponse::class.java)

  @Volatile
  private var currentBaseUrl: String = "http://10.0.2.2:8080"

  @Volatile
  private var currentToken: String = ""

  private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .pingInterval(25, TimeUnit.SECONDS)
    .addInterceptor { chain ->
      val builder = chain.request().newBuilder()
        .header("Accept", "application/json")
      val token = currentToken
      if (token.isNotBlank()) {
        builder.header("Authorization", "Bearer $token")
      }
      chain.proceed(builder.build())
    }
    .build()

  @Volatile
  private var cachedApi: BackendApi? = null

  @Volatile
  private var cachedApiUrl: String = ""

  private var activeSocket: WebSocket? = null
  private var reconnectJob: Job? = null
  private var shouldMaintainSocket = false
  private var reconnectAttempts = 0

  private val _wsConnected = MutableStateFlow(false)
  val wsConnected: StateFlow<Boolean> = _wsConnected.asStateFlow()

  private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 32)
  val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

  fun configure(baseUrl: String, token: String) {
    val sanitizedUrl = sanitizeBaseUrl(baseUrl)
    val changed = sanitizedUrl != currentBaseUrl || token != currentToken
    currentBaseUrl = sanitizedUrl
    currentToken = token

    if (token.isBlank()) {
      disconnectWebSocket()
    } else if (changed || activeSocket == null) {
      connectWebSocket()
    }
  }

  fun api(): BackendApi {
    val url = currentBaseUrl.ifBlank { "http://10.0.2.2:8080" }
    val normalized = if (url.endsWith("/")) url else "$url/"
    val existing = cachedApi
    if (existing != null && cachedApiUrl == normalized) {
      return existing
    }
    val created = Retrofit.Builder()
      .baseUrl(normalized)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(BackendApi::class.java)
    cachedApi = created
    cachedApiUrl = normalized
    return created
  }

  fun <T> parseError(response: Response<T>): String {
    val raw = response.errorBody()?.string().orEmpty()
    if (raw.isNotBlank()) {
      try {
        val parsed = errorAdapter.fromJson(raw)
        if (!parsed?.error.isNullOrBlank()) {
          return parsed!!.error!!
        }
      } catch (_: Exception) {
        // Fallback below
      }
    }
    return "Request failed (HTTP ${response.code()})"
  }

  fun sendWsConfigDelay(delayMs: Long): Boolean {
    val ws = activeSocket ?: return false
    val json = JSONObject().apply {
      put("type", "config:update")
      put("payload", JSONObject().apply { put("delayMs", delayMs) })
    }
    return ws.send(json.toString())
  }

  fun connectWebSocket() {
    if (currentToken.isBlank() || currentBaseUrl.isBlank()) return
    shouldMaintainSocket = true
    reconnectJob?.cancel()
    openSocketInternal()
  }

  fun disconnectWebSocket() {
    shouldMaintainSocket = false
    reconnectJob?.cancel()
    reconnectJob = null
    activeSocket?.close(1000, "Client sign-out")
    activeSocket = null
    _wsConnected.value = false
  }

  private fun openSocketInternal() {
    activeSocket?.cancel()
    val wsUrl = buildWebSocketUrl(currentBaseUrl) ?: return
    val request = Request.Builder()
      .url(wsUrl)
      .header("Authorization", "Bearer $currentToken")
      .build()

    activeSocket = okHttpClient.newWebSocket(
      request,
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: OkResponse) {
          reconnectAttempts = 0
          _wsConnected.value = true
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          handleInboundMessage(text)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
          _wsConnected.value = false
          if (shouldMaintainSocket && code != 4001) {
            scheduleReconnect()
          }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: OkResponse?) {
          _wsConnected.value = false
          if (shouldMaintainSocket) {
            scheduleReconnect()
          }
        }
      },
    )
  }

  private fun scheduleReconnect() {
    if (!shouldMaintainSocket || currentToken.isBlank()) return
    reconnectJob?.cancel()
    reconnectAttempts += 1
    val delayMs = (1500L * (1 shl reconnectAttempts.coerceAtMost(4))).coerceAtMost(25000L)
    reconnectJob = scope.launch {
      delay(delayMs)
      if (isActive && shouldMaintainSocket && currentToken.isNotBlank()) {
        openSocketInternal()
      }
    }
  }

  private fun handleInboundMessage(raw: String) {
    try {
      val root = JSONObject(raw)
      when (root.optString("type")) {
        "snapshot" -> {
          val waJson = root.optJSONObject("whatsapp")?.toString()
          val autoJson = root.optJSONObject("automation")?.toString()
          if (waJson != null && autoJson != null) {
            val wa = waStatusAdapter.fromJson(waJson)
            val auto = automationStateAdapter.fromJson(autoJson)
            if (wa != null && auto != null) {
              _events.tryEmit(RealtimeEvent.Snapshot(wa, auto))
            }
          }
        }
        "whatsapp:status" -> {
          val payload = root.optJSONObject("payload")?.toString() ?: return
          waStatusAdapter.fromJson(payload)?.let {
            _events.tryEmit(RealtimeEvent.WhatsAppStatus(it))
          }
        }
        "whatsapp:pairing_code" -> {
          val code = root.optJSONObject("payload")?.optString("pairingCode").orEmpty()
          if (code.isNotBlank()) {
            _events.tryEmit(RealtimeEvent.PairingCode(code))
          }
        }
        "whatsapp:qr" -> {
          val qr = root.optJSONObject("payload")?.optString("qrCode").orEmpty()
          if (qr.isNotBlank()) {
            _events.tryEmit(RealtimeEvent.QrCode(qr))
          }
        }
        "automation:state" -> {
          val payload = root.optJSONObject("payload")?.toString() ?: return
          automationStateAdapter.fromJson(payload)?.let {
            _events.tryEmit(RealtimeEvent.AutomationState(it))
          }
        }
        "error" -> {
          val msg = root.optString("message")
          if (msg.isNotBlank()) {
            _events.tryEmit(RealtimeEvent.Error(msg))
          }
        }
      }
    } catch (_: Exception) {
      // Ignore malformed frames cleanly
    }
  }

  companion object {
    fun sanitizeBaseUrl(raw: String): String {
      val trimmed = raw.trim().trimEnd('/')
      if (trimmed.isEmpty()) return "http://10.0.2.2:8080"
      return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
      } else {
        "https://$trimmed"
      }
    }

    fun buildWebSocketUrl(baseUrl: String): String? {
      val clean = sanitizeBaseUrl(baseUrl)
      return when {
        clean.startsWith("https://") -> "wss://${clean.removePrefix("https://")}/ws"
        clean.startsWith("http://") -> "ws://${clean.removePrefix("http://")}/ws"
        else -> null
      }
    }
  }
}
