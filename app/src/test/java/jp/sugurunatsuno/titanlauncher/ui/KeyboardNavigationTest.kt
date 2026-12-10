package jp.sugurunatsuno.titanlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardNavigationTest {

    // ---- type-to-search ----

    @Test
    fun asciiLettersAndDigitsTriggerTypeToSearch() {
        listOf('a', 'z', 'A', 'Z', '0', '9').forEach { ch ->
            assertTrue("$ch should trigger", KeyboardNavigation.isTypeToSearchChar(ch.code))
        }
    }

    @Test
    fun symbolsControlsAndNonAsciiDoNotTriggerTypeToSearch() {
        listOf(' '.code, '-'.code, '.'.code, '!'.code, '\n'.code, '\t'.code, 0, 'あ'.code, 'é'.code).forEach { cp ->
            assertFalse("$cp should not trigger", KeyboardNavigation.isTypeToSearchChar(cp))
        }
    }

    // ---- selection movement ----

    @Test
    fun downMovesOneRow() {
        assertEquals(1, KeyboardNavigation.moveSelection(0, 1, 3))
        assertEquals(2, KeyboardNavigation.moveSelection(1, 1, 3))
    }

    @Test
    fun downFromLastWrapsToFirst() {
        assertEquals(0, KeyboardNavigation.moveSelection(2, 1, 3))
    }

    @Test
    fun upFromFirstWrapsToLast() {
        assertEquals(2, KeyboardNavigation.moveSelection(0, -1, 3))
        assertEquals(1, KeyboardNavigation.moveSelection(2, -1, 3))
    }

    @Test
    fun largeAndNegativeDeltasStillWrapWithinRange() {
        assertEquals(1, KeyboardNavigation.moveSelection(0, 4, 3))
        assertEquals(2, KeyboardNavigation.moveSelection(0, -4, 3))
    }

    @Test
    fun moveOnEmptyListIsZero() {
        assertEquals(0, KeyboardNavigation.moveSelection(5, 1, 0))
        assertEquals(0, KeyboardNavigation.moveSelection(-2, -1, 0))
    }

    @Test
    fun outOfRangeCurrentIsClampedBeforeMoving() {
        assertEquals(0, KeyboardNavigation.moveSelection(99, 1, 3))
        assertEquals(2, KeyboardNavigation.moveSelection(-99, -1, 3))
    }

    // ---- clamping (PgUp/PgDn/Home/End) ----

    @Test
    fun clampKeepsInRangeIndex() {
        assertEquals(0, KeyboardNavigation.clampIndex(0, 3))
        assertEquals(2, KeyboardNavigation.clampIndex(2, 3))
    }

    @Test
    fun clampStopsAtBothEnds() {
        assertEquals(0, KeyboardNavigation.clampIndex(-5, 3))
        assertEquals(2, KeyboardNavigation.clampIndex(5, 3))
    }

    @Test
    fun clampOnEmptyListIsZero() {
        assertEquals(0, KeyboardNavigation.clampIndex(3, 0))
        assertEquals(0, KeyboardNavigation.clampIndex(-3, 0))
    }

    // ---- single-match auto launch ----

    @Test
    fun autoLaunchRequiresEnabledFlagsAndSingleNonBlankMatch() {
        assertTrue(shouldAutoLaunch())
        assertFalse(shouldAutoLaunch(autoLaunchSingleMatch = false))
        assertFalse(shouldAutoLaunch(typeToSearch = false))
        assertFalse(shouldAutoLaunch(query = ""))
        assertFalse(shouldAutoLaunch(query = "   "))
        assertFalse(shouldAutoLaunch(matchCount = 0))
        assertFalse(shouldAutoLaunch(matchCount = 2))
    }

    @Test
    fun autoLaunchSkipsTheQueryThatAlreadyLaunched() {
        assertFalse(shouldAutoLaunch(lastAutoLaunchedQuery = "gmail"))
        assertTrue(shouldAutoLaunch(lastAutoLaunchedQuery = "mail"))
    }

    private fun shouldAutoLaunch(
        autoLaunchSingleMatch: Boolean = true,
        typeToSearch: Boolean = true,
        query: String = "gmail",
        matchCount: Int = 1,
        lastAutoLaunchedQuery: String? = null,
    ) = KeyboardNavigation.shouldAutoLaunch(
        autoLaunchSingleMatch = autoLaunchSingleMatch,
        typeToSearch = typeToSearch,
        query = query,
        matchCount = matchCount,
        lastAutoLaunchedQuery = lastAutoLaunchedQuery,
    )
}
