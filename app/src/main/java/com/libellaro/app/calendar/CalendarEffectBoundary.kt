package com.libellaro.app.calendar

import android.content.Context
import com.libellaro.app.data.db.CeilingsDatabase
import com.libellaro.app.data.db.ProductionDatabaseGate
import com.libellaro.app.data.db.StartupDatabaseOpenPurpose
import com.libellaro.shared.calendar.CalendarStore

internal fun <T> withCalendarEffects(
    context: Context,
    purpose: StartupDatabaseOpenPurpose,
    isolatedStore: CalendarStore? = null,
    expectedSession: CeilingsDatabase? = null,
    effect: CalendarStore.IntegrationAccess.() -> T,
): T = ProductionDatabaseGate.calendarEffects {
    require(purpose == StartupDatabaseOpenPurpose.CALENDAR_REMINDER || purpose == StartupDatabaseOpenPurpose.SYSTEM_CALENDAR)
    val store = isolatedStore ?: (expectedSession ?: CeilingsDatabase.getForNativeEffect(context, purpose)).let { database ->
        // Never open/reuse a replacement database to validate an old Activity intent.
        check(CeilingsDatabase.isCurrentSession(database)) { "Calendar session changed" }
        check(!database.deferredAudit.readStatusForAdmission().restricted) { "Database integrity restriction" }
        database.objectsClientsStore.calendar
    }
    store.atIntegrationBoundary(effect)
}
