package jp.sugurunatsuno.titanlauncher.ui

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltInWidgetTest {

    @Test
    fun japaneseDateUsesMonthDayAndShortWeekday() {
        val text = DateTimeFormatter
            .ofPattern(datePattern(Locale.JAPAN), Locale.JAPAN)
            .format(LocalDateTime.of(2026, 12, 10, 9, 0))
        assertEquals("12月10日 (木)", text)
    }

    @Test
    fun otherLocalesKeepTheMediumDate() {
        val text = DateTimeFormatter
            .ofPattern(datePattern(Locale.US), Locale.US)
            .format(LocalDateTime.of(2026, 12, 10, 9, 0))
        assertEquals("Dec 10 (Thu)", text)
    }
}
