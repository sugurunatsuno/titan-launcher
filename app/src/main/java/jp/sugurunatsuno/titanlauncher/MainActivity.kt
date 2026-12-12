package jp.sugurunatsuno.titanlauncher

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import jp.sugurunatsuno.titanlauncher.ui.KeyboardNavigation
import jp.sugurunatsuno.titanlauncher.ui.LauncherApp
import jp.sugurunatsuno.titanlauncher.ui.LauncherScreen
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
    private val consumedHomeKeyCodes = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The Compose screens pad their content with Modifier.systemBarsPadding()
        // and paint the dim / panel background on their outer Box, so the window
        // has to draw behind the system bars. decorFitsSystemWindows defaults to
        // true on Android 12+, which would leave the status / navigation bar
        // strips unpainted.
        WindowCompat.setDecorFitsSystemWindows(window, false)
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
        consumedHomeKeyCodes.clear()
        launcherViewModel?.goHome()
    }

    /**
     * Activity-level keyboard hook for physical keyboards.
     *
     * Intercepts home-screen navigation and type-to-search keys in
     * [dispatchKeyEvent] before Compose touch-mode / focus routing can drop
     * them. Every consumed key-down is paired with its key-up (even after the
     * screen switches to [LauncherScreen.AppList]) so the initial character is
     * never duplicated into the search field.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (event.action == KeyEvent.ACTION_UP && consumedHomeKeyCodes.remove(keyCode)) {
            return true
        }
        val viewModel = launcherViewModel
        if (viewModel != null &&
            viewModel.screen.value == LauncherScreen.Home &&
            event.action == KeyEvent.ACTION_DOWN
        ) {
            if (keyCode in consumedHomeKeyCodes) return true
            when (keyCode) {
                KeyEvent.KEYCODE_ESCAPE -> {
                    consumedHomeKeyCodes += keyCode
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_PAGE_DOWN,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    consumedHomeKeyCodes += keyCode
                    viewModel.openAppList("")
                    return true
                }
                else -> {
                    val hasCommandModifier =
                        event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
                    val ch = KeyboardNavigation.resolveTypeToSearchChar(
                        enabled = viewModel.settings.value.typeToSearch,
                        hasCommandModifier = hasCommandModifier,
                        unicodeCodePoint = event.getUnicodeChar(event.metaState),
                        fallbackChar = keyCodeToAsciiChar(keyCode, event.isShiftPressed),
                    )
                    if (ch != null) {
                        consumedHomeKeyCodes += keyCode
                        viewModel.openAppList(ch.toString())
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Esc fallback for sub-screens when no Compose popup or focusable handled
     * it first.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val viewModel = launcherViewModel
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (viewModel != null && viewModel.screen.value != LauncherScreen.Home) {
                viewModel.goHome()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        consumedHomeKeyCodes.clear()
        super.onPause()
    }

    private fun keyCodeToAsciiChar(keyCode: Int, shifted: Boolean): Char? = when (keyCode) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
            val base = if (shifted) 'A' else 'a'
            (base.code + (keyCode - KeyEvent.KEYCODE_A)).toChar()
        }
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
            if (shifted) null else ('0'.code + (keyCode - KeyEvent.KEYCODE_0)).toChar()
        }
        else -> null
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

    /**
     * `onCreate()` / `onResume()` can run before the window is attached, when
     * `decorView.windowToken` is still null and `pinWallpaperToCentre` returns
     * early. The token is guaranteed once the window gains focus, so retry the
     * centre pin there to cover the cold start.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            pinWallpaperToCentre(window.decorView)
            if (launcherViewModel?.settings?.value?.hideStatusBar == true) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    }
}
