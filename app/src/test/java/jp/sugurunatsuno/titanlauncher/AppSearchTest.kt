package jp.sugurunatsuno.titanlauncher

import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.AppSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {

    private val phone = AppEntry("電話", "com.example.dialer", "DialerActivity", 0)
    private val mail = AppEntry("Gmail", "com.google.android.gm", "ComposeActivity", 0)
    private val maps = AppEntry("Google Maps", "com.google.android.apps.maps", "MapsActivity", 0)
    private val calc = AppEntry("Calculator", "com.android.calculator2", "Calculator", 0)
    private val all = listOf(phone, mail, maps, calc)

    @Test
    fun blankQueryReturnsAllInOrder() {
        assertEquals(all, AppSearch.filter(all, "  "))
    }

    @Test
    fun hiddenAppsAreExcludedFromVisible() {
        assertEquals(
            listOf(phone, maps, calc),
            AppSearch.visibleApps(all, setOf(mail.key)),
        )
    }

    @Test
    fun prefixMatchesRankBeforeContains() {
        val myCalc = AppEntry(
            "My Calculator Plus",
            "com.example.mycalc",
            "Main",
            0,
        )
        // "calc" is a label prefix of Calculator but only a substring of
        // "My Calculator Plus", so Calculator wins even when listed second.
        assertEquals(
            listOf(calc, myCalc),
            AppSearch.filter(listOf(myCalc, calc), "calc"),
        )
        assertEquals(listOf(mail, maps), AppSearch.filter(all, "g"))
    }

    @Test
    fun compactMatchingIgnoresSpaces() {
        assertEquals(listOf(maps), AppSearch.filter(all, "googlemaps"))
    }

    @Test
    fun packageNameMatchWorksWhenLabelDoesNot() {
        assertEquals(listOf(calc), AppSearch.filter(all, "calculator2"))
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertTrue(AppSearch.filter(all, "zzzz").isEmpty())
    }

    @Test
    fun resolvePinnedPreservesOrderAndDropsMissing() {
        val resolved = AppSearch.resolvePinned(
            all,
            listOf(maps.key, "0/com.gone/GoneActivity", phone.key),
        )
        assertEquals(listOf(maps, phone), resolved)
    }

    @Test
    fun resolveKeysHandlesHiddenApps() {
        assertEquals(
            listOf(calc, phone),
            AppSearch.resolveKeys(all, listOf(calc.key, phone.key)),
        )
        assertTrue(AppSearch.resolveKeys(all, emptyList()).isEmpty())
    }

    @Test
    fun keyIsStablePerUser() {
        val workPhone = phone.copy(userSerial = 10)
        assertEquals("10|com.example.dialer/DialerActivity", workPhone.key)
    }
}
