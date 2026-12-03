package com.andreyceilings.shared.prices

const val PRICE_CSV_MAX_BYTES = 10 * 1024 * 1024

enum class PriceCsvFormatError { SIZE, ENCODING, HEADER, VERSION, RECORD, QUOTING, CELL, CATALOG }

class PriceCsvFormatException(val reason: PriceCsvFormatError) : IllegalArgumentException()

internal enum class CsvKind { GROUP, ITEM }

internal data class CsvRow(val number: Int, val kind: CsvKind, val cells: List<String>) {
    val groupUuid get() = cells[2]
    val groupName get() = csvText(cells[3])
    val itemUuid get() = cells[7]
    val code get() = csvText(cells[8])
    val title get() = csvText(cells[9])
}

private const val MAX_RECORDS = 50_000
private const val MAX_CELL = 16 * 1024
private val header = ("schema_version,record_kind,group_uuid,group_name,default_unit,default_quantity_mode," +
    "default_placement_kind,item_uuid,code,title,unit,quantity_mode,placement_kind,sale_price").split(',')

private fun invalid(reason: PriceCsvFormatError): Nothing = throw PriceCsvFormatException(reason)

internal object PriceCsvCodec {
    fun decode(bytes: ByteArray, checkpoint: () -> Unit = {}): List<CsvRow> {
        if (bytes.size > PRICE_CSV_MAX_BYTES) invalid(PriceCsvFormatError.SIZE)
        val input = try {
            bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            invalid(PriceCsvFormatError.ENCODING)
        }
        var offset = 0
        fun nextRecord(): List<String> {
            val cells = mutableListOf<String>()
            while (true) {
                val cell = StringBuilder()
                var cellBytes = 0
                fun add(char: Char) {
                    cellBytes += char.utf8Width()
                    if (cellBytes > MAX_CELL) invalid(PriceCsvFormatError.CELL)
                    cell.append(char)
                }
                if (offset < input.length && input[offset] == '"') {
                    offset++
                    while (true) {
                        if (offset == input.length) invalid(PriceCsvFormatError.QUOTING)
                        val char = input[offset++]
                        if (char == '"') {
                            if (offset == input.length || input[offset] != '"') break
                            offset++
                        }
                        add(char)
                    }
                } else {
                    while (offset < input.length && input[offset] !in ",\r\n") {
                        val char = input[offset++]
                        if (char == '"') invalid(PriceCsvFormatError.QUOTING)
                        add(char)
                    }
                }
                if (cells.size == header.size) invalid(PriceCsvFormatError.RECORD)
                cells.add(cell.toString())
                if (offset == input.length) return cells
                when (input[offset++]) {
                    ',' -> continue
                    '\n' -> return cells
                    '\r' -> {
                        if (offset == input.length || input[offset++] != '\n') invalid(PriceCsvFormatError.QUOTING)
                        return cells
                    }
                    else -> invalid(PriceCsvFormatError.QUOTING)
                }
            }
        }

        if (nextRecord() != header) invalid(PriceCsvFormatError.HEADER)
        return buildList {
            while (offset < input.length) {
                checkpoint()
                if (size == MAX_RECORDS) invalid(PriceCsvFormatError.SIZE)
                val cells = nextRecord()
                if (cells.size != header.size) invalid(PriceCsvFormatError.RECORD)
                if (cells[0] != "1") invalid(PriceCsvFormatError.VERSION)
                val kind = CsvKind.entries.firstOrNull { it.name == cells[1] } ?: invalid(PriceCsvFormatError.RECORD)
                add(CsvRow(size + 2, kind, cells))
            }
        }
    }

    fun encode(records: Sequence<List<String>>, checkpoint: () -> Unit = {}): ByteArray {
        var size = 0
        val chunks = mutableListOf<ByteArray>()
        fun add(line: String) {
            val bytes = try {
                line.encodeToByteArray(throwOnInvalidSequence = true)
            } catch (_: CharacterCodingException) {
                invalid(PriceCsvFormatError.ENCODING)
            }
            if (size + bytes.size > PRICE_CSV_MAX_BYTES) invalid(PriceCsvFormatError.SIZE)
            size += bytes.size
            chunks += bytes
        }
        add("\uFEFF${header.joinToString(",")}\r\n")
        records.forEachIndexed { index, cells ->
            checkpoint()
            if (index >= MAX_RECORDS) invalid(PriceCsvFormatError.SIZE)
            require(cells.size == header.size)
            add(cells.joinToString(",", postfix = "\r\n") { cell ->
                if (cell.length > MAX_CELL || cell.sumOf(Char::utf8Width) > MAX_CELL) invalid(PriceCsvFormatError.CELL)
                if (cell.any { it in ",\"\r\n" }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
            })
        }
        val output = ByteArray(size)
        var offset = 0
        for (chunk in chunks) {
            chunk.copyInto(output, offset)
            offset += chunk.size
        }
        return output
    }
}

private fun Char.utf8Width(): Int = when {
    code <= 0x7f -> 1
    code <= 0x7ff -> 2
    isHighSurrogate() -> 4
    isLowSurrogate() -> 0
    else -> 3
}

private fun needsFormulaEscape(text: String): Boolean {
    for (char in text) {
        if (char in "=+-@\t\r\n" || char == '\uFF1D' || char == '\uFF0B' ||
            char == '\uFF0D' || char == '\uFF20') return true
        if (!char.isWhitespace() && !char.isISOControl() && char.category != CharCategory.FORMAT) return false
    }
    return false
}

internal fun csvEscape(text: String): String =
    if (text.startsWith("'") || needsFormulaEscape(text)) "'$text" else text

/** A lone apostrophe in an externally edited field remains intact. */
internal fun csvText(cell: String): String? {
    if (cell.startsWith("'")) {
        val rest = cell.substring(1)
        if (rest.startsWith("'") || needsFormulaEscape(rest)) return rest
    }
    return cell.takeUnless(::needsFormulaEscape)
}

private val csvPricePattern = Regex("[0-9]{1,9}([.,][0-9]{1,2})?")
internal fun csvPrice(cell: String): Double? =
    cell.takeIf(csvPricePattern::matches)?.let(PriceCatalogRules::parseSalePrice)
