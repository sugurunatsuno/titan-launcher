package jp.sugurunatsuno.titanlauncher.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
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
import java.time.LocalDateTime

/** Internal screens (no NavHost, so switches are instant and animation-free). */
enum class LauncherScreen {
    Home,
    AppList,
    Settings,
}

/**
 * Owns the settings flow, the (re)loadable app list, screen navigation and the
 * small amount of UI state shared across screens: the search query, the list
 * selection index, and the clock/date + battery readings shown by the built-in
 * widget.
 *
 * Acquiring the app list happens on [Dispatchers.IO]; [LauncherApps.Callback]
 * changes from the system reload it (see [AppRepository.startObserving]).
 */
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val appRepository = AppRepository(application)

    val settings: StateFlow<LauncherSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherSettings(),
    )

    val allApps: StateFlow<List<AppEntry>> = appRepository.apps

    private val _screen = MutableStateFlow(LauncherScreen.Home)
    val screen: StateFlow<LauncherScreen> = _screen.asStateFlow()

    /** Type-to-search query; cleared whenever the home screen is shown again. */
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Keyboard selection index into the (already filtered) app list. */
    private val _selectedIndex = MutableStateFlow(0)
    val selectedIndex: StateFlow<Int> = _selectedIndex.asStateFlow()

    /**
     * Wall-clock reading for the built-in clock/date widget. Advanced by
     * [Intent.ACTION_TIME_TICK] (one tick per minute), by a manual time or
     * time-zone change, and on resume, so the widget never needs its own timer.
     */
    private val _now = MutableStateFlow(LocalDateTime.now())
    val now: StateFlow<LocalDateTime> = _now.asStateFlow()

    /** Battery level in percent, or -1 until the sticky broadcast is read. */
    private val _batteryPercent = MutableStateFlow(-1)
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Registered only for TIME_TICK / TIME_CHANGED / TIMEZONE_CHANGED:
            // every one of them can make the shown clock or date stale.
            _now.value = LocalDateTime.now()
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) _batteryPercent.value = level * 100 / scale
        }
    }

    init {
        appRepository.startObserving()
        val context = getApplication<Application>().applicationContext
        // ACTION_TIME_TICK is only deliverable to runtime receivers (a manifest
        // receiver would never see it), so it is registered for the ViewModel's
        // lifetime. BATTERY_CHANGED is sticky: registering also reports the
        // current level straight away.
        ContextCompat.registerReceiver(
            context,
            timeTickReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onCleared() {
        val context = getApplication<Application>().applicationContext
        runCatching { context.unregisterReceiver(timeTickReceiver) }
        runCatching { context.unregisterReceiver(batteryReceiver) }
        appRepository.stopObserving()
        super.onCleared()
    }

    fun reloadApps() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { appRepository.refreshApps() }
        }
    }

    /** Re-reads the wall clock after a pause so a stale time is never shown. */
    fun refreshClock() {
        _now.value = LocalDateTime.now()
    }

    fun goHome() {
        _searchQuery.value = ""
        _selectedIndex.value = 0
        _screen.value = LauncherScreen.Home
    }

    /** Opens the app list, optionally with a type-to-search query already typed. */
    fun openAppList(initialQuery: String = "") {
        _searchQuery.value = initialQuery
        _selectedIndex.value = 0
        _screen.value = LauncherScreen.AppList
    }

    fun openSettings() {
        _screen.value = LauncherScreen.Settings
    }

    /** Replaces the query; the selection restarts at the top of the results. */
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        _selectedIndex.value = 0
    }

    /** Clamps [index] into `0 until itemCount` (used by PgUp/PgDn/Home/End). */
    fun selectIndex(index: Int, itemCount: Int) {
        _selectedIndex.value = KeyboardNavigation.clampIndex(index, itemCount)
    }

    /** Moves the selection by [delta] rows with wrap-around (used by ↑/↓). */
    fun moveSelection(delta: Int, itemCount: Int) {
        _selectedIndex.value =
            KeyboardNavigation.moveSelection(_selectedIndex.value, delta, itemCount)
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

    /** Launches [entry] without transition animations via the shared [AppRepository]. */
    fun launchApp(entry: AppEntry): Boolean = appRepository.launchApp(entry)

    /** Opens the system App Info screen for [entry] via the shared [AppRepository]. */
    fun openAppDetails(entry: AppEntry): Boolean = appRepository.openAppDetails(entry)
}
