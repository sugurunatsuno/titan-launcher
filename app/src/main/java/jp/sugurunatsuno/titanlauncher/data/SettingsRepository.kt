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
 * Every mutation is a single atomic `edit`, so concurrent writers cannot lose
 * an update. Reads always expose the current settings as a [Flow]; a corrupt
 * or unreadable file falls back to defaults instead of crashing the home
 * screen.
 */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.launcherDataStore

    val settings: Flow<LauncherSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toSettings() }

    /** Atomically replaces all settings with [transform] applied to the current ones. */
    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        dataStore.edit { prefs ->
            prefs.writeSettings(transform(prefs.toSettings()).sanitized())
        }
    }

    // ---- Built-in widgets ----

    suspend fun setShowClock(visible: Boolean) =
        updateSettings { it.copy(showClock = visible) }

    suspend fun setShowDate(visible: Boolean) =
        updateSettings { it.copy(showDate = visible) }

    suspend fun setShowBattery(visible: Boolean) =
        updateSettings { it.copy(showBattery = visible) }

    suspend fun setWidgetPosition(position: WidgetPosition) =
        updateSettings { it.copy(widgetPosition = position) }

    suspend fun setClockTextSizeSp(sizeSp: Float) =
        updateSettings { it.copy(widgetClockTextSizeSp = sizeSp) }

    suspend fun setWidgetVerticalPaddingDp(paddingDp: Int) =
        updateSettings { it.copy(widgetVerticalPaddingDp = paddingDp) }

    // ---- Pinned apps ----

    /** Replaces the whole pinned order, keeping [keys] as given. */
    suspend fun setPinnedApps(keys: List<String>) =
        updateSettings { it.copy(pinnedApps = keys) }

    /** Adds [key] to the end of the pinned order, or removes it if already pinned. */
    suspend fun togglePinned(key: String) = updateSettings { it.togglePinned(key) }

    suspend fun addPinned(key: String) =
        updateSettings { it.copy(pinnedApps = it.pinnedApps + key) }

    suspend fun removePinned(key: String) =
        updateSettings { it.copy(pinnedApps = it.pinnedApps - key) }

    /** Moves [key] one step up ([direction] -1) or down (+1); no-op at the ends. */
    suspend fun movePinned(key: String, direction: Int) =
        updateSettings { it.movePinned(key, direction) }

    suspend fun setPinnedTextSizeSp(sizeSp: Float) =
        updateSettings { it.copy(pinnedTextSizeSp = sizeSp) }

    suspend fun setPinnedRowSpacingDp(spacingDp: Int) =
        updateSettings { it.copy(pinnedRowSpacingDp = spacingDp) }

    // ---- App list ----

    /** Replaces the hidden set entirely. */
    suspend fun setHiddenApps(keys: Set<String>) =
        updateSettings { it.copy(hiddenApps = keys) }

    suspend fun toggleHidden(key: String) = updateSettings { it.toggleHidden(key) }

    suspend fun setShowAppIcons(visible: Boolean) =
        updateSettings { it.copy(showAppIcons = visible) }

    suspend fun setScrimAlpha(alpha: Float) =
        updateSettings { it.copy(scrimAlpha = alpha) }

    suspend fun setAppListTextSizeSp(sizeSp: Float) =
        updateSettings { it.copy(appListTextSizeSp = sizeSp) }

    suspend fun setAppListRowPaddingDp(paddingDp: Int) =
        updateSettings { it.copy(appListRowPaddingDp = paddingDp) }

    // ---- Appearance ----

    suspend fun setTextColorMode(mode: TextColorMode) =
        updateSettings { it.copy(textColorMode = mode) }

    suspend fun setShadowStrength(strength: Float) =
        updateSettings { it.copy(shadowStrength = strength) }

    suspend fun setHideStatusBar(hidden: Boolean) =
        updateSettings { it.copy(hideStatusBar = hidden) }

    // ---- Behaviour ----

    suspend fun setTypeToSearch(enabled: Boolean) =
        updateSettings { it.copy(typeToSearch = enabled) }

    suspend fun setAutoLaunchSingleMatch(enabled: Boolean) =
        updateSettings { it.copy(autoLaunchSingleMatch = enabled) }

    suspend fun setShowAppsButton(visible: Boolean) =
        updateSettings { it.copy(showAppsButton = visible) }

    /** Deletes every stored preference, returning the defaults on the next read. */
    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }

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
            pinnedApps = PinnedAppsCodec.decode(this[PinnedAppsKey]),
            pinnedTextSizeSp = this[PinnedTextSizeKey] ?: defaults.pinnedTextSizeSp,
            pinnedRowSpacingDp = this[PinnedRowSpacingKey] ?: defaults.pinnedRowSpacingDp,
            hiddenApps = this[HiddenAppsKey].orEmpty(),
            showAppIcons = this[ShowAppIconsKey] ?: defaults.showAppIcons,
            scrimAlpha = this[ScrimAlphaKey] ?: defaults.scrimAlpha,
            appListTextSizeSp = this[AppListTextSizeKey] ?: defaults.appListTextSizeSp,
            appListRowPaddingDp = this[AppListRowPaddingKey] ?: defaults.appListRowPaddingDp,
            textColorMode = runCatching {
                TextColorMode.valueOf(this[TextColorModeKey] ?: "")
            }.getOrDefault(defaults.textColorMode),
            shadowStrength = this[ShadowStrengthKey] ?: defaults.shadowStrength,
            hideStatusBar = this[HideStatusBarKey] ?: defaults.hideStatusBar,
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
        this[PinnedAppsKey] = PinnedAppsCodec.encode(settings.pinnedApps)
        this[PinnedTextSizeKey] = settings.pinnedTextSizeSp
        this[PinnedRowSpacingKey] = settings.pinnedRowSpacingDp
        this[HiddenAppsKey] = settings.hiddenApps
        this[ShowAppIconsKey] = settings.showAppIcons
        this[ScrimAlphaKey] = settings.scrimAlpha
        this[AppListTextSizeKey] = settings.appListTextSizeSp
        this[AppListRowPaddingKey] = settings.appListRowPaddingDp
        this[TextColorModeKey] = settings.textColorMode.name
        this[ShadowStrengthKey] = settings.shadowStrength
        this[HideStatusBarKey] = settings.hideStatusBar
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
        // Stored name predates the scrimAlpha rename; kept so existing installs
        // keep their value.
        val ScrimAlphaKey = floatPreferencesKey("scrim_opacity")
        val AppListTextSizeKey = floatPreferencesKey("app_list_text_size_sp")
        val AppListRowPaddingKey = intPreferencesKey("app_list_row_padding_dp")
        val TextColorModeKey = stringPreferencesKey("text_color_mode")
        val ShadowStrengthKey = floatPreferencesKey("shadow_strength")
        val HideStatusBarKey = booleanPreferencesKey("hide_status_bar")
        val TypeToSearchKey = booleanPreferencesKey("type_to_search")
        val AutoLaunchSingleMatchKey = booleanPreferencesKey("auto_launch_single_match")
        val ShowAppsButtonKey = booleanPreferencesKey("show_apps_button")
    }
}
