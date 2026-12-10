package jp.sugurunatsuno.titanlauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.AppRepository
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import jp.sugurunatsuno.titanlauncher.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Internal screens (no NavHost, so switches are instant and animation-free). */
enum class LauncherScreen {
    TOP,
    APP_LIST,
    SETTINGS,
}

/**
 * Owns the settings flow, the (re)loadable app list and screen navigation.
 * Acquiring the app list happens on [Dispatchers.IO]; [LauncherApps.Callback]
 * changes from the system reload it (see [AppRepository.createCallback]).
 */
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val appRepository = AppRepository(application)

    val settings: StateFlow<LauncherSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherSettings(),
    )

    private val _allApps = MutableStateFlow<List<AppEntry>>(emptyList())
    val allApps: StateFlow<List<AppEntry>> = _allApps.asStateFlow()

    private val _screen = MutableStateFlow(LauncherScreen.TOP)
    val screen: StateFlow<LauncherScreen> = _screen.asStateFlow()

    private val _appListInitialQuery = MutableStateFlow("")
    val appListInitialQuery: StateFlow<String> = _appListInitialQuery.asStateFlow()

    private val appsCallback = appRepository.createCallback { reloadApps() }

    init {
        reloadApps()
        appRepository.registerCallback(appsCallback)
    }

    override fun onCleared() {
        appRepository.unregisterCallback(appsCallback)
        super.onCleared()
    }

    fun reloadApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { appRepository.loadApps() }
            _allApps.value = apps
        }
    }

    fun goTop() {
        _appListInitialQuery.value = ""
        _screen.value = LauncherScreen.TOP
    }

    fun openAppList(initialQuery: String = "") {
        _appListInitialQuery.value = initialQuery
        _screen.value = LauncherScreen.APP_LIST
    }

    fun openSettings() {
        _screen.value = LauncherScreen.SETTINGS
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.updateSettings(transform) }
    }

    fun togglePinned(entry: AppEntry) {
        viewModelScope.launch { settingsRepository.togglePinned(entry.key) }
    }

    fun removePinned(entry: AppEntry) {
        viewModelScope.launch { settingsRepository.removePinned(entry.key) }
    }

    /** @param direction -1 = move up (earlier), +1 = move down (later). */
    fun movePinned(entry: AppEntry, direction: Int) {
        viewModelScope.launch { settingsRepository.movePinned(entry.key, direction) }
    }

    fun toggleHidden(entry: AppEntry) {
        viewModelScope.launch { settingsRepository.toggleHidden(entry.key) }
    }

    fun resetSettings() {
        viewModelScope.launch { settingsRepository.resetToDefaults() }
    }
}
