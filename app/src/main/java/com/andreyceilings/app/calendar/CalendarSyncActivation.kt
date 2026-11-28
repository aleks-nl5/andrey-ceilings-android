package com.andreyceilings.app.calendar

import androidx.work.WorkInfo

import com.andreyceilings.shared.calendar.CalendarIntegrationSnapshot
import com.andreyceilings.shared.calendar.CalendarSyncRule
import com.andreyceilings.shared.calendar.CalendarWork

internal fun CalendarSyncRule.deviceToken() = "${key.deviceKey()}/${if (following) "series" else "occurrence"}"

internal fun syncAllowed(snapshot: CalendarIntegrationSnapshot, work: CalendarWork, suspendedRules: Set<String>): Boolean =
    snapshot.managed(work) && snapshot.syncRule(work.key)?.deviceToken() !in suspendedRules

internal fun reconcileSyncCandidate(allowed: Boolean, leftHistory: Boolean, activeMapping: Boolean): Boolean =
    allowed && (!leftHistory || activeMapping)

// A running worker may already have read the previous state. Keep one successor;
// an ENQUEUED/BLOCKED worker has not taken its next projection yet.
internal fun needsCalendarSyncSuccessor(states: List<WorkInfo.State>): Boolean =
    states.none { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
