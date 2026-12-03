package com.andreyceilings.shared.prices

const val PRICE_CSV_MAX_BYTES = 10 * 1024 * 1024

enum class PriceCsvFormatError { SIZE, ENCODING, HEADER, VERSION, RECORD, QUOTING, CELL, CATALOG }
class PriceCsvFormatException(val reason: PriceCsvFormatError, val row: Int? = null) : IllegalArgumentException()
enum class PriceCsvLanguage { UK, EN }
internal enum class CsvKind { GROUP, ITEM, INVALID }

internal enum class CsvColumn(val uk: String, val en: String) {
    TYPE("Тип запису", "Record type"),
    GROUP("Категорія", "Category"),
    TITLE("Назва позиції", "Item name"),
    PRICE("Ціна", "Price"),
    UNIT("Одиниця", "Unit"),
    QUANTITY("Розрахунок кількості", "Quantity method"),
    PLACEMENT("Розміщення", "Placement"),
    UUID("UUID (v2)", "UUID (v2)"),
    CODE("Код", "Code");

    fun label(language: PriceCsvLanguage) = if (language == PriceCsvLanguage.UK) uk else en
}

internal fun CsvKind.wire(language: PriceCsvLanguage) = when (this) {
    CsvKind.GROUP -> if (language == PriceCsvLanguage.UK) "Категорія" else "Category"
    CsvKind.ITEM -> if (language == PriceCsvLanguage.UK) "Позиція" else "Item"
    CsvKind.INVALID -> error("Invalid record kind")
}
internal fun QuantityMode.wire(language: PriceCsvLanguage) = when (this) {
    QuantityMode.MANUAL -> if (language == PriceCsvLanguage.UK) "Вручну" else "Manual"
    QuantityMode.CEILING_AREA -> if (language == PriceCsvLanguage.UK) "Площа стелі" else "Ceiling area"
    QuantityMode.CEILING_PERIMETER -> if (language == PriceCsvLanguage.UK) "Периметр стелі" else "Ceiling perimeter"
    QuantityMode.ENTERED_LENGTH -> if (language == PriceCsvLanguage.UK) "Введена довжина" else "Entered length"
}
internal fun PlacementKind.wire(language: PriceCsvLanguage) = when (this) {
    PlacementKind.NONE -> if (language == PriceCsvLanguage.UK) "Без розміщення" else "None"
    PlacementKind.POINT -> if (language == PriceCsvLanguage.UK) "Точка" else "Point"
    PlacementKind.LINE -> if (language == PriceCsvLanguage.UK) "Лінія" else "Line"
    PlacementKind.AREA -> if (language == PriceCsvLanguage.UK) "Площа" else "Area"
}

private fun token(text: String) = text.trim().lowercase()
private val headerKeys = CsvColumn.entries.flatMap { c -> PriceCsvLanguage.entries.map { token(c.label(it)) to c } }.toMap()
private val kindKeys = listOf(CsvKind.GROUP, CsvKind.ITEM).flatMap { k ->
    PriceCsvLanguage.entries.map { token(k.wire(it)) to k }
}.toMap()
private val quantityKeys = QuantityMode.entries.flatMap { m ->
    PriceCsvLanguage.entries.map { token(m.wire(it)) to m.value }
}.toMap()
private val placementKeys = PlacementKind.entries.flatMap { m ->
    PriceCsvLanguage.entries.map { token(m.wire(it)) to m.value }
}.toMap()

/** Canonical internal domain fields, not a second supported wire format. */
internal data class CsvRow(val number: Int, val kind: CsvKind, val cells: List<String>, val source: List<String>? = null) {
    val groupUuid get() = cells[2]
    val groupName get() = csvText(cells[3])
    val itemUuid get() = cells[7]
    val code get() = csvText(cells[8])
    val title get() = csvText(cells[9])
    fun value(column: CsvColumn): String = source?.get(column.ordinal) ?: when (column) {
        CsvColumn.TYPE -> cells[1]
        CsvColumn.GROUP -> cells[3]
        CsvColumn.TITLE -> cells[9]
        CsvColumn.PRICE -> cells[13]
        CsvColumn.UNIT -> cells[if (kind == CsvKind.GROUP) 4 else 10]
        CsvColumn.QUANTITY -> cells[if (kind == CsvKind.GROUP) 5 else 11]
        CsvColumn.PLACEMENT -> cells[if (kind == CsvKind.GROUP) 6 else 12]
        CsvColumn.UUID -> if (kind == CsvKind.GROUP) groupUuid else itemUuid
        CsvColumn.CODE -> cells[8]
    }
}

private const val MAX_RECORDS = 50_000
private const val MAX_CELL = 16 * 1024
private const val MAX_COLUMNS = 256
private fun invalid(reason: PriceCsvFormatError, row: Int? = null): Nothing = throw PriceCsvFormatException(reason, row)

