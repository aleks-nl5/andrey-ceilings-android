package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import org.kotlincrypto.hash.sha2.SHA256

internal fun verifyDocumentSettingsStructure(driver: SqlDriver) {
    val definitions = driver.executeQuery(null, """
        SELECT sql FROM sqlite_master WHERE name GLOB 'issuer_*' OR name GLOB 'document_*' ORDER BY name
    """.trimIndent(), { cursor ->
        QueryResult.Value(buildList {
            while (cursor.next().value) {
                add(checkNotNull(cursor.getString(0)).replace(Regex("\\s+"), " ").trim().removeSuffix(";"))
            }
        })
    }, 0).value
    val digest = SHA256().digest(definitions.joinToString("\n").encodeToByteArray()).toHexString()
    check(digest == "bd7f2187c25ad738dec0b869162b742e2e8c3ca934a57bd4d9117d2e06a12dbd") { "Invalid document settings schema" }
}
