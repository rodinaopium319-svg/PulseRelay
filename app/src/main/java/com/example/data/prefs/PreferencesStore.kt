package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pulserelay_prefs")

data class StoredSession(
  val serverUrl: String = "http://10.0.2.2:8080",
  val authToken: String = "",
  val userEmail: String = "",
  val countryCode: String = "+1",
  val phoneNumber: String = "",
  val darkMode: Boolean = false,
)

class PreferencesStore(private val context: Context) {
  private object Keys {
    val SERVER_URL = stringPreferencesKey("server_url")
    val AUTH_TOKEN = stringPreferencesKey("auth_token")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val COUNTRY_CODE = stringPreferencesKey("country_code")
    val PHONE_NUMBER = stringPreferencesKey("phone_number")
    val DARK_MODE = booleanPreferencesKey("dark_mode")
  }

  val sessionFlow: Flow<StoredSession> = context.dataStore.data.map { prefs ->
    StoredSession(
      serverUrl = prefs[Keys.SERVER_URL] ?: "http://10.0.2.2:8080",
      authToken = prefs[Keys.AUTH_TOKEN] ?: "",
      userEmail = prefs[Keys.USER_EMAIL] ?: "",
      countryCode = prefs[Keys.COUNTRY_CODE] ?: "+1",
      phoneNumber = prefs[Keys.PHONE_NUMBER] ?: "",
      darkMode = prefs[Keys.DARK_MODE] ?: false,
    )
  }

  suspend fun saveAuthSession(serverUrl: String, token: String, email: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.SERVER_URL] = serverUrl.trim().trimEnd('/')
      prefs[Keys.AUTH_TOKEN] = token
      prefs[Keys.USER_EMAIL] = email
    }
  }

  suspend fun saveServerUrl(serverUrl: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.SERVER_URL] = serverUrl.trim().trimEnd('/')
    }
  }

  suspend fun savePhoneInput(countryCode: String, phoneNumber: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.COUNTRY_CODE] = countryCode
      prefs[Keys.PHONE_NUMBER] = phoneNumber
    }
  }

  suspend fun setDarkMode(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[Keys.DARK_MODE] = enabled
    }
  }

  suspend fun clearAuthSession() {
    context.dataStore.edit { prefs ->
      prefs[Keys.AUTH_TOKEN] = ""
      prefs[Keys.USER_EMAIL] = ""
    }
  }
}
