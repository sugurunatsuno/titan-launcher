package jp.sugurunatsuno.titanlauncher.data

/** Where the built-in widget block (clock/date/battery) is placed on the top screen. */
enum class WidgetPosition {
    TOP_LEFT,
    TOP_CENTER,
    BOTTOM,
}

/** Foreground text colour on the wallpaper. */
enum class TextColorMode {
    WHITE,
    BLACK,
}

/**
 * Every persisted user preference (SPEC Phase 2). Defaults are chosen for the
 * Titan 2 Elite's compact screen: white text (dark shadow) over the wallpaper.
 */
data class LauncherSettings(
    // Built-in widgets
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showBattery: Boolean = true,
    val widgetPosition: WidgetPosition = WidgetPosition.TOP_CENTER,
    val widgetClockTextSizeSp: Float = 42f,
    val widgetVerticalPaddingDp: Int = 8,

    // Pinned apps (ordered entry keys, see AppEntry.key)
    val pinnedApps: List<String> = emptyList(),
    val pinnedTextSizeSp: Float = 18f,
    val pinnedRowSpacingDp: Int = 6,

    // App list
    val hiddenApps: Set<String> = emptySet(),
    val showAppIcons: Boolean = true,
    val scrimOpacityPercent: Int = 70,

    // Appearance
    val textColorMode: TextColorMode = TextColorMode.WHITE,
    val shadowStrengthPercent: Int = 60,

    // Behaviour
    val typeToSearch: Boolean = true,
    val autoLaunchSingleMatch: Boolean = false,
    val showAppsButton: Boolean = true,
)
