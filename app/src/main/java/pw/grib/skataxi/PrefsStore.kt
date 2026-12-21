package pw.grib.skataxi

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "skataxi_prefs")

data class UserPrefs(
    val deviceToken: String,
    val employeeId: Int?,
    val userName: String,
    val employeePin: String,
    val adminPin: String,
    val themeMode: String // "system" | "dark" | "light"
)

class PrefsStore(private val context: Context) {
    companion object {
        private val KEY_DEVICE_TOKEN = stringPreferencesKey("device_token")
        private val KEY_EMPLOYEE_ID = intPreferencesKey("employee_id")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_EMPLOYEE_PIN = stringPreferencesKey("employee_pin")
        private val KEY_ADMIN_PIN = stringPreferencesKey("admin_pin")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            deviceToken = p[KEY_DEVICE_TOKEN] ?: "",
            employeeId = p[KEY_EMPLOYEE_ID],
            userName = p[KEY_USER_NAME] ?: "",
            employeePin = p[KEY_EMPLOYEE_PIN] ?: "",
            adminPin = p[KEY_ADMIN_PIN] ?: "",
            themeMode = p[KEY_THEME] ?: "system"
        )
    }

    suspend fun ensureDeviceToken(): String {
        val current = prefsFlow.first().deviceToken
        if (current.isNotBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.dataStore.edit { it[KEY_DEVICE_TOKEN] = generated }
        return generated
    }

    suspend fun saveEmployee(id: Int, fullName: String, pin: String) {
        context.dataStore.edit {
            it[KEY_EMPLOYEE_ID] = id
            it[KEY_USER_NAME] = fullName
            it[KEY_EMPLOYEE_PIN] = pin
        }
    }

    suspend fun saveAdminPin(pin: String) {
        context.dataStore.edit {
            if (pin.isBlank()) it.remove(KEY_ADMIN_PIN)
            else it[KEY_ADMIN_PIN] = pin
        }
    }

    suspend fun saveTheme(mode: String) {
        context.dataStore.edit { it[KEY_THEME] = mode }
    }
}
