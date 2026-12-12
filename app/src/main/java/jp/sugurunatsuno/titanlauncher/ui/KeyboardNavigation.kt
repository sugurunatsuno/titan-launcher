package jp.sugurunatsuno.titanlauncher.ui

/**
 * Pure keyboard rules shared by the home and app-list screens. Kept free of
 * Android/Compose types so wrap/clamp and single-match behaviour can be unit
 * tested on the JVM (see KeyboardNavigationTest).
 */
object KeyboardNavigation {

    /**
     * Home type-to-search fires for ASCII letters and digits only (SPEC:
     * 英数字). Symbols and controls stay available once the list is open.
     */
    fun isTypeToSearchChar(codePoint: Int): Boolean =
        codePoint in 'a'.code..'z'.code ||
            codePoint in 'A'.code..'Z'.code ||
            codePoint in '0'.code..'9'.code

    /**
     * Whether a home-screen key-down should open the app list with its
     * character as the query. Ctrl/Alt/Meta combinations are shortcuts, not a
     * search prefix, so they never trigger type-to-search; Shift stays allowed
     * because Shift+letter is how uppercase queries are typed.
     */
    fun isTypeToSearchTrigger(
        enabled: Boolean,
        hasCommandModifier: Boolean,
        codePoint: Int,
    ): Boolean = enabled && !hasCommandModifier && isTypeToSearchChar(codePoint)

    /**
     * Resolves the initial search character for a home-screen key-down.
     *
     * Prefers [unicodeCodePoint] when it is an ASCII letter or digit, and
     * falls back to [fallbackChar] (derived from the physical keycode such as
     * `KEYCODE_A`..`KEYCODE_Z`) when the device keymap/IME state reports 0 or a
     * non-ASCII code point.
     */
    fun resolveTypeToSearchChar(
        enabled: Boolean,
        hasCommandModifier: Boolean,
        unicodeCodePoint: Int,
        fallbackChar: Char? = null,
    ): Char? {
        if (!enabled || hasCommandModifier) return null
        if (isTypeToSearchChar(unicodeCodePoint)) return unicodeCodePoint.toChar()
        if (fallbackChar != null && isTypeToSearchChar(fallbackChar.code)) return fallbackChar
        return null
    }

    /**
     * True when a key should append its character to the query while the query
     * field is unfocused. Letters typed with Ctrl/Alt/Meta are shortcuts
     * (e.g. Ctrl+A), not text.
     */
    fun isQueryChar(
        codePoint: Int,
        ctrlPressed: Boolean,
        altPressed: Boolean,
        metaPressed: Boolean,
    ): Boolean =
        codePoint > 0 &&
            !Character.isISOControl(codePoint) &&
            !ctrlPressed &&
            !altPressed &&
            !metaPressed

    /**
     * True when Enter should launch the selection. While the IME is still
     * composing, Enter confirms the conversion instead.
     */
    fun enterLaunchesApp(imeComposing: Boolean): Boolean = !imeComposing

    /** Clamps [index] into `0 until itemCount`; an empty list yields 0. */
    fun clampIndex(index: Int, itemCount: Int): Int =
        index.coerceIn(0, (itemCount - 1).coerceAtLeast(0))

    /** Moves by [delta] rows with wrap-around; an empty list yields 0. */
    fun moveSelection(current: Int, delta: Int, itemCount: Int): Int {
        if (itemCount <= 0) return 0
        val wrapped = (clampIndex(current, itemCount) + delta % itemCount) % itemCount
        return if (wrapped < 0) wrapped + itemCount else wrapped
    }

    /**
     * Value the auto-launch guard should hold after seeing [matchCount] matches.
     * Anything other than a single match clears the guard, so narrowing back to
     * one app (e.g. typing a further character and backspacing) launches again
     * instead of being suppressed by the query that already launched.
     */
    fun nextAutoLaunchedQuery(lastAutoLaunchedQuery: String?, matchCount: Int): String? =
        if (matchCount == 1) lastAutoLaunchedQuery else null

    /**
     * True when a narrowed search should launch its only match immediately.
     * [lastAutoLaunchedQuery] prevents re-launching the same query (e.g. after
     * returning from the launched app).
     */
    fun shouldAutoLaunch(
        autoLaunchSingleMatch: Boolean,
        typeToSearch: Boolean,
        query: String,
        matchCount: Int,
        lastAutoLaunchedQuery: String?,
    ): Boolean =
        autoLaunchSingleMatch &&
            typeToSearch &&
            query.isNotBlank() &&
            matchCount == 1 &&
            query != lastAutoLaunchedQuery
}
