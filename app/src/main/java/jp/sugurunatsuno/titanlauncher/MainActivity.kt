package jp.sugurunatsuno.titanlauncher

import android.app.WallpaperManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import jp.sugurunatsuno.titanlauncher.ui.LauncherApp
import jp.sugurunatsuno.titanlauncher.ui.LauncherViewModel

/**
 * HOME activity (CATEGORY_HOME in the manifest). The window is
 * wallpaper-transparent (see res/values/themes.xml) and asks the wallpaper
 * service to keep the centre of the wallpaper fixed.
 *
 * Pressing Home while this task exists delivers a new intent, which resets
 * the UI to the top screen.
 */
class MainActivity : ComponentActivity() {

    private var launcherViewModel: LauncherViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = ViewModelProvider(this)[LauncherViewModel::class.java]
        launcherViewModel = viewModel
        fixWallpaperOffsets()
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
        launcherViewModel?.goTop()
    }

    override fun onResume() {
        super.onResume()
        fixWallpaperOffsets()
        // Refresh in case LauncherApps.Callback missed a change while paused.
        launcherViewModel?.reloadApps()
    }

    /**
     * Pins the wallpaper to its centre (0.5, 0.5) so text layout does not
     * shift the picture. Live wallpapers may ignore/reject offsets; that is
     * fine — failure here must never break the home screen.
     */
    private fun fixWallpaperOffsets() {
        try {
            val wallpaperManager = getSystemService(WallpaperManager::class.java) ?: return
            val token = window.decorView.windowToken ?: return
            wallpaperManager.setWallpaperOffsets(token, 0.5f, 0.5f)
        } catch (e: Exception) {
            // Best-effort only (see KDoc).
        }
    }
}
