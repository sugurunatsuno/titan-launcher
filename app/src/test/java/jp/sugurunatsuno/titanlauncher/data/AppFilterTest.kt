package jp.sugurunatsuno.titanlauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFilterTest {

    private val phone = AppEntry("電話", "com.example.dialer", "DialerActivity", 0)
    private val mail = AppEntry("Gmail", "com.google.android.gm", "ComposeActivity", 0)
    private val maps = AppEntry("Google Maps", "com.google.android.apps.maps", "MapsActivity", 0)
    private val calc = AppEntry("Calculator", "com.android.calculator2", "Calculator", 0)
    private val all = listOf(phone, mail, maps, calc)

    @Test
    fun blankQueryReturnsAllInOrder() {
        assertEquals(all, AppFilter.filter(all, "  "))
    }

    @Test
    fun queryIsCaseInsensitive() {
        assertEquals(listOf(mail), AppFilter.filter(all, "GMAIL"))
        // Maps matches by label; Gmail only by its com.google... package name.
        assertEquals(listOf(maps, mail), AppFilter.filter(all, "gOoGlE"))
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
            AppFilter.filter(listOf(myCalc, calc), "calc"),
        )
        assertEquals(listOf(mail, maps), AppFilter.filter(all, "g"))
    }

    @Test
    fun partialMatchKeepsInputOrderWithinRank() {
        // Label match (Maps) ranks ahead of package-only match (Gmail).
        assertEquals(listOf(maps, mail), AppFilter.filter(all, "oogl"))
        assertEquals(listOf(maps), AppFilter.filter(all, "maps"))
    }

    @Test
    fun compactMatchingIgnoresSpaces() {
        assertEquals(listOf(maps), AppFilter.filter(all, "googlemaps"))
    }

    @Test
    fun packageNameMatchWorksWhenLabelDoesNot() {
        assertEquals(listOf(calc), AppFilter.filter(all, "calculator2"))
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertTrue(AppFilter.filter(all, "zzzz").isEmpty())
    }

    @Test
    fun hiddenByKeyAreExcluded() {
        assertEquals(
            listOf(phone, maps, calc),
            AppFilter.visibleApps(all, setOf(mail.key)),
        )
    }

    @Test
    fun hiddenByPackageAreExcluded() {
        assertEquals(
            listOf(phone, mail, calc),
            AppFilter.excludeHiddenPackages(all, setOf(maps.packageName)),
        )
        assertEquals(
            listOf(phone, mail, calc),
            AppFilter.visibleApps(all, setOf(maps.packageName)),
        )
    }

    @Test
    fun filterExcludesHiddenBeforeSearching() {
        assertEquals(
            listOf(maps),
            AppFilter.filter(all, "g", setOf(mail.key)),
        )
        assertEquals(
            emptyList<AppEntry>(),
            AppFilter.filter(all, "gmail", setOf(mail.packageName)),
        )
    }

    @Test
    fun emptyHiddenSetReturnsAll() {
        assertEquals(all, AppFilter.visibleApps(all, emptySet()))
    }
}
