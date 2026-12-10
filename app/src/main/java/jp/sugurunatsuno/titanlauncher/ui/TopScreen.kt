package jp.sugurunatsuno.titanlauncher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import jp.sugurunatsuno.titanlauncher.data.WidgetPosition
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Minimal top screen (SPEC Phase 1): the wallpaper is the centrepiece, only
 * the built-in widgets, pinned apps and the Apps trigger are drawn.
 *
 * - Long-pressing empty space opens the settings screen.
 * - Any printable physical-key press opens the app list with that character
 *   already typed in (type-to-search); ↓/Enter open it empty.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopScreen(
    settings: LauncherSettings,
    pinnedApps: List<AppEntry>,
    onOpenAppList: (initialQuery: String) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
) {
    val foreground = settings.foregroundColor()
    val shadow = settings.textShadow()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1_000)
        }
    }

    val batteryPercent = rememberBatteryPercent()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown, Key.PageDown, Key.Enter, Key.NumPadEnter -> {
                        onOpenAppList("")
                        true
                    }
                    Key.Escape -> true // Already on top; swallow.
                    else -> {
                        if (!settings.typeToSearch) return@onPreviewKeyEvent false
                        val ch = event.utf16CodePoint
                        if (ch > 0 && !Character.isISOControl(ch)) {
                            onOpenAppList(ch.toChar().toString())
                            true
                        } else {
                            false
                        }
                    }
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
                .padding(horizontal = 20.dp),
        ) {
            val widget: @Composable () -> Unit = {
                WidgetBlock(
                    settings = settings,
                    now = now,
                    batteryPercent = batteryPercent,
                    foreground = foreground,
                    shadow = shadow,
                )
            }

            if (settings.widgetPosition == WidgetPosition.BOTTOM_START) {
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { widget() }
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    pinnedApps.forEach { entry ->
                        Text(
                            text = entry.label,
                            fontSize = settings.pinnedTextSizeSp.sp,
                            color = foreground,
                            style = TextStyle(shadow = shadow),
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onLaunchApp(entry) }
                                .padding(vertical = (settings.pinnedRowSpacingDp / 2).dp),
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

@Composable
private fun WidgetBlock(
    settings: LauncherSettings,
    now: LocalDateTime,
    batteryPercent: Int,
    foreground: Color,
    shadow: Shadow,
) {
    val locale = Locale.getDefault()
    val clockFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("HH:mm", locale)
    }
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("MMM d (EEE)", locale)
    }
    val clockSize = settings.widgetClockTextSizeSp

    Column(
        modifier = Modifier.padding(
            top = settings.widgetVerticalPaddingDp.dp,
            bottom = settings.widgetVerticalPaddingDp.dp,
        ),
    ) {
        if (settings.showClock) {
            Text(
                text = clockFormatter.format(now),
                fontSize = clockSize.sp,
                fontWeight = FontWeight.Light,
                color = foreground,
                style = TextStyle(shadow = shadow),
            )
        }
        if (settings.showDate) {
            Text(
                text = dateFormatter.format(now),
                fontSize = (clockSize * 0.42f).coerceAtLeast(12f).sp,
                color = foreground,
                style = TextStyle(shadow = shadow),
            )
        }
        if (settings.showBattery && batteryPercent >= 0) {
            Text(
                text = "バッテリー $batteryPercent%",
                fontSize = (clockSize * 0.36f).coerceAtLeast(11f).sp,
                color = foreground.copy(alpha = 0.9f),
                style = TextStyle(shadow = shadow),
            )
        }
    }
}

/** Battery level in percent (or -1 until the sticky broadcast is read). */
@Composable
private fun rememberBatteryPercent(): Int {
    val context = LocalContext.current
    var percent by remember { mutableIntStateOf(-1) }

    DisposableEffect(context) {
        fun read(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) percent = level * 100 / scale
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = read(intent)
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        read(context.registerReceiver(null, filter)) // sticky current value
        context.registerReceiver(receiver, filter)
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (e: IllegalArgumentException) {
                // Already unregistered; ignore.
            }
        }
    }
    return percent
}
