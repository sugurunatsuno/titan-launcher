package jp.sugurunatsuno.titanlauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsTest {

    private val phone = AppEntry("電話", "com.example.dialer", "DialerActivity", 0).key
    private val mail = AppEntry("Gmail", "com.google.android.gm", "ComposeActivity", 0).key
    private val maps = AppEntry("Google Maps", "com.google.android.apps.maps", "MapsActivity", 0).key
    private val calc = AppEntry("Calculator", "com.android.calculator2", "Calculator", 0).key

    // ---- Defaults (SPEC Phase 2) ----

    @Test
    fun builtInWidgetDefaults() {
        val defaults = LauncherSettings()
        assertTrue(defaults.showClock)
        assertTrue(defaults.showDate)
        assertTrue(defaults.showBattery)
        assertEquals(WidgetPosition.TOP_CENTER, defaults.widgetPosition)
        assertEquals(42f, defaults.widgetClockTextSizeSp, 0f)
        assertEquals(8, defaults.widgetVerticalPaddingDp)
    }

    @Test
    fun pinnedAppDefaults() {
        val defaults = LauncherSettings()
        assertEquals(emptyList<String>(), defaults.pinnedApps)
        assertEquals(18f, defaults.pinnedTextSizeSp, 0f)
        assertEquals(6, defaults.pinnedRowSpacingDp)
    }

    @Test
    fun appListDefaults() {
        val defaults = LauncherSettings()
        assertEquals(emptySet<String>(), defaults.hiddenApps)
        assertTrue(defaults.showAppIcons)
        assertEquals(0.78f, defaults.scrimAlpha, 0f)
        assertEquals(19f, defaults.appListTextSizeSp, 0f)
        assertEquals(12, defaults.appListRowPaddingDp)
    }

    @Test
    fun appearanceDefaults() {
        val defaults = LauncherSettings()
        assertEquals(TextColorMode.WHITE, defaults.textColorMode)
        assertEquals(0.6f, defaults.shadowStrength, 0f)
    }

    @Test
    fun behaviourDefaults() {
        val defaults = LauncherSettings()
        assertTrue(defaults.typeToSearch)
        assertFalse(defaults.autoLaunchSingleMatch)
        assertTrue(defaults.showAppsButton)
    }

    @Test
    fun widgetPositionHasSpecEntries() {
        assertEquals(
            listOf("TOP_START", "TOP_CENTER", "BOTTOM_START"),
            WidgetPosition.entries.map { it.name },
        )
    }

    // ---- Pinned order serialisation ----

    @Test
    fun pinnedOrderRoundTripsThroughCodec() {
        val order = listOf(maps, phone, calc)
        val encoded = PinnedAppsCodec.encode(order)

        assertEquals("$maps,$phone,$calc", encoded)
        assertEquals(order, PinnedAppsCodec.decode(encoded))
    }

    @Test
    fun codecKeepsInsertionOrderAndDropsBlanks() {
        val decoded = PinnedAppsCodec.decode(" $calc , ,$phone,, ")
        assertEquals(listOf(calc, phone), decoded)
    }

    @Test
    fun codecDeduplicatesWithoutReordering() {
        val decoded = PinnedAppsCodec.decode(listOf(phone, maps, phone).joinToString(","))
        assertEquals(listOf(phone, maps), decoded)
        assertEquals("$phone,$maps", PinnedAppsCodec.encode(listOf(phone, maps, phone)))
    }

    @Test
    fun codecHandlesMissingOrEmptyValue() {
        assertEquals(emptyList<String>(), PinnedAppsCodec.decode(null))
        assertEquals(emptyList<String>(), PinnedAppsCodec.decode(""))
        assertEquals("", PinnedAppsCodec.encode(emptyList()))
    }

    // ---- Pinned mutation ----

    @Test
    fun togglePinnedAppendsThenRemoves() {
        val pinned = LauncherSettings().togglePinned(mail).togglePinned(phone)
        assertEquals(listOf(mail, phone), pinned.pinnedApps)
        assertEquals(listOf(mail), pinned.togglePinned(phone).pinnedApps)
    }

    @Test
    fun movePinnedSwapsNeighbours() {
        val base = LauncherSettings(pinnedApps = listOf(mail, maps, phone))

        assertEquals(
            listOf(maps, mail, phone),
            base.movePinned(mail, 1).pinnedApps,
        )
        assertEquals(
            listOf(mail, phone, maps),
            base.movePinned(maps, 1).pinnedApps,
        )
        assertEquals(
            listOf(maps, mail, phone),
            base.movePinned(maps, -1).pinnedApps,
        )
    }

    @Test
    fun movePinnedPastEndsIsNoOp() {
        val base = LauncherSettings(pinnedApps = listOf(mail, maps, phone))

        assertEquals(base, base.movePinned(mail, -1))
        assertEquals(base, base.movePinned(phone, 1))
        assertEquals(base, base.movePinned("0/com.gone/GoneActivity", 1))
        assertEquals(base, base.movePinned(maps, 0))
    }

    @Test
    fun reorderingSurvivesCodecRoundTrip() {
        val initial = LauncherSettings(pinnedApps = listOf(mail, maps, phone))
        val reordered = initial
            .movePinned(phone, -1)
            .movePinned(phone, -1)

        assertEquals(listOf(phone, mail, maps), reordered.pinnedApps)
        assertEquals(
            reordered.pinnedApps,
            PinnedAppsCodec.decode(PinnedAppsCodec.encode(reordered.pinnedApps)),
        )
    }

    @Test
    fun toggleHiddenAddsThenRemoves() {
        val hidden = LauncherSettings().toggleHidden(phone).toggleHidden(mail)
        assertEquals(setOf(phone, mail), hidden.hiddenApps)
        assertEquals(setOf(mail), hidden.toggleHidden(phone).hiddenApps)
    }

    // ---- Range clamping ----

    @Test
    fun sanitizedClampsFractionsToUnitRange() {
        val clamped = LauncherSettings(scrimAlpha = 1.7f, shadowStrength = -0.2f).sanitized()

        assertEquals(1f, clamped.scrimAlpha, 0f)
        assertEquals(0f, clamped.shadowStrength, 0f)
    }

    @Test
    fun sanitizedNormalisesPinnedAndHiddenKeys() {
        val settings = LauncherSettings(
            pinnedApps = listOf(" $mail ", "", mail),
            hiddenApps = setOf(" $phone ", ""),
        ).sanitized()

        assertEquals(listOf(mail), settings.pinnedApps)
        assertEquals(setOf(phone), settings.hiddenApps)
    }
}
