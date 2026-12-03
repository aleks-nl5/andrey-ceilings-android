package com.andreyceilings.shared.prices

import kotlin.test.*

class PriceCsvCodecTest {
    @Test fun goldenIsStableAndPreservesQuotedUnicodeAndZero() {
        val records = PriceCsvCodec.decode(PRICE_CSV_GOLDEN.encodeToByteArray())
        assertEquals(listOf(CsvKind.GROUP, CsvKind.GROUP, CsvKind.ITEM), records.map { it.kind })
        assertEquals(listOf(2, 3, 4), records.map { it.number })
        assertEquals("", records.first().cells[4])
        assertEquals("Матеріали, профілі", records.last().groupName)
        assertEquals("=Профіль \"А\"\nрядок", records.last().title)
        assertEquals(0.0, csvPrice(records.last().cells.last()))
        assertContentEquals(PRICE_CSV_GOLDEN.encodeToByteArray(), PriceCsvCodec.encode(records.asSequence().map { it.cells }))
        assertEquals(records, PriceCsvCodec.decode(PRICE_CSV_GOLDEN.removePrefix("\uFEFF").replace("\r\n", "\n").encodeToByteArray()))
        assertTrue(PriceCsvCodec.decode(PRICE_CSV_GOLDEN.substringBefore("\r\n").encodeToByteArray()).isEmpty())
    }

    @Test fun formulaEscapeIsReversibleAndRejectsUnescapedFormulaCells() {
        val unsafe = listOf("=formula", " +text", "\tword", "\u0001 @name", "\r\nline", "-name", "＝fullwidth")
        for (text in unsafe) {
            assertNull(csvText(text))
            assertEquals("'$text", csvEscape(text))
            assertEquals(text, csvText(csvEscape(text)))
        }
        for (text in listOf("'Title", "''quoted", "'=literal", "  space", "line\r\nsecond", "", "Люстра")) {
            assertEquals(text, csvText(csvEscape(text)))
        }
        assertEquals("'edited", csvText("'edited"))
    }

    @Test fun wholeFileErrorsAndBounds() {
        val golden = PRICE_CSV_GOLDEN.encodeToByteArray()
        assertEquals(PriceCsvFormatError.ENCODING,
            assertFailsWith<PriceCsvFormatException> { PriceCsvCodec.decode(golden + 0xff.toByte()) }.reason)
        assertEquals(PriceCsvFormatError.SIZE,
            assertFailsWith<PriceCsvFormatException> { PriceCsvCodec.decode(ByteArray(PRICE_CSV_MAX_BYTES + 1)) }.reason)
        for ((input, error) in listOf(
            PRICE_CSV_GOLDEN.replace("UUID (v2)", "UUID (v1)") to PriceCsvFormatError.HEADER,
            PRICE_CSV_GOLDEN.replace("Тип запису", "Version") to PriceCsvFormatError.HEADER,
            PRICE_CSV_GOLDEN.replace("profile.demo\r\n", "profile.demo;extra\r\n") to PriceCsvFormatError.RECORD,
            PRICE_CSV_GOLDEN.replace("profile.demo\r\n", "\"profile.demo") to PriceCsvFormatError.QUOTING,
            PRICE_CSV_GOLDEN.replace("profile.demo\r\n", "\"profile.demo\"extra\r\n") to PriceCsvFormatError.QUOTING,
            PRICE_CSV_GOLDEN.replace("Порожня", "x".repeat(16 * 1024 + 1)) to PriceCsvFormatError.CELL
        )) assertEquals(error, assertFailsWith<PriceCsvFormatException> {
            PriceCsvCodec.decode(input.encodeToByteArray())
        }.reason)
        val short = PriceCsvCodec.decode(golden).first().cells
        assertEquals(PriceCsvFormatError.SIZE,
            assertFailsWith<PriceCsvFormatException> { PriceCsvCodec.encode(generateSequence { short }.take(50_001)) }.reason)
        val multibyte = short.toMutableList().apply { set(3, "ї".repeat(8193)) }
        assertEquals(PriceCsvFormatError.CELL,
            assertFailsWith<PriceCsvFormatException> { PriceCsvCodec.encode(sequenceOf(multibyte)) }.reason)
    }

    @Test fun recognizesReorderedBilingualColumnsBothDelimitersAndBlankLines() {
        val rows = PriceCsvCodec.decode(
            ("Price,UUID (v2),Тип запису,Ignored\r\n" +
                "\r\n\"12,50\",bbbb0000-0000-4000-8000-000000000001,Item,whatever\r\n").encodeToByteArray(),
            requirePrice = true)
        val row = rows.single()
        assertEquals(3, row.number)
        assertEquals(CsvKind.ITEM, row.kind)
        assertEquals(12.5, csvPrice(row.cells[13]))
        val source = PriceCsvCodec.decode(PRICE_CSV_GOLDEN.encodeToByteArray())
        val english = PriceCsvCodec.encode(source.asSequence().map { it.cells }, language = PriceCsvLanguage.EN)
        assertEquals(source.map { it.cells }, PriceCsvCodec.decode(english).map { it.cells })
        assertTrue(english.decodeToString().contains("Record type;Category;Item name;Price"))
        assertFailsWith<PriceCsvFormatException> {
            PriceCsvCodec.decode("Тип запису;UUID (v2);Price;Ціна\n".encodeToByteArray())
        }
        assertFailsWith<PriceCsvFormatException> {
            PriceCsvCodec.decode("Тип запису;UUID (v2)\n".encodeToByteArray(), requirePrice = true)
        }
    }

    @Test fun pricesUseExactEditorPrecisionWithoutGroupingOrRounding() {
        assertEquals(0.0, csvPrice("0"))
        assertEquals(12.05, csvPrice("12,05"))
        assertEquals(999999999.99, csvPrice("999999999.99"))
        for (value in listOf("", "1 ", " 1", "1 000", "1E2", "1.005", "-1", "NaN", "1000000000", "1,234.50", "+1")) {
            assertNull(csvPrice(value), value)
        }
    }
}
