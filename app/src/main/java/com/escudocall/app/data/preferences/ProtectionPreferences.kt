package com.escudocall.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.escudocall.app.domain.model.BlockAction
import com.escudocall.app.domain.model.ProtectionMode
import com.escudocall.app.domain.model.ProtectionSettings
import com.escudocall.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.protectionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "escudocall_settings"
)

class ProtectionPreferences(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("protection_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BLOCK_ACTION = stringPreferencesKey("block_action")
        val BLOCK_PRIVATE = booleanPreferencesKey("block_private_numbers")
        val AUTO_BLOCK_SPAM = booleanPreferencesKey("auto_block_known_spam")
        val SHOW_OVERLAY = booleanPreferencesKey("show_overlay_during_call")
        val SHOW_OVERLAY_CONTACTS = booleanPreferencesKey("show_overlay_for_contacts")
        val SHOW_POST_CALL = booleanPreferencesKey("show_post_call_summary")
        val ALLOW_REPEATED_EMERGENCY = booleanPreferencesKey("allow_repeated_emergency")
        val ALERT_SPAM_SMS = booleanPreferencesKey("alert_on_spam_sms")
        val SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
        val SCHEDULE_START_HOUR = intPreferencesKey("schedule_start_hour")
        val SCHEDULE_START_MINUTE = intPreferencesKey("schedule_start_minute")
        val SCHEDULE_END_HOUR = intPreferencesKey("schedule_end_hour")
        val SCHEDULE_END_MINUTE = intPreferencesKey("schedule_end_minute")
    }

    val settingsFlow: Flow<ProtectionSettings> = context.protectionDataStore.data.map { prefs ->
        val mode = prefs[Keys.MODE]?.let { name ->
            ProtectionMode.entries.firstOrNull { it.name == name }
        } ?: ProtectionMode.IDENTIFY_AND_DECIDE

        val action = prefs[Keys.BLOCK_ACTION]?.let { name ->
            BlockAction.entries.firstOrNull { it.name == name }
        } ?: BlockAction.REJECT_SILENT

        val themeMode = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.SYSTEM

        ProtectionSettings(
            mode = mode,
            themeMode = themeMode,
            blockAction = action,
            blockPrivateNumbers = prefs[Keys.BLOCK_PRIVATE] ?: true,
            autoBlockKnownSpamInIdentifyMode = prefs[Keys.AUTO_BLOCK_SPAM] ?: false,
            showOverlayDuringCall = prefs[Keys.SHOW_OVERLAY] ?: true,
            showOverlayForContacts = prefs[Keys.SHOW_OVERLAY_CONTACTS] ?: true,
            showPostCallSummary = prefs[Keys.SHOW_POST_CALL] ?: true,
            allowRepeatedEmergencyCalls = prefs[Keys.ALLOW_REPEATED_EMERGENCY] ?: false,
            alertOnSpamSms = prefs[Keys.ALERT_SPAM_SMS] ?: true,
            scheduleEnabled = prefs[Keys.SCHEDULE_ENABLED] ?: false,
            scheduleStartHour = prefs[Keys.SCHEDULE_START_HOUR] ?: 22,
            scheduleStartMinute = prefs[Keys.SCHEDULE_START_MINUTE] ?: 0,
            scheduleEndHour = prefs[Keys.SCHEDULE_END_HOUR] ?: 7,
            scheduleEndMinute = prefs[Keys.SCHEDULE_END_MINUTE] ?: 0
        )
    }

    suspend fun getCurrentSettings(): ProtectionSettings = settingsFlow.first()

    suspend fun setMode(mode: ProtectionMode) {
        context.protectionDataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.protectionDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun setBlockAction(action: BlockAction) {
        context.protectionDataStore.edit { it[Keys.BLOCK_ACTION] = action.name }
    }

    suspend fun setBlockPrivateNumbers(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.BLOCK_PRIVATE] = enabled }
    }

    suspend fun setAutoBlockKnownSpam(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.AUTO_BLOCK_SPAM] = enabled }
    }

    suspend fun setShowOverlayDuringCall(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.SHOW_OVERLAY] = enabled }
    }

    suspend fun setShowOverlayForContacts(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.SHOW_OVERLAY_CONTACTS] = enabled }
    }

    suspend fun setShowPostCallSummary(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.SHOW_POST_CALL] = enabled }
    }

    suspend fun setAllowRepeatedEmergencyCalls(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.ALLOW_REPEATED_EMERGENCY] = enabled }
    }

    suspend fun setAlertOnSpamSms(enabled: Boolean) {
        context.protectionDataStore.edit { it[Keys.ALERT_SPAM_SMS] = enabled }
    }

    suspend fun setSchedule(
        enabled: Boolean,
        startHour: Int? = null,
        startMinute: Int? = null,
        endHour: Int? = null,
        endMinute: Int? = null
    ) {
        context.protectionDataStore.edit { prefs ->
            prefs[Keys.SCHEDULE_ENABLED] = enabled
            if (startHour != null) prefs[Keys.SCHEDULE_START_HOUR] = startHour
            if (startMinute != null) prefs[Keys.SCHEDULE_START_MINUTE] = startMinute
            if (endHour != null) prefs[Keys.SCHEDULE_END_HOUR] = endHour
            if (endMinute != null) prefs[Keys.SCHEDULE_END_MINUTE] = endMinute
        }
    }
}
