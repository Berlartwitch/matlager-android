package no.berlar.matlager.data

import java.time.LocalDate

data class CsvStock(val batchId: String, val barcode: String?, val name: String, val quantity: Int,
    val kind: DateKind, val date: Long?, val area: String, val shelf: String, val notes: String, val createdAt: Long,
    val productId: String? = null, val addedBy: String? = null)

/** Semicolon CSV, UTF-8 BOM, quoted cells and CRLF: compatible with Norwegian Excel. */
object CsvCodec {
    private val legacyColumns = listOf("varegruppe_id", "strekkode", "produktnavn", "antall", "datotype", "dato", "omrade", "hylle", "kommentar", "registrert_ms")
    private val previous = legacyColumns + "produkt_id"
    val columns = previous + "lagt_til_av"
    private fun safe(value: String): String = if (value.startsWith("'") || value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
    private fun unsafe(value: String): String = if (value.startsWith("'")) value.drop(1) else value
    private fun cell(value: String) = "\"${value.replace("\"", "\"\"")}\""

    fun encode(data: Inventory): String = buildString {
        append('\uFEFF')
        append(columns.joinToString(";", transform = ::cell)).append("\r\n")
        for (batch in data.batches.sortedBy { it.dateEpochDay ?: Long.MAX_VALUE }) {
            val product = data.products.first { it.id == batch.productId }
            val location = data.locations.first { it.id == batch.locationId }
            val area = data.areas.first { it.id == location.areaId }
            val row = listOf(batch.id, product.barcode?.let { "'$it" }.orEmpty(), safe(product.name), batch.quantity.toString(),
                DateKind.parse(batch.dateKind).label, batch.dateEpochDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty(),
                safe(area.name), safe(location.name), safe(batch.notes), batch.createdAt.toString(), product.id, safe(batch.addedBy.orEmpty()))
            append(row.joinToString(";", transform = ::cell)).append("\r\n")
        }
    }

    fun decode(text: String): List<CsvStock> {
        require(text.length <= 10_000_000) { "CSV-filen er for stor (maks 10 MB)." }
        val rows = parse(text.removePrefix("\uFEFF"))
        require(rows.isNotEmpty() && rows.first() in listOf(columns, previous, legacyColumns)) { "Bruk CSV-formatet fra Matlager. Kolonneoverskriftene stemmer ikke." }
        val result = rows.drop(1).filterNot { it.all(String::isBlank) }.mapIndexed { index, row ->
            try {
                require(row.size == rows.first().size)
                val quantity = row[3].toInt().also(StockRules::quantity)
                val date = row[5].takeIf(String::isNotBlank)?.let { LocalDate.parse(it).toEpochDay().also(StockRules::date) }
                require(row[0].isEmpty() || row[0].matches(Regex("[A-Za-z0-9_-]{1,100}")))
                val notes = unsafe(row[8]); require(notes.length <= 4000)
                val createdAt = row[9].ifBlank { "0" }.toLong(); require(createdAt >= 0)
                val code = unsafe(row[1]).takeIf(String::isNotBlank)?.let(StockRules::barcode)
                val productId = row.getOrNull(10)?.takeIf(String::isNotBlank)
                require(productId == null || productId.matches(Regex("[A-Za-z0-9_-]{1,100}")))
                require(code != null || productId != null) { "Varer uten strekkode må ha produkt_id fra Matlager-eksporten." }
                CsvStock(row[0], code, StockRules.name(unsafe(row[2])), quantity,
                    DateKind.parse(row[4]), date, StockRules.name(unsafe(row[6])), StockRules.name(unsafe(row[7])), notes, createdAt, productId,
                    row.getOrNull(11)?.let(::unsafe)?.takeIf { it.isNotBlank() }?.also { require(it.length <= 40 && it.none { c -> c.isISOControl() }) })
            } catch (e: Exception) { throw IllegalArgumentException("Ugyldig innhold på CSV-rad ${index + 2}. ${e.message.orEmpty()}") }
        }
        require(result.map { it.batchId }.filter(String::isNotEmpty).let { it.distinct().size == it.size }) { "CSV-filen har duplikate varegruppe-ID-er." }
        return result
    }

    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>(); val field = StringBuilder()
        var quoted = false; var afterQuote = false; var i = 0
        fun endField() { row.add(field.toString()); field.setLength(0); afterQuote = false }
        fun endRow() { endField(); rows.add(row); row = mutableListOf() }
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"' && i + 1 < text.length && text[i + 1] == '"') { field.append('"'); i++ }
                else if (c == '"') { quoted = false; afterQuote = true }
                else field.append(c)
            } else when (c) {
                '"' -> { require(field.isEmpty() && !afterQuote) { "Ugyldige anførselstegn i CSV." }; quoted = true }
                ';' -> endField()
                '\r', '\n' -> { endRow(); if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++ }
                else -> { require(!afterQuote) { "Ugyldig tekst etter anførselstegn." }; field.append(c) }
            }
            i++
        }
        require(!quoted) { "CSV-filen har et uavsluttet tekstfelt." }
        if (field.isNotEmpty() || row.isNotEmpty() || afterQuote) endRow()
        return rows
    }
}
