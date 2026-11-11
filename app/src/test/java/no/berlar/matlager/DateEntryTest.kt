package no.berlar.matlager

import no.berlar.matlager.data.DateEntry
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DateEntryTest {
    @Test fun blankMeansNoDate() { assertNull(DateEntry.parse("  ")); assertEquals("", DateEntry.format(null)) }
    @Test fun norwegianDateAndCompactInputAreAccepted() {
        val expected: Long? = LocalDate.of(2027, 6, 15).toEpochDay()
        listOf("15.06.2027", "15/6/2027", "15-6-2027", "15062027", "2027-06-15").forEach { assertEquals(expected, DateEntry.parse(it)) }
    }
    @Test fun calendarAndKeyboardHaveSameFormat() {
        val day = LocalDate.of(2028, 2, 29).toEpochDay()
        assertEquals("29.02.2028", DateEntry.format(day)); assertEquals(day, DateEntry.parse(DateEntry.format(day)))
    }
    @Test fun impossibleAndIncompleteDatesAreRejected() {
        listOf("31.02.2027", "29.02.2027", "31.04.2027", "1", "15.6.", "15.6.27", "not a date").forEach {
            assertTrue(it, runCatching { DateEntry.parse(it) }.isFailure)
        }
    }
    @Test fun dateBoundsAreEnforced() {
        assertNotNull(DateEntry.parse("01.01.1900")); assertNotNull(DateEntry.parse("31.12.2200"))
        assertTrue(runCatching { DateEntry.parse("31.12.1899") }.isFailure)
        assertTrue(runCatching { DateEntry.parse("01.01.2201") }.isFailure)
    }
}
