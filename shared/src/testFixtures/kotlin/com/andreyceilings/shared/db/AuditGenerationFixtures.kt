package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/** Fixture helper for creating a real pre-v32 schema from the generated one. */
internal fun removeAuditGenerationSchema(driver: SqlDriver) {
    val objects = driver.executeQuery(null, """
        SELECT type, name FROM sqlite_master WHERE name GLOB 'audit_v3[2345]_*'
        ORDER BY CASE WHEN type = 'trigger' THEN 0 ELSE 1 END, name
    """.trimIndent(), { cursor ->
        QueryResult.Value(buildList {
            while (cursor.next().value) add(checkNotNull(cursor.getString(0)) to checkNotNull(cursor.getString(1)))
        })
    }, 0).value
    for ((type, name) in objects) {
        check(type == "trigger" || type == "table" || type == "index")
        check(name.matches(Regex("audit_v3[2345]_[A-Za-z0-9_]+")))
        driver.execute(null, "DROP $type $name", 0)
    }
}
