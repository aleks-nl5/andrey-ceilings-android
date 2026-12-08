package com.andreyceilings.app.calendar

import android.content.Context
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.db.ProductionDatabaseGate
import com.andreyceilings.shared.calendar.CalendarStore

internal fun <T> withCalendarEffects(
    context: Context,
    isolatedStore: CalendarStore? = null,
    expectedSession: CeilingsDatabase? = null,
    effect: CalendarStore.IntegrationAccess.() -> T,
): T = ProductionDatabaseGate.calendarEffects {
    val store = isolatedStore ?: (expectedSession ?: CeilingsDatabase.get(context)).let { database ->
        // Never open/reuse a replacement database to validate an old Activity intent.
        if (expectedSession != null) {
            check(CeilingsDatabase.isCurrentSession(database)) { "Calendar session changed" }
            check(!database.deferredAudit.readStatusForAdmission().restricted) { "Database integrity restriction" }
        } else check(!database.database.deferredAuditQueries.isRestricted().executeAsOne()) { "Database integrity restriction" }
        database.objectsClientsStore.calendar
    }
    store.atIntegrationBoundary(effect)
}
