package no.berlar.matlager.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object DateEntry {
    private val display = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    private val formats = listOf("d.M.uuuu", "d/M/uuuu", "d-M-uuuu", "ddMMuuuu", "uuuu-MM-dd")
        .map { DateTimeFormatter.ofPattern(it).withResolverStyle(ResolverStyle.STRICT) }

    fun format(day: Long?): String = day?.let { LocalDate.ofEpochDay(it).format(display) }.orEmpty()

    /** Blank means no date; malformed dates are never silently stored as missing. */
    fun parse(text: String): Long? {
        val value = text.trim()
        if (value.isEmpty()) return null
        val day = formats.firstNotNullOfOrNull { format -> runCatching { LocalDate.parse(value, format).toEpochDay() }.getOrNull() }
            ?: throw IllegalArgumentException("Skriv dato som dd.mm.åååå, for eksempel 15.06.2027.")
        StockRules.date(day)
        return day
    }
}
