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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.sugurunatsuno.titanlauncher.data.AppLauncher
import jp.sugurunatsuno.titanlauncher.data.AppSearch
import jp.sugurunatsuno.titanlauncher.data.TextColorMode

/**
 * Root composable: swaps between the top screen, the app list and settings
 * with no navigation animations (SPEC: ノーアニメーション). The system Back
 * key (◁) returns to the top screen from either sub-screen.
 */
@Composable
fun LauncherApp(viewModel: LauncherViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val initialQuery by viewModel.appListInitialQuery.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Status/navigation bar icon tint follows the text colour: dark icons on
    // light wallpapers (black text mode), light icons otherwise.
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(settings.textColorMode) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val lightBars = settings.textColorMode == TextColorMode.BLACK
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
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
        BackHandler(enabled = screen != LauncherScreen.TOP) {
            viewModel.goTop()
        }

        when (screen) {
            LauncherScreen.TOP -> TopScreen(
                settings = settings,
                pinnedApps = pinnedApps,
                onOpenAppList = { viewModel.openAppList(it) },
                onOpenSettings = { viewModel.openSettings() },
                onLaunchApp = { entry -> AppLauncher.launch(context, entry) },
            )

            LauncherScreen.APP_LIST -> AppListScreen(
                settings = settings,
                allApps = allApps,
                initialQuery = initialQuery,
                onClose = { viewModel.goTop() },
                onOpenSettings = { viewModel.openSettings() },
                onLaunchApp = { entry ->
                    AppLauncher.launch(context, entry)
                    viewModel.goTop()
                },
                onTogglePin = { entry -> viewModel.togglePinned(entry) },
            )

            LauncherScreen.SETTINGS -> SettingsScreen(
                viewModel = viewModel,
                settings = settings,
                allApps = allApps,
                onClose = { viewModel.goTop() },
                onOpenAppList = { viewModel.openAppList("") },
            )
        }
    }
}
