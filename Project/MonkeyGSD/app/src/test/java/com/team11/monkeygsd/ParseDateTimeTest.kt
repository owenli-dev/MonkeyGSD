package com.team11.monkeygsd

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

class ParseDateTimeTest {
    private lateinit var originalZone: TimeZone

    // parseDateTime uses the system time zone,
    // so pin it to UTC for deterministic results.
    @Before
    fun setUp() {
        originalZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() = TimeZone.setDefault(originalZone)

    @Test
    fun epochStartParsesToZero() {
        assertEquals(0L, parseDateTime("1970-01-01 00:00"))
    }

    @Test
    fun knownDateParsesToExpectedMillis() {
        assertEquals(946_684_800_000L, parseDateTime("2000-01-01 00:00"))
    }

    @Test
    fun timeOfDayIsIncluded() {
        assertEquals(5_400_000L, parseDateTime("1970-01-01 01:30"))
    }

    @Test
    fun surroundingWhitespaceIsIgnored() {
        assertEquals(0L, parseDateTime("  1970-01-01 00:00 \n"))
    }

    @Test
    fun leapDayParses() {
        assertNotNull(parseDateTime("2024-02-29 12:00"))
    }

    @Test
    fun usesSystemTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Toronto"))
        // Toronto is UTC-5 in January, so local midnight is 5 hours after the UTC epoch.
        assertEquals(18_000_000L, parseDateTime("1970-01-01 00:00"))
    }

    @Test
    fun emptyAndBlankTextAreInvalid() {
        assertNull(parseDateTime(""))
        assertNull(parseDateTime("   "))
    }

    @Test
    fun wrongFormatsAreInvalid() {
        assertNull(parseDateTime("tomorrow"))
        assertNull(parseDateTime("2030/01/21 17:02"))
        assertNull(parseDateTime("2030-01-21"))
        assertNull(parseDateTime("17:02"))
        assertNull(parseDateTime("2030-01-21T17:02"))
        assertNull(parseDateTime("2030-1-21 17:02"))
        assertNull(parseDateTime("2030-01-21 17:02:30"))
    }

    @Test
    fun outOfRangeFieldsAreInvalid() {
        assertNull(parseDateTime("2030-13-01 12:00"))
        assertNull(parseDateTime("2030-01-32 12:00"))
        assertNull(parseDateTime("2030-09-31 12:00"))
        assertNull(parseDateTime("2030-01-21 25:00"))
        assertNull(parseDateTime("2030-01-21 17:60"))
        assertNull(parseDateTime("2023-02-29 12:00"))
    }
}
