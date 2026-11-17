package com.team11.monkeygsd

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DateTimePickerTest {
    private val fallback = LocalDateTime.of(2030, 1, 1, 8, 30)

    @Test
    fun pickerOpensAtTheValueAlreadyInTheField() {
        assertEquals(LocalDateTime.of(2030, 3, 15, 17, 45), pickerStart("2030-03-15 17:45", fallback))
    }

    @Test
    fun pickerOpensAtFallbackWhenFieldIsEmptyOrInvalid() {
        assertEquals(fallback, pickerStart("", fallback))
        assertEquals(fallback, pickerStart("not a date", fallback))
        assertEquals(fallback, pickerStart("2030-02-30 10:00", fallback))
    }

    @Test
    fun pickerMillisRoundTripKeepsTheSameCalendarDate() {
        for (date in listOf(
            LocalDate.of(2030, 1, 1),
            LocalDate.of(2028, 2, 29),   // leap day
            LocalDate.of(2030, 12, 31)
        )) {
            assertEquals(date, fromPickerMillis(toPickerMillis(date)))
        }
    }

    @Test
    fun pickedDateAndTimeAreWrittenInTheFieldFormat() {
        assertEquals("2030-03-15 09:05", pickedText(LocalDate.of(2030, 3, 15), 9, 5))
        assertEquals("2030-12-31 23:59", pickedText(LocalDate.of(2030, 12, 31), 23, 59))
        assertEquals("2030-01-01 00:00", pickedText(LocalDate.of(2030, 1, 1), 0, 0))
    }

    @Test
    fun pickedTextIsAcceptedByTheFormParser() {
        val text = pickedText(LocalDate.of(2030, 6, 1), 14, 30)
        assertEquals(LocalDateTime.of(2030, 6, 1, 14, 30), pickerStart(text, fallback))
    }

    @Test
    fun invalidDateShowsAClearMessageInsteadOfTheHint() {
        assertEquals("Format: 2030-01-21 17:02", dateHelp(false))
        assertEquals("Not a valid date and time. Use: 2030-01-21 17:02", dateHelp(true))
    }
}
