package no.berlar.matlager.data

import no.berlar.matlager.language.*

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object DateEntry {
    private val display = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    private val shortInput = Regex("[0-9]{6}|[0-9]{2}\\.[0-9]{2}\\.[0-9]{2}")
    private val formats = listOf("d.M.uuuu", "d/M/uuuu", "d-M-uuuu", "ddMMuuuu", "uuuu-MM-dd")
        .map { DateTimeFormatter.ofPattern(it).withResolverStyle(ResolverStyle.STRICT) }

    fun format(day: Long?): String = day?.let { LocalDate.ofEpochDay(it).format(display) }.orEmpty()

    fun keyboardValue(day: Long?): String {
        if (day == null) return ""
        val date = LocalDate.ofEpochDay(day)
        val digits = format(day).replace(".", "")
        return if (date.year in 2000..2099) digits.take(4) + digits.takeLast(2) else digits
    }

    fun keyboardValue(text: String): String = if (text.all { it in '0'..'9' }) text
        else runCatching { keyboardValue(parse(text)) }.getOrDefault(text)

    fun withSeparators(digits: String): String = buildString {
        digits.forEachIndexed { index, digit ->
            if (index == 2 || index == 4) append('.')
            append(digit)
        }
    }

    /** Blank means no date; malformed dates are never silently stored as missing. */
    fun parse(text: String): Long? {
        val value = text.trim()
        if (value.isEmpty()) return null
        val explicitYear = if (shortInput.matches(value)) {
            val digits = value.replace(".", "")
            "${digits.take(4)}20${digits.takeLast(2)}"
        } else value
        val day = formats.firstNotNullOfOrNull { format -> runCatching { LocalDate.parse(explicitYear, format).toEpochDay() }.getOrNull() }
            ?: throw IllegalArgumentException(Words.DATE_HINT())
        StockRules.date(day)
        return day
    }
}
