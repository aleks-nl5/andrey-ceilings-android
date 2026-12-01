package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

internal fun verifyCalculatorPreferencesSchema(driver: SqlDriver, version: Long) {
    val definition = driver.executeQuery(null,
        "SELECT sql FROM sqlite_master WHERE name = 'calculator_preferences'",
        { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null) }, 0)
        .value?.replace(Regex("\\s+"), " ")?.trim()?.removeSuffix(";")
    if (version < 31L) {
        check(definition == null) { "Unexpected calculator preferences schema" }
        return
    }
    check(definition == """
        CREATE TABLE calculator_preferences (
            singleton INTEGER NOT NULL PRIMARY KEY CHECK(singleton = 1),
            screenDrawing INTEGER NOT NULL CHECK(screenDrawing IN (0, 1)),
            pdfDrawing INTEGER NOT NULL CHECK(pdfDrawing IN (0, 1)),
            detailedText INTEGER NOT NULL CHECK(detailedText IN (0, 1))
        )
    """.trimIndent().replace(Regex("\\s+"), " ")) { "Invalid calculator preferences schema" }
    val invalid = driver.executeQuery(null, """
        SELECT count(*) FROM calculator_preferences
          WHERE singleton != 1
            OR typeof(screenDrawing) != 'integer' OR screenDrawing NOT IN (0, 1)
            OR typeof(pdfDrawing) != 'integer' OR pdfDrawing NOT IN (0, 1)
            OR typeof(detailedText) != 'integer' OR detailedText NOT IN (0, 1)
    """.trimIndent(), { cursor ->
        check(cursor.next().value)
        QueryResult.Value(cursor.getLong(0))
    }, 0).value
    check(invalid == 0L) { "Invalid calculator preferences" }
}
