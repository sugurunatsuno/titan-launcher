package jp.sugurunatsuno.titanlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // ---- type-to-search trigger (modifier + setting guards) ----

    @Test
    fun plainAlphanumericKeyDownTriggersTypeToSearch() {
        listOf('a'.code, 'Z'.code, '7'.code).forEach { cp ->
            assertTrue(
                "$cp should trigger",
                KeyboardNavigation.isTypeToSearchTrigger(
                    enabled = true,
                    hasCommandModifier = false,
                    codePoint = cp,
                ),
            )
        }
    }

    @Test
    fun ctrlAltOrMetaKeyDownDoesNotTriggerTypeToSearch() {
        // A shortcut such as Ctrl+A must not open the app list as a search.
        assertFalse(
            KeyboardNavigation.isTypeToSearchTrigger(
                enabled = true,
                hasCommandModifier = true,
                codePoint = 'a'.code,
            ),
        )
    }

    @Test
    fun disabledTypeToSearchNeverTriggers() {
        assertFalse(
            KeyboardNavigation.isTypeToSearchTrigger(
                enabled = false,
                hasCommandModifier = false,
                codePoint = 'a'.code,
            ),
        )
    }

    @Test
    fun nonAlphanumericCharacterDoesNotTrigger() {
        assertFalse(
            KeyboardNavigation.isTypeToSearchTrigger(
                enabled = true,
                hasCommandModifier = false,
                codePoint = ' '.code,
            ),
        )
    }

    @Test
    fun resolveTypeToSearchCharFallsBackWhenUnicodeIsZero() {
        assertEquals(
            'a',
            KeyboardNavigation.resolveTypeToSearchChar(
                enabled = true,
                hasCommandModifier = false,
                unicodeCodePoint = 0,
                fallbackChar = 'a',
            ),
        )
        assertEquals(
            'K',
            KeyboardNavigation.resolveTypeToSearchChar(
                enabled = true,
                hasCommandModifier = false,
                unicodeCodePoint = 'K'.code,
                fallbackChar = 'k',
            ),
        )
        assertNull(
            KeyboardNavigation.resolveTypeToSearchChar(
                enabled = true,
                hasCommandModifier = true,
                unicodeCodePoint = 0,
                fallbackChar = 'a',
            ),
        )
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

    // ---- unfocused type-to-search characters ----

    @Test
    fun plainCharactersAppendToTheQuery() {
        assertTrue(queryChar('a'.code))
        assertTrue(queryChar('あ'.code))
        assertTrue(queryChar(' '.code))
    }

    @Test
    fun controlCharactersDoNotAppend() {
        assertFalse(queryChar(0))
        assertFalse(queryChar('\n'.code))
        assertFalse(queryChar('\t'.code))
    }

    @Test
    fun charactersWithCtrlAltOrMetaDoNotAppend() {
        assertFalse(queryChar('a'.code, ctrlPressed = true))
        assertFalse(queryChar('a'.code, altPressed = true))
        assertFalse(queryChar('a'.code, metaPressed = true))
    }

    // ---- Enter while the IME is composing ----

    @Test
    fun enterLaunchesOnlyAfterTheCompositionIsConfirmed() {
        assertTrue(KeyboardNavigation.enterLaunchesApp(imeComposing = false))
        assertFalse(KeyboardNavigation.enterLaunchesApp(imeComposing = true))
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

    @Test
    fun autoLaunchGuardSurvivesASingleMatch() {
        assertEquals("gmail", KeyboardNavigation.nextAutoLaunchedQuery("gmail", 1))
        assertNull(KeyboardNavigation.nextAutoLaunchedQuery(null, 1))
    }

    @Test
    fun autoLaunchGuardIsClearedWhenMatchesAreNotExactlyOne() {
        assertNull(KeyboardNavigation.nextAutoLaunchedQuery("gmail", 0))
        assertNull(KeyboardNavigation.nextAutoLaunchedQuery("gmail", 2))
        assertNull(KeyboardNavigation.nextAutoLaunchedQuery("gmail", 5))
    }

    @Test
    fun autoLaunchFiresAgainAfterTypingAndBackspacingBackToOneMatch() {
        // Launch on the single match for "gmail".
        var guard = KeyboardNavigation.nextAutoLaunchedQuery(null, 1)
        assertTrue(shouldAutoLaunch(query = "gmail", matchCount = 1, lastAutoLaunchedQuery = guard))
        guard = "gmail"

        // One more character leaves no match: the guard is dropped.
        guard = KeyboardNavigation.nextAutoLaunchedQuery(guard, 0)
        assertFalse(shouldAutoLaunch(query = "gmailx", matchCount = 0, lastAutoLaunchedQuery = guard))

        // Backspacing back to one match launches again.
        guard = KeyboardNavigation.nextAutoLaunchedQuery(guard, 1)
        assertTrue(shouldAutoLaunch(query = "gmail", matchCount = 1, lastAutoLaunchedQuery = guard))
    }

    @Test
    fun autoLaunchStaysSuppressedWhileTheMatchCountNeverLeavesOne() {
        // Returning from the launched app keeps a single match: guard holds.
        val guard = KeyboardNavigation.nextAutoLaunchedQuery("gmail", 1)
        assertFalse(shouldAutoLaunch(query = "gmail", matchCount = 1, lastAutoLaunchedQuery = guard))
    }

    private fun queryChar(
        codePoint: Int,
        ctrlPressed: Boolean = false,
        altPressed: Boolean = false,
        metaPressed: Boolean = false,
    ) = KeyboardNavigation.isQueryChar(
        codePoint = codePoint,
        ctrlPressed = ctrlPressed,
        altPressed = altPressed,
        metaPressed = metaPressed,
    )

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
