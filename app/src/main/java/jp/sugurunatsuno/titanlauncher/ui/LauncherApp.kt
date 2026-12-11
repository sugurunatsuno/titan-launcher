package jp.sugurunatsuno.titanlauncher.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.sugurunatsuno.titanlauncher.data.AppSearch
import jp.sugurunatsuno.titanlauncher.data.TextColorMode

/**
 * Root composable: swaps between the home screen, the app list and settings
 * with no navigation animations (SPEC: ノーアニメーション). The plain
 * `when (screen)` branch is the whole transition: each screen is composed
 * directly, never wrapped in an animation. The system Back key (◁) is
 * swallowed on the home screen and returns home (clearing the search query)
 * from either sub-screen.
 */
@Composable
fun LauncherApp(viewModel: LauncherViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedIndex by viewModel.selectedIndex.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    val batteryPercent by viewModel.batteryPercent.collectAsStateWithLifecycle()

    // Status/navigation bar icon tint follows the text colour, and the status
    // bar itself is hidden in immersive mode (default on) so the wallpaper and
    // built-in clock/battery stay uncluttered.
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(settings.textColorMode, settings.hideStatusBar) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val lightBars = settings.textColorMode == TextColorMode.BLACK
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.hideStatusBar) {
                    hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    }

    val pinnedApps = remember(allApps, settings.pinnedApps) {
        AppSearch.resolvePinned(allApps, settings.pinnedApps)
    }

    MaterialTheme(
        colorScheme = if (settings.textColorMode == TextColorMode.WHITE) {
            darkColorScheme()
        } else {
            lightColorScheme()
        },
    ) {
        // Back (◁) on Home is swallowed; on sub-screens it clears the query and
        // returns home immediately, same as Esc.
        BackHandler {
            if (screen != LauncherScreen.Home) viewModel.goHome()
        }

        when (screen) {
            LauncherScreen.Home -> HomeScreen(
                settings = settings,
                pinnedApps = pinnedApps,
                now = now,
                batteryPercent = batteryPercent,
                onOpenAppList = { initialQuery -> viewModel.openAppList(initialQuery) },
                onOpenSettings = { viewModel.openSettings() },
                onLaunchApp = { entry -> viewModel.launchApp(entry) },
            )

            LauncherScreen.AppList -> AppListScreen(
                settings = settings,
                allApps = allApps,
                query = query,
                selectedIndex = selectedIndex,
                onQueryChange = { viewModel.setSearchQuery(it) },
                onSelectIndex = { index, itemCount -> viewModel.selectIndex(index, itemCount) },
                onMoveSelection = { delta, itemCount ->
                    viewModel.moveSelection(delta, itemCount)
                },
                onClose = { viewModel.goHome() },
                onOpenSettings = { viewModel.openSettings() },
                onLaunchApp = { entry ->
                    // Stay on the list when the launch fails so the user can retry.
                    if (viewModel.launchApp(entry)) viewModel.goHome()
                },
                onTogglePin = { entry -> viewModel.togglePinned(entry) },
                onHideApp = { entry -> viewModel.toggleHidden(entry) },
                onShowAppInfo = { entry -> viewModel.openAppDetails(entry) },
            )

            LauncherScreen.Settings -> SettingsScreen(
                viewModel = viewModel,
                settings = settings,
                allApps = allApps,
                now = now,
                batteryPercent = batteryPercent,
                onClose = { viewModel.goHome() },
                onOpenAppList = { viewModel.openAppList("") },
            )
        }
    }
}
