package jp.sugurunatsuno.titanlauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import jp.sugurunatsuno.titanlauncher.data.TextColorMode

/**
 * Foreground colour derived from the text-colour setting: white text for
 * dark wallpapers, black text for light ones.
 */
fun LauncherSettings.foregroundColor(): Color =
    if (textColorMode == TextColorMode.WHITE) Color.White else Color.Black

/**
 * Drop shadow behind wallpaper text. Black shadow under white text (and a
 * soft white glow under black text); strength 0..100% sets both the alpha
 * and the blur radius.
 */
fun LauncherSettings.textShadow(): Shadow {
    val strength = (shadowStrengthPercent.coerceIn(0, 100)) / 100f
    if (strength <= 0f) return Shadow(color = Color.Transparent)
    val base = if (textColorMode == TextColorMode.WHITE) Color.Black else Color.White
    return Shadow(
        color = base.copy(alpha = 0.85f * strength),
        offset = Offset(1.5f, 1.5f),
        blurRadius = 10f * strength,
    )
}

/** Solid panel colour for the settings screen, matched to the text mode. */
fun LauncherSettings.panelColor(): Color =
    if (textColorMode == TextColorMode.WHITE) {
        Color(0xFF14181D).copy(alpha = 0.94f)
    } else {
        Color(0xFFF4F4F2).copy(alpha = 0.96f)
    }
