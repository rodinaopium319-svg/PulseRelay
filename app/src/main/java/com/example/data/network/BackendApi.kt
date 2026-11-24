package com.example.data.network

import com.example.data.model.AuthRequest
import com.example.data.model.AuthResponse
import com.example.data.model.AutomationStateResponse
import com.example.data.model.ChatsResponse
import com.example.data.model.ConfigUpdateRequest
import com.example.data.model.PairingCodeRequest
import com.example.data.model.PairingCodeResponse
import com.example.data.model.WhatsAppStatusDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

interface BackendApi {
  @POST("api/auth/register")
  suspend fun register(@Body request: AuthRequest): Response<AuthResponse>

  @POST("api/auth/login")
  suspend fun login(@Body request: AuthRequest): Response<AuthResponse>

  @GET("api/whatsapp/status")
  suspend fun getWhatsAppStatus(): Response<WhatsAppStatusDto>

  @POST("api/whatsapp/connect")
  suspend fun connectWhatsApp(): Response<WhatsAppStatusDto>

  @POST("api/whatsapp/pairing-code")
  suspend fun requestPairingCode(@Body request: PairingCodeRequest): Response<PairingCodeResponse>

  @POST("api/whatsapp/disconnect")
  suspend fun disconnectWhatsApp(): Response<WhatsAppStatusDto>

  @GET("api/whatsapp/chats")
  suspend fun getWhatsAppChats(): Response<ChatsResponse>

  @GET("api/automation/state")
  suspend fun getAutomationState(): Response<AutomationStateResponse>

  @PUT("api/automation/config")
  suspend fun updateAutomationConfig(@Body request: ConfigUpdateRequest): Response<AutomationStateResponse>

  @POST("api/automation/start")
  suspend fun startAutomation(): Response<AutomationStateResponse>

  @POST("api/automation/pause")
  suspend fun pauseAutomation(): Response<AutomationStateResponse>

  @POST("api/automation/stop")
  suspend fun stopAutomation(): Response<AutomationStateResponse>
}
