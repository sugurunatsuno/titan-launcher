package jp.sugurunatsuno.titanlauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import jp.sugurunatsuno.titanlauncher.data.WidgetPosition
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Japanese date form (12月10日 (木)); other locales use the medium "MMM d (EEE)". */
internal fun datePattern(locale: Locale): String =
    if (locale.language == "ja") "M月d日 (EEE)" else "MMM d (EEE)"

/**
 * The built-in widget block (SPEC Phase 2): clock, date and battery, stacked in
 * that order and each individually switchable.
 *
 * Shared by the home screen and the settings preview so a settings change can
 * never look different from the real thing. Visibility, clock font size and the
 * vertical padding come straight from [settings], which is why the preview
 * passes a temporary copy.
 */
@Composable
internal fun BuiltInWidget(
    settings: LauncherSettings,
    now: LocalDateTime,
    batteryPercent: Int,
    foreground: Color,
    shadow: Shadow,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val clockFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("HH:mm", locale)
    }
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofPattern(datePattern(locale), locale)
    }
    val clockSize = settings.widgetClockTextSizeSp
    val horizontalAlignment = if (settings.widgetPosition == WidgetPosition.TOP_CENTER) {
        Alignment.CenterHorizontally
    } else {
        Alignment.Start
    }

    Column(
        horizontalAlignment = horizontalAlignment,
        modifier = modifier.padding(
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