internal object PriceCsvCodec {
    fun decode(bytes: ByteArray, checkpoint: () -> Unit = {}, requirePrice: Boolean = false): List<CsvRow> {
        if (bytes.size > PRICE_CSV_MAX_BYTES) invalid(PriceCsvFormatError.SIZE)
        val input = try {
            bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            invalid(PriceCsvFormatError.ENCODING)
        }
        var offset = 0
        var line = 1
        fun nextRecord(delimiter: Char): List<String> {
            val start = line
            val cells = mutableListOf<String>()
            while (true) {
                val cell = StringBuilder()
                var cellBytes = 0
                fun add(char: Char) {
                    cellBytes += char.utf8Width()
                    if (cellBytes > MAX_CELL) invalid(PriceCsvFormatError.CELL, start)
                    cell.append(char)
                    if (char == '\n') line++
                }
                if (offset < input.length && input[offset] == '"') {
                    offset++
                    while (true) {
                        if (offset == input.length) invalid(PriceCsvFormatError.QUOTING, start)
                        val char = input[offset++]
                        if (char == '"') {
                            if (offset == input.length || input[offset] != '"') break
                            offset++
                        }
                        add(char)
                    }
                } else {
                    while (offset < input.length && input[offset] != delimiter && input[offset] !in "\r\n") {
                        val char = input[offset++]
                        if (char == '"') invalid(PriceCsvFormatError.QUOTING, start)
                        add(char)
                    }
                }
                if (cells.size == MAX_COLUMNS) invalid(PriceCsvFormatError.SIZE, start)
                cells.add(cell.toString())
                if (offset == input.length) return cells
                when (input[offset++]) {
                    delimiter -> continue
                    '\n' -> { line++; return cells }
                    '\r' -> {
                        if (offset == input.length || input[offset++] != '\n') invalid(PriceCsvFormatError.QUOTING, start)
                        line++; return cells
                    }
                    else -> invalid(PriceCsvFormatError.QUOTING, start)
                }
            }
        }

        data class Header(val delimiter: Char, val keys: List<CsvColumn?>, val end: Int, val nextLine: Int)
        val candidates = mutableListOf<Header>()
        for (delimiter in listOf(';', ',')) {
            offset = 0
            line = 1
            try {
                val keys = nextRecord(delimiter).map { headerKeys[token(it)] }
                val known = keys.filterNotNull()
                if (CsvColumn.TYPE in known && CsvColumn.UUID in known &&
                    known.size == known.toSet().size && (!requirePrice || CsvColumn.PRICE in known)) {
                    candidates += Header(delimiter, keys, offset, line)
                }
            } catch (_: PriceCsvFormatException) { /* try the other delimiter */ }
        }
        if (candidates.size != 1) invalid(PriceCsvFormatError.HEADER, 1)
        val header = candidates.single()
        offset = header.end
        line = header.nextLine
        val indexes = CsvColumn.entries.associateWith { header.keys.indexOf(it) }
        var count = 0
        return buildList {
            while (offset < input.length) {
                checkpoint()
                val rowNumber = line
                if (++count > MAX_RECORDS) invalid(PriceCsvFormatError.SIZE, rowNumber)
                val raw = nextRecord(header.delimiter)
                if (raw.all(String::isBlank)) continue
                if (raw.size > header.keys.size) invalid(PriceCsvFormatError.RECORD, rowNumber)
                // Missing trailing cells are empty. No positional shifting.
                val source = CsvColumn.entries.map { raw.getOrNull(indexes.getValue(it)).orEmpty() }
                fun get(c: CsvColumn) = source[c.ordinal]
                val kind = kindKeys[token(get(CsvColumn.TYPE))] ?: CsvKind.INVALID
                val q = get(CsvColumn.QUANTITY).let { quantityKeys[token(it)] ?: it }
                val placement = get(CsvColumn.PLACEMENT).let { placementKeys[token(it)] ?: it }
                val cells = MutableList(14) { "" }
                cells[0] = "2"
                cells[1] = kind.name
                cells[3] = get(CsvColumn.GROUP)
                if (kind == CsvKind.GROUP) {
                    cells[2] = get(CsvColumn.UUID)
                    cells[4] = get(CsvColumn.UNIT)
                    cells[5] = q
                    cells[6] = placement
                } else {
                    cells[7] = get(CsvColumn.UUID)
                    cells[10] = get(CsvColumn.UNIT)
                    cells[11] = q
                    cells[12] = placement
                }
                cells[8] = get(CsvColumn.CODE)
                cells[9] = get(CsvColumn.TITLE)
                cells[13] = get(CsvColumn.PRICE)
                add(CsvRow(rowNumber, kind, cells, source))
            }
        }
    }

    fun encode(records: Sequence<List<String>>, checkpoint: () -> Unit = {},
        language: PriceCsvLanguage = PriceCsvLanguage.UK): ByteArray {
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
        add("\uFEFF" + CsvColumn.entries.joinToString(";") { it.label(language) } + "\r\n")
        records.forEachIndexed { index, cells ->
            checkpoint()
            if (index >= MAX_RECORDS) invalid(PriceCsvFormatError.SIZE)
            require(cells.size == 14)
            val group = cells[1] == "GROUP"
            require(group || cells[1] == "ITEM")
            val quantity = cells[if (group) 5 else 11].let { q ->
                QuantityMode.entries.firstOrNull { it.value == q }?.wire(language) ?: q
            }
            val placement = cells[if (group) 6 else 12].let { v ->
                PlacementKind.entries.firstOrNull { it.value == v }?.wire(language) ?: v
            }
            val wire = listOf(
                (if (group) CsvKind.GROUP else CsvKind.ITEM).wire(language), cells[3], cells[9],
                cells[13].replace('.', ','), cells[if (group) 4 else 10], quantity, placement,
                cells[if (group) 2 else 7], cells[8]
            )
            add(wire.joinToString(";", postfix = "\r\n") { cell ->
                if (cell.length > MAX_CELL || cell.sumOf(Char::utf8Width) > MAX_CELL) invalid(PriceCsvFormatError.CELL)
                if (cell.any { it in ";\"\r\n" }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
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
