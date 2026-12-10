package jp.sugurunatsuno.titanlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import jp.sugurunatsuno.titanlauncher.ui.HomeScreen
import jp.sugurunatsuno.titanlauncher.ui.LauncherApp
import jp.sugurunatsuno.titanlauncher.ui.LauncherViewModel
import jp.sugurunatsuno.titanlauncher.ui.pinWallpaperToCentre

/**
 * HOME activity (CATEGORY_HOME in the manifest). The window is
 * wallpaper-transparent (see res/values/themes.xml); the home screen keeps the
 * wallpaper pinned to its centre with
 * `WallpaperManager.setWallpaperOffsets(windowToken, 0.5f, 0.5f)`.
 *
 * Pressing Home while this task exists delivers a new intent, which resets
 * the UI to the home screen.
 */
class MainActivity : ComponentActivity() {

    private var launcherViewModel: LauncherViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = ViewModelProvider(this)[LauncherViewModel::class.java]
        launcherViewModel = viewModel
        pinWallpaperToCentre(window.decorView)
        setContent {
            // Transparent root surface: the system wallpaper (live wallpapers
            // included) stays visible behind all launcher content.
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Transparent,
            ) {
                LauncherApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launcherViewModel?.goHome()
    }

    override fun onResume() {
        super.onResume()
        pinWallpaperToCentre(window.decorView)
        // Refresh in case LauncherApps.Callback missed a change while paused,
        // and re-read the clock (ACTION_TIME_TICK only ticks while running).
        launcherViewModel?.apply {
            refreshClock()
            reloadApps()
        }
    }
}
