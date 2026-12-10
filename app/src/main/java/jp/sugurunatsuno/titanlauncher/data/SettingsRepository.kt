package jp.sugurunatsuno.titanlauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

// Single DataStore instance for the whole process (must be a top-level delegate).
private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
)

/**
 * Persists [LauncherSettings], the pinned-app order and the hidden-app set
 * with Jetpack DataStore (Preferences).
 *
 * Pinned apps are stored as one comma-joined string rather than a string set,
 * because a set would lose the user-defined order (component names never
 * contain commas, so the encoding is safe).
 */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.launcherDataStore

    val settings: Flow<LauncherSettings> = dataStore.data
        .catch { error ->
            // A corrupted/unreadable file should not crash the home screen:
            // fall back to defaults (the next edit rewrites the file).
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toSettings() }

    /** Atomically replaces all settings with [transform] applied to the current ones. */
    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toSettings())
            prefs.writeSettings(updated)
        }
    }

    /** Adds [key] to the end of the pinned order, or removes it if already pinned. */
    suspend fun togglePinned(key: String) {
        dataStore.edit { prefs ->
            val current = prefs.pinnedKeys()
            val next = if (key in current) current - key else current + key
            prefs[PinnedAppsKey] = next.joinToString(",")
        }
    }

    suspend fun removePinned(key: String) {
        dataStore.edit { prefs ->
            prefs[PinnedAppsKey] = (prefs.pinnedKeys() - key).joinToString(",")
        }
    }

    /** Swaps [key] with its neighbour in the pinned order ([direction] -1 = up, +1 = down). */
    suspend fun movePinned(key: String, direction: Int) {
        dataStore.edit { prefs ->
            val current = prefs.pinnedKeys().toMutableList()
            val index = current.indexOf(key)
            val target = index + direction
            if (index < 0 || target !in current.indices) return@edit
            current.removeAt(index)
            current.add(target, key)
            prefs[PinnedAppsKey] = current.joinToString(",")
        }
    }

    suspend fun toggleHidden(key: String) {
        dataStore.edit { prefs ->
            val current = prefs[HiddenAppsKey].orEmpty()
            prefs[HiddenAppsKey] =
                if (key in current) current - key else current + key
        }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }

    private fun Preferences.pinnedKeys(): List<String> =
        (this[PinnedAppsKey] ?: "")
            .split(",")
            .filter { it.isNotBlank() }

    private fun Preferences.toSettings(): LauncherSettings {
        val defaults = LauncherSettings()
        return LauncherSettings(
            showClock = this[ShowClockKey] ?: defaults.showClock,
            showDate = this[ShowDateKey] ?: defaults.showDate,
            showBattery = this[ShowBatteryKey] ?: defaults.showBattery,
            widgetPosition = runCatching {
                WidgetPosition.valueOf(this[WidgetPositionKey] ?: "")
            }.getOrDefault(defaults.widgetPosition),
            widgetClockTextSizeSp = this[WidgetClockTextSizeKey] ?: defaults.widgetClockTextSizeSp,
            widgetVerticalPaddingDp = this[WidgetVerticalPaddingKey] ?: defaults.widgetVerticalPaddingDp,
            pinnedApps = pinnedKeys(),
            pinnedTextSizeSp = this[PinnedTextSizeKey] ?: defaults.pinnedTextSizeSp,
            pinnedRowSpacingDp = this[PinnedRowSpacingKey] ?: defaults.pinnedRowSpacingDp,
            hiddenApps = this[HiddenAppsKey].orEmpty(),
            showAppIcons = this[ShowAppIconsKey] ?: defaults.showAppIcons,
            scrimOpacityPercent = this[ScrimOpacityKey] ?: defaults.scrimOpacityPercent,
            textColorMode = runCatching {
                TextColorMode.valueOf(this[TextColorModeKey] ?: "")
            }.getOrDefault(defaults.textColorMode),
            shadowStrengthPercent = this[ShadowStrengthKey] ?: defaults.shadowStrengthPercent,
            typeToSearch = this[TypeToSearchKey] ?: defaults.typeToSearch,
            autoLaunchSingleMatch = this[AutoLaunchSingleMatchKey] ?: defaults.autoLaunchSingleMatch,
            showAppsButton = this[ShowAppsButtonKey] ?: defaults.showAppsButton,
        )
    }

    private fun MutablePreferences.writeSettings(settings: LauncherSettings) {
        this[ShowClockKey] = settings.showClock
        this[ShowDateKey] = settings.showDate
        this[ShowBatteryKey] = settings.showBattery
        this[WidgetPositionKey] = settings.widgetPosition.name
        this[WidgetClockTextSizeKey] = settings.widgetClockTextSizeSp
        this[WidgetVerticalPaddingKey] = settings.widgetVerticalPaddingDp
        this[PinnedAppsKey] = settings.pinnedApps.joinToString(",")
        this[PinnedTextSizeKey] = settings.pinnedTextSizeSp
        this[PinnedRowSpacingKey] = settings.pinnedRowSpacingDp
        this[HiddenAppsKey] = settings.hiddenApps
        this[ShowAppIconsKey] = settings.showAppIcons
        this[ScrimOpacityKey] = settings.scrimOpacityPercent
        this[TextColorModeKey] = settings.textColorMode.name
        this[ShadowStrengthKey] = settings.shadowStrengthPercent
        this[TypeToSearchKey] = settings.typeToSearch
        this[AutoLaunchSingleMatchKey] = settings.autoLaunchSingleMatch
        this[ShowAppsButtonKey] = settings.showAppsButton
    }

    private companion object Keys {
        val ShowClockKey = booleanPreferencesKey("show_clock")
        val ShowDateKey = booleanPreferencesKey("show_date")
        val ShowBatteryKey = booleanPreferencesKey("show_battery")
        val WidgetPositionKey = stringPreferencesKey("widget_position")
        val WidgetClockTextSizeKey = floatPreferencesKey("widget_clock_text_size_sp")
        val WidgetVerticalPaddingKey = intPreferencesKey("widget_vertical_padding_dp")
        val PinnedAppsKey = stringPreferencesKey("pinned_apps")
        val PinnedTextSizeKey = floatPreferencesKey("pinned_text_size_sp")
        val PinnedRowSpacingKey = intPreferencesKey("pinned_row_spacing_dp")
        val HiddenAppsKey = stringSetPreferencesKey("hidden_apps")
        val ShowAppIconsKey = booleanPreferencesKey("show_app_icons")
        val ScrimOpacityKey = intPreferencesKey("scrim_opacity_percent")
        val TextColorModeKey = stringPreferencesKey("text_color_mode")
        val ShadowStrengthKey = intPreferencesKey("shadow_strength_percent")
        val TypeToSearchKey = booleanPreferencesKey("type_to_search")
        val AutoLaunchSingleMatchKey = booleanPreferencesKey("auto_launch_single_match")
        val ShowAppsButtonKey = booleanPreferencesKey("show_apps_button")
    }
}
