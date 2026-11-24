package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AuthRequest(
  val email: String,
  val password: String,
)

@JsonClass(generateAdapter = true)
data class UserDto(
  val id: String,
  val email: String,
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
  val token: String,
  val user: UserDto,
)

@JsonClass(generateAdapter = true)
data class WhatsAppStatusDto(
  val status: String = "disconnected",
  val phoneNumber: String = "",
  val pairingCode: String = "",
  val qrCode: String = "",
  val hasSavedSession: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class PairingCodeRequest(
  val phoneNumber: String,
)

@JsonClass(generateAdapter = true)
data class PairingCodeResponse(
  val pairingCode: String,
  val rawCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class WhatsAppChatDto(
  val jid: String,
  val name: String,
  val isGroup: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class ChatsResponse(
  val chats: List<WhatsAppChatDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AutomationConfigDto(
  val targetJid: String = "",
  val scriptText: String = "",
  val suffix: String = "",
  val delayMs: Long = 500L,
  val hasSecretKeyword: Boolean = false,
  val caseSensitive: Boolean = true,
  val allowSelfTrigger: Boolean = true,
  val allowTargetChatTrigger: Boolean = false,
  val authorizedSenders: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AutomationRuntimeDto(
  val status: String = "idle",
  val currentIndex: Int = 0,
  val messagesSent: Int = 0,
  val totalMessages: Int = 0,
  val lastError: String = "",
  val updatedAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class AutomationStateResponse(
  val config: AutomationConfigDto = AutomationConfigDto(),
  val runtime: AutomationRuntimeDto = AutomationRuntimeDto(),
)

@JsonClass(generateAdapter = true)
data class ConfigUpdateRequest(
  val targetJid: String? = null,
  val scriptText: String? = null,
  val suffix: String? = null,
  val delayMs: Long? = null,
  val secretKeyword: String? = null,
  val caseSensitive: Boolean? = null,
  val allowSelfTrigger: Boolean? = null,
  val allowTargetChatTrigger: Boolean? = null,
  val authorizedSenders: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class ApiErrorDto(
  val error: String? = null,
)

enum class WhatsAppConnectionStatus(val wireValue: String) {
  DISCONNECTED("disconnected"),
  CONNECTING("connecting"),
  CONNECTED("connected"),
  CONNECTION_LOST("connection_lost");

  companion object {
    fun fromWire(value: String?): WhatsAppConnectionStatus {
      return entries.firstOrNull { it.wireValue == value } ?: DISCONNECTED
    }
  }
}

enum class AutomationRunStatus(val wireValue: String) {
  IDLE("idle"),
  RUNNING("running"),
  PAUSED("paused"),
  STOPPED("stopped"),
  COMPLETED("completed"),
  INTERRUPTED("interrupted");

  companion object {
    fun fromWire(value: String?): AutomationRunStatus {
      return entries.firstOrNull { it.wireValue == value } ?: IDLE
    }
  }
}

data class CountryCodeOption(
  val name: String,
  val dialCode: String,
  val flag: String,
)

object CountryCodes {
  val list = listOf(
    CountryCodeOption("United States", "+1", "🇺🇸"),
    CountryCodeOption("United Kingdom", "+44", "🇬🇧"),
    CountryCodeOption("Egypt", "+20", "🇪🇬"),
    CountryCodeOption("Saudi Arabia", "+966", "🇸🇦"),
    CountryCodeOption("United Arab Emirates", "+971", "🇦🇪"),
    CountryCodeOption("Germany", "+49", "🇩🇪"),
    CountryCodeOption("France", "+33", "🇫🇷"),
    CountryCodeOption("India", "+91", "🇮🇳"),
    CountryCodeOption("Brazil", "+55", "🇧🇷"),
    CountryCodeOption("Canada", "+1", "🇨🇦"),
    CountryCodeOption("Spain", "+34", "🇪🇸"),
    CountryCodeOption("Italy", "+39", "🇮🇹"),
    CountryCodeOption("Turkey", "+90", "🇹🇷"),
    CountryCodeOption("Indonesia", "+62", "🇮🇩"),
    CountryCodeOption("Malaysia", "+60", "🇲🇾"),
    CountryCodeOption("Morocco", "+212", "🇲🇦"),
    CountryCodeOption("Jordan", "+962", "🇯🇴"),
    CountryCodeOption("Kuwait", "+965", "🇰🇼"),
    CountryCodeOption("Qatar", "+974", "🇶🇦"),
    CountryCodeOption("Australia", "+61", "🇦🇺"),
  )
}

object ScriptParser {
  private val sentenceBoundary = Regex("(?<=[.!?])\\s+")

  fun parseSentences(scriptText: String): List<String> {
    if (scriptText.isBlank()) return emptyList()
    val lines = scriptText.split(Regex("\\r?\\n+")).map { it.trim() }.filter { it.isNotEmpty() }
    val sentences = mutableListOf<String>()
    for (line in lines) {
      val parts = line.split(sentenceBoundary).map { it.trim() }.filter { it.isNotEmpty() }
      sentences.addAll(parts)
    }
    return sentences
  }

  fun applySuffix(sentence: String, suffix: String): String {
    val cleanSentence = sentence.trim()
    val cleanSuffix = suffix.trim()
    return if (cleanSuffix.isEmpty()) cleanSentence else "$cleanSentence $cleanSuffix"
  }
}
