package jp.sugurunatsuno.titanlauncher.ui

import android.app.WallpaperManager
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import jp.sugurunatsuno.titanlauncher.data.WidgetPosition
import java.time.LocalDateTime

/** Vertical drag distance (upwards) that counts as an "open the app list" swipe. */
private val SwipeUpThreshold = 48.dp

/**
 * Minimal home screen (SPEC Phase 1): the wallpaper is the centrepiece, only
 * the built-in widgets, the pinned apps and the Apps trigger are drawn on top.
 *
 * - The root is [Color.Transparent] so the system wallpaper (live wallpapers
 *   included) stays visible, and the wallpaper offsets are pinned to the centre
 *   on every entry to this screen.
 * - Long-pressing empty space opens the settings screen.
 * - Swiping up, tapping the Apps button, pressing ↑/↓/Enter, or typing an
 *   alphanumeric character opens the app list (instantly, no animation).
 *   Ctrl/Alt/Meta combinations are shortcuts and never start a search.
 * - Key-downs this screen consumes are matched by their key-up, so no stray
 *   key-up reaches the app list or the system.
 *
 * @param now wall clock owned by [LauncherViewModel] (ACTION_TIME_TICK).
 * @param batteryPercent battery level, -1 while unknown.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    settings: LauncherSettings,
    pinnedApps: List<AppEntry>,
    now: LocalDateTime,
    batteryPercent: Int,
    onOpenAppList: (initialQuery: String) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
) {
    val foreground = settings.foregroundColor()
    val shadow = settings.textShadow()
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val swipeUpThresholdPx = with(LocalDensity.current) { SwipeUpThreshold.toPx() }

    // Keys whose key-down this screen consumed. Their key-up is consumed too,
    // otherwise a lone key-up (Esc, an arrow, the character that opened the app
    // list) reaches the app list or the system and repeats the action.
    val consumedKeyDowns = remember { mutableSetOf<Key>() }
    val windowInfo = LocalWindowInfo.current

    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) focusRequester.requestFocus()
    }

    // Wallpaper is shown through the window (windowShowWallpaper="true"); keep
    // it centred so the layout above never scrolls the picture. Also dismiss
    // any lingering IME session from the app list so the IME does not intercept
    // hardware keys on Home.
    LaunchedEffect(view) {
        pinWallpaperToCentre(view)
        dismissIme(view)
    }

    fun onHomeKeyDown(event: KeyEvent): Boolean = when (event.key) {
        Key.DirectionDown, Key.DirectionUp, Key.PageDown,
        Key.Enter, Key.NumPadEnter -> {
            onOpenAppList("")
            true
        }
        Key.Escape -> true // Already on the home screen; swallow.
        else -> {
            val hasCommandModifier =
                event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
            if (KeyboardNavigation.isTypeToSearchTrigger(
                    enabled = settings.typeToSearch,
                    hasCommandModifier = hasCommandModifier,
                    codePoint = event.utf16CodePoint,
                )
            ) {
                onOpenAppList(event.utf16CodePoint.toChar().toString())
                true
            } else {
                false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .onPreviewKeyEvent { event ->
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (onHomeKeyDown(event)) {
                            consumedKeyDowns += event.key
                            true
                        } else {
                            false
                        }
                    }
                    KeyEventType.KeyUp -> consumedKeyDowns.remove(event.key)
                    else -> false
                }
            }
            .focusRequester(focusRequester)
            .focusable()
            .pointerInput(swipeUpThresholdPx) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragCancel = { dragged = 0f },
                    onDragEnd = {
                        if (dragged <= -swipeUpThresholdPx) onOpenAppList("")
                        dragged = 0f
                    },
                ) { change, dragAmount ->
                    change.consume()
                    dragged += dragAmount
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onOpenSettings,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp),
        ) {
            val widget: @Composable () -> Unit = {
                BuiltInWidget(
                    settings = settings,
                    now = now,
                    batteryPercent = batteryPercent,
                    foreground = foreground,
                    shadow = shadow,
                )
            }

            if (settings.widgetPosition == WidgetPosition.BOTTOM_START) {
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { widget() }
            } else {
                val alignment = if (settings.widgetPosition == WidgetPosition.TOP_START) {
                    Alignment.Start
                } else {
                    Alignment.CenterHorizontally
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .align(alignment),
                    contentAlignment = if (alignment == Alignment.Start) {
                        Alignment.CenterStart
                    } else {
                        Alignment.Center
                    },
                ) { widget() }
                // Keep the centre of the screen empty: wallpaper first.
                Spacer(Modifier.weight(1f))
            }

            if (pinnedApps.isNotEmpty()) {
                // Bounded but shrink-to-fit: a long list (or a large pinned font)
                // scrolls here instead of pushing the Apps button off screen.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(settings.pinnedRowSpacingDp.dp),
                ) {
                    pinnedApps.forEach { entry ->
                        Text(
                            text = entry.label,
                            fontSize = settings.pinnedTextSizeSp.sp,
                            color = foreground,
                            style = TextStyle(shadow = shadow),
                            maxLines = 1,
                            modifier = Modifier
                                .clickable { onLaunchApp(entry) }
                                .padding(horizontal = 8.dp),
                        )
                    }
                }
            }

            if (settings.showAppsButton) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "Apps ›",
                        fontSize = 16.sp,
                        color = foreground.copy(alpha = 0.85f),
                        style = TextStyle(shadow = shadow),
                        modifier = Modifier
                            .clickable { onOpenAppList("") }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Pins the wallpaper to its centre (0.5, 0.5) — SPEC Phase 1. Live wallpapers
 * may ignore or reject offsets; failure here must never break the home screen.
 */
fun pinWallpaperToCentre(view: View) {
    try {
        val wallpaperManager =
            view.context.getSystemService(WallpaperManager::class.java) ?: return
        val token = view.windowToken ?: return
        wallpaperManager.setWallpaperOffsets(token, 0.5f, 0.5f)
    } catch (e: Exception) {
        // Best-effort only (see KDoc).
    }
}

private fun dismissIme(view: View) {
    try {
        val imm = view.context.getSystemService(InputMethodManager::class.java) ?: return
        val token = view.windowToken ?: return
        imm.hideSoftInputFromWindow(token, 0)
    } catch (e: Exception) {
        // Best-effort only.
    }
}
