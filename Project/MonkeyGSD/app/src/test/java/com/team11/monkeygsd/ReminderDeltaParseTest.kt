package com.team11.monkeygsd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for `parseReminderDelta`, which turns the reminder form's
 * hours and minutes text into total minutes (or null if invalid). */
class ReminderDeltaParseTest {
    @Test
    fun defaultFormValuesGiveOneHour() {
        assertEquals(60, parseReminderDelta("1", "0"))
    }

    @Test
    fun minutesOnlyIsAccepted() {
        assertEquals(30, parseReminderDelta("0", "30"))
    }

    @Test
    fun hoursOnlyIsAccepted() {
        assertEquals(120, parseReminderDelta("2", "0"))
    }

    @Test
    fun hoursAndMinutesAreCombined() {
        assertEquals(119, parseReminderDelta("1", "59"))
    }

    @Test
    fun oneMinuteIsTheSmallestValidReminder() {
        assertEquals(1, parseReminderDelta("0", "1"))
    }

    @Test
    fun zeroHoursAndZeroMinutesIsRejected() {
        assertNull(parseReminderDelta("0", "0"))
    }

    @Test
    fun bothFieldsBlankIsRejected() {
        assertNull(parseReminderDelta("", ""))
    }

    @Test
    fun blankHoursCountsAsZero() {
        assertEquals(30, parseReminderDelta("", "30"))
    }

    @Test
    fun blankMinutesCountsAsZero() {
        assertEquals(120, parseReminderDelta("2", ""))
    }

    @Test
    fun whitespaceAroundNumbersIsIgnored() {
        assertEquals(150, parseReminderDelta(" 2 ", " 30 "))
    }

    @Test
    fun whitespaceOnlyCountsAsBlank() {
        assertEquals(30, parseReminderDelta("   ", "30"))
    }

    @Test
    fun leadingZerosAreAccepted() {
        assertEquals(65, parseReminderDelta("01", "05"))
    }

    @Test
    fun fiftyNineMinutesIsTheLargestValidMinutesValue() {
        assertEquals(59, parseReminderDelta("0", "59"))
    }

    @Test
    fun sixtyMinutesIsRejected() {
        assertNull(parseReminderDelta("0", "60"))
    }

    @Test
    fun minutesAboveSixtyAreRejected() {
        assertNull(parseReminderDelta("0", "99"))
        assertNull(parseReminderDelta("1", "75"))
    }

    @Test
    fun largestAllowedHoursIsAccepted() {
        assertEquals(MAX_REMINDER_HOURS * 60 + 59, parseReminderDelta("$MAX_REMINDER_HOURS", "59"))
    }

    @Test
    fun hoursAboveTheCapAreRejected() {
        assertNull(parseReminderDelta("${MAX_REMINDER_HOURS + 1}", "0"))
    }

    @Test
    fun numbersTooLargeForAnIntAreRejectedInsteadOfCrashing() {
        assertNull(parseReminderDelta("99999999999999999999", "0"))
        assertNull(parseReminderDelta("0", "99999999999999999999"))
    }

    @Test
    fun nonNumericTextIsRejected() {
        assertNull(parseReminderDelta("abc", "0"))
        assertNull(parseReminderDelta("1", "x"))
    }

    @Test
    fun negativeNumbersAreRejected() {
        assertNull(parseReminderDelta("-1", "30"))
        assertNull(parseReminderDelta("1", "-5"))
    }

    @Test
    fun explicitPlusSignIsRejected() {
        assertNull(parseReminderDelta("+1", "0"))
    }

    @Test
    fun decimalNumbersAreRejected() {
        assertNull(parseReminderDelta("1.5", "0"))
        assertNull(parseReminderDelta("1", "0.5"))
    }

    @Test
    fun nonAsciiDigitsAreRejected() {
        // Arabic-Indic digit one; Kotlin's toIntOrNull alone would accept it.
        assertNull(parseReminderDelta("١", "0"))
    }

    @Test
    fun anInvalidFieldIsRejectedEvenIfTheOtherIsValid() {
        assertNull(parseReminderDelta("2", "abc"))
        assertNull(parseReminderDelta("abc", "30"))
    }
}
