package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vexoraPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "vexora_settings")

data class UserPreferences(
  val darkMode: Boolean = true,
  val languageCode: String = "EN",
  val defaultExportQuality: String = "1080p",
  val defaultFps: Int = 30,
  val lowResProxyMode: Boolean = true,
  val hardwareAcceleration: Boolean = true,
  val notificationsEnabled: Boolean = true,
  val autoSaveRecoveryProjectId: String? = null,
  val permissionsPromptShown: Boolean = false
)

class UserPreferencesStore(private val context: Context) {

  private object Keys {
    val DARK_MODE = booleanPreferencesKey("dark_mode")
    val LANGUAGE = stringPreferencesKey("language_code")
    val EXPORT_QUALITY = stringPreferencesKey("default_export_quality")
    val DEFAULT_FPS = intPreferencesKey("default_fps")
    val PROXY_MODE = booleanPreferencesKey("low_res_proxy_mode")
    val HARDWARE_ACCEL = booleanPreferencesKey("hardware_acceleration")
    val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
    val RECOVERY_PROJECT_ID = stringPreferencesKey("auto_save_recovery_project_id")
    val PERMISSIONS_PROMPT_SHOWN = booleanPreferencesKey("permissions_prompt_shown")
  }

  val preferencesFlow: Flow<UserPreferences> = context.vexoraPrefsDataStore.data.map { prefs ->
    UserPreferences(
      darkMode = prefs[Keys.DARK_MODE] ?: true,
      languageCode = prefs[Keys.LANGUAGE] ?: "EN",
      defaultExportQuality = prefs[Keys.EXPORT_QUALITY] ?: "1080p",
      defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
      lowResProxyMode = prefs[Keys.PROXY_MODE] ?: true,
      hardwareAcceleration = prefs[Keys.HARDWARE_ACCEL] ?: true,
      notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
      autoSaveRecoveryProjectId = prefs[Keys.RECOVERY_PROJECT_ID],
      permissionsPromptShown = prefs[Keys.PERMISSIONS_PROMPT_SHOWN] ?: false
    )
  }

  suspend fun setDarkMode(enabled: Boolean) {
    context.vexoraPrefsDataStore.edit { it[Keys.DARK_MODE] = enabled }
  }

  suspend fun setLanguage(code: String) {
    context.vexoraPrefsDataStore.edit { it[Keys.LANGUAGE] = code }
  }

  suspend fun setDefaultExportQuality(quality: String) {
    context.vexoraPrefsDataStore.edit { it[Keys.EXPORT_QUALITY] = quality }
  }

  suspend fun setDefaultFps(fps: Int) {
    context.vexoraPrefsDataStore.edit { it[Keys.DEFAULT_FPS] = fps }
  }

  suspend fun setProxyMode(enabled: Boolean) {
    context.vexoraPrefsDataStore.edit { it[Keys.PROXY_MODE] = enabled }
  }

  suspend fun setHardwareAccel(enabled: Boolean) {
    context.vexoraPrefsDataStore.edit { it[Keys.HARDWARE_ACCEL] = enabled }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.vexoraPrefsDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
  }

  suspend fun setRecoveryProjectId(projectId: String?) {
    context.vexoraPrefsDataStore.edit {
      if (projectId == null) it.remove(Keys.RECOVERY_PROJECT_ID)
      else it[Keys.RECOVERY_PROJECT_ID] = projectId
    }
  }

  suspend fun setPermissionsPromptShown(shown: Boolean) {
    context.vexoraPrefsDataStore.edit { it[Keys.PERMISSIONS_PROMPT_SHOWN] = shown }
  }
}
