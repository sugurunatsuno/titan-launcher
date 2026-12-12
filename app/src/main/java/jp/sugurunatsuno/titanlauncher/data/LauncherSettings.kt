package jp.sugurunatsuno.titanlauncher.data

/** Where the built-in widget block (clock/date/battery) is placed on the top screen. */
enum class WidgetPosition {
    TOP_START,
    TOP_CENTER,
    BOTTOM_START,
}

/** Foreground text colour on the wallpaper. */
enum class TextColorMode {
    WHITE,
    BLACK,
}

/**
 * Encoder for the ordered pinned-app list, which DataStore keeps as one
 * string because a `stringSet` would lose the user-defined order.
 *
 * [AppEntry.key] is `&lt;userSerial&gt;|&lt;package&gt;/&lt;class&gt;`, so it never
 * contains a comma and cannot collide with [SEPARATOR].
 */
object PinnedAppsCodec {

    const val SEPARATOR = ","

    fun encode(keys: List<String>): String =
        keys.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SEPARATOR)

    fun decode(raw: String?): List<String> =
        raw?.split(SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            .orEmpty()
}

/**
 * Every persisted user preference (SPEC Phase 2). Defaults are chosen for the
 * Titan 2 Elite's compact screen: white text with a medium shadow over the
 * wallpaper, clock/date/battery centred at the top, a 78% app-list scrim.
 */
data class LauncherSettings(
    // Built-in widgets
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showBattery: Boolean = true,
    val widgetPosition: WidgetPosition = WidgetPosition.TOP_CENTER,
    val widgetClockTextSizeSp: Float = 42f,
    val widgetVerticalPaddingDp: Int = 8,

    // Pinned apps (ordered AppEntry.key values)
    val pinnedApps: List<String> = emptyList(),
    val pinnedTextSizeSp: Float = 18f,
    val pinnedRowSpacingDp: Int = 6,

    // App list
    val hiddenApps: Set<String> = emptySet(),
    val showAppIcons: Boolean = true,
    val scrimAlpha: Float = 0.78f,
    val appListTextSizeSp: Float = 19f,
    val appListRowPaddingDp: Int = 12,

    // Appearance
    val textColorMode: TextColorMode = TextColorMode.WHITE,
    val shadowStrength: Float = 0.6f,
    val hideStatusBar: Boolean = true,

    // Behaviour
    val typeToSearch: Boolean = true,
    val autoLaunchSingleMatch: Boolean = false,
    val showAppsButton: Boolean = true,
) {

    /** Appends [key] to the end of the pinned order, or removes it when already pinned. */
    fun togglePinned(key: String): LauncherSettings =
        copy(pinnedApps = if (key in pinnedApps) pinnedApps - key else pinnedApps + key)

    /**
     * Swaps [key] with its neighbour in the pinned order ([direction] -1 = up,
     * +1 = down). Unknown keys and moves past either end return `this`.
     */
    fun movePinned(key: String, direction: Int): LauncherSettings {
        val index = pinnedApps.indexOf(key)
        val target = index + direction
        if (index < 0 || direction == 0 || target !in pinnedApps.indices) return this
        val reordered = pinnedApps.toMutableList().apply {
            removeAt(index)
            add(target, key)
        }
        return copy(pinnedApps = reordered)
    }

    /** Adds [key] to the hidden set, or removes it when already hidden. */
    fun toggleHidden(key: String): LauncherSettings =
        copy(hiddenApps = if (key in hiddenApps) hiddenApps - key else hiddenApps + key)

    /**
     * Range-clamps the persisted values so a corrupt or out-of-range write can
     * never break layout. Fractions are documented as 0..1 in SPEC Phase 2.
     */
    fun sanitized(): LauncherSettings = copy(
        scrimAlpha = scrimAlpha.coerceIn(0f, 1f),
        shadowStrength = shadowStrength.coerceIn(0f, 1f),
        widgetClockTextSizeSp = widgetClockTextSizeSp.coerceIn(24f, 72f),
        widgetVerticalPaddingDp = widgetVerticalPaddingDp.coerceIn(0, 96),
        pinnedTextSizeSp = pinnedTextSizeSp.coerceIn(10f, 32f),
        pinnedRowSpacingDp = pinnedRowSpacingDp.coerceIn(0, 16),
        appListTextSizeSp = appListTextSizeSp.coerceIn(14f, 28f),
        appListRowPaddingDp = appListRowPaddingDp.coerceIn(4, 24),
        pinnedApps = pinnedApps.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        hiddenApps = hiddenApps.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
    )
}
