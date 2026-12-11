package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smartschool_settings"
)

data class SchoolConfig(
    val name: String = "Al-Noor Smart School",
    val code: String = "SCH-101",
    val phone: String = "+923001112233",
    val githubRepo: String = ""
)

data class RosterConfig(
    val onStart: String = "07:00",
    val onEnd: String = "08:15",
    val offStart: String = "13:00",
    val qrEnabled: Boolean = true,
    val faceEnabled: Boolean = true,
    val manualPEnabled: Boolean = true,
    val autoMsg: Boolean = true,
    val tplIn: String = "{school}: {student} arrived at {time} ({status}).",
    val tplOff: String = "{school}: {student} left school at {time} ({status})."
)

data class AppUiPreferences(
    val darkTheme: Boolean = true,
    val useLiveClock: Boolean = false,
    val simTime: String = "07:45"
)

class SchoolSettingsStore(private val context: Context) {

    private object Keys {
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val SCHOOL_CODE = stringPreferencesKey("school_code")
        val SCHOOL_PHONE = stringPreferencesKey("school_phone")
        val GITHUB_REPO = stringPreferencesKey("school_github_repo")

        val ON_START = stringPreferencesKey("roster_on_start")
        val ON_END = stringPreferencesKey("roster_on_end")
        val OFF_START = stringPreferencesKey("roster_off_start")
        val QR_ENABLED = booleanPreferencesKey("roster_qr_enabled")
        val FACE_ENABLED = booleanPreferencesKey("roster_face_enabled")
        val MANUAL_P_ENABLED = booleanPreferencesKey("roster_manual_p_enabled")
        val AUTO_MSG = booleanPreferencesKey("roster_auto_msg")
        val TPL_IN = stringPreferencesKey("roster_tpl_in")
        val TPL_OFF = stringPreferencesKey("roster_tpl_off")

        val DARK_THEME = booleanPreferencesKey("ui_dark_theme")
        val USE_LIVE_CLOCK = booleanPreferencesKey("ui_use_live_clock")
        val SIM_TIME = stringPreferencesKey("ui_sim_time")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded_v1")
    }

    val schoolConfig: Flow<SchoolConfig> = context.settingsDataStore.data.map { prefs ->
        SchoolConfig(
            name = prefs[Keys.SCHOOL_NAME] ?: "Al-Noor Smart School",
            code = prefs[Keys.SCHOOL_CODE] ?: "SCH-101",
            phone = prefs[Keys.SCHOOL_PHONE] ?: "+923001112233",
            githubRepo = prefs[Keys.GITHUB_REPO] ?: ""
        )
    }

    val rosterConfig: Flow<RosterConfig> = context.settingsDataStore.data.map { prefs ->
        RosterConfig(
            onStart = prefs[Keys.ON_START] ?: "07:00",
            onEnd = prefs[Keys.ON_END] ?: "08:15",
            offStart = prefs[Keys.OFF_START] ?: "13:00",
            qrEnabled = prefs[Keys.QR_ENABLED] ?: true,
            faceEnabled = prefs[Keys.FACE_ENABLED] ?: true,
            manualPEnabled = prefs[Keys.MANUAL_P_ENABLED] ?: true,
            autoMsg = prefs[Keys.AUTO_MSG] ?: true,
            tplIn = prefs[Keys.TPL_IN] ?: "{school}: {student} arrived at {time} ({status}).",
            tplOff = prefs[Keys.TPL_OFF] ?: "{school}: {student} left school at {time} ({status})."
        )
    }

    val uiPreferences: Flow<AppUiPreferences> = context.settingsDataStore.data.map { prefs ->
        AppUiPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            useLiveClock = prefs[Keys.USE_LIVE_CLOCK] ?: false,
            simTime = prefs[Keys.SIM_TIME] ?: "07:45"
        )
    }

    suspend fun hasSeeded(): Boolean {
        return context.settingsDataStore.data.first()[Keys.HAS_SEEDED] ?: false
    }

    suspend fun markSeeded() {
        context.settingsDataStore.edit { it[Keys.HAS_SEEDED] = true }
    }

    suspend fun saveSchoolConfig(config: SchoolConfig) {
        settingsStoreEdit(config)
    }

    private suspend fun settingsStoreEdit(config: SchoolConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SCHOOL_NAME] = config.name.trim().ifEmpty { "Al-Noor Smart School" }
            prefs[Keys.SCHOOL_CODE] = config.code.trim().ifEmpty { "SCH-101" }
            prefs[Keys.SCHOOL_PHONE] = config.phone.trim()
            prefs[Keys.GITHUB_REPO] = config.githubRepo.trim()
        }
    }

    suspend fun saveRosterConfig(config: RosterConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.ON_START] = config.onStart
            prefs[Keys.ON_END] = config.onEnd
            prefs[Keys.OFF_START] = config.offStart
            prefs[Keys.QR_ENABLED] = config.qrEnabled
            prefs[Keys.FACE_ENABLED] = config.faceEnabled
            prefs[Keys.MANUAL_P_ENABLED] = config.manualPEnabled
            prefs[Keys.AUTO_MSG] = config.autoMsg
            prefs[Keys.TPL_IN] = config.tplIn
            prefs[Keys.TPL_OFF] = config.tplOff
        }
    }

    suspend fun setSimTime(timeHHmm: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SIM_TIME] = timeHHmm
            prefs[Keys.USE_LIVE_CLOCK] = false
        }
    }

    suspend fun setUseLiveClock(useLive: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.USE_LIVE_CLOCK] = useLive
        }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = dark
        }
    }
}
