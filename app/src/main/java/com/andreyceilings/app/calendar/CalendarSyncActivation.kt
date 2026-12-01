package com.andreyceilings.app.calendar

import androidx.work.WorkInfo

import com.andreyceilings.shared.calendar.CalendarIntegrationSnapshot
import com.andreyceilings.shared.calendar.CalendarSyncRule
import com.andreyceilings.shared.calendar.CalendarWork

internal fun CalendarSyncRule.deviceToken() = "${key.deviceKey()}/${if (following) "series" else "occurrence"}"

/** Legacy device state is only a fallback for rules without portable evidence. */
internal fun CalendarDeviceState.legacySuspendedRules(snapshot: CalendarIntegrationSnapshot): Set<CalendarSyncRule> {
    val legacy = values("sync_suspended").isNotEmpty()
    val activated = values("activated_legacy_rules")
    val manual = values("manual_after_disable")
    return snapshot.enabledSyncRules().filterTo(mutableSetOf()) { rule ->
        if (legacy) rule.deviceToken() !in activated && (rule.following || rule.key.deviceKey() !in manual)
        else rule.deviceToken() in suspendedRules ||
            // An old backup on a different device cannot prove whether an explicit
            // ON was previously suspended by global disable. Fail closed until enable.
            (paused && destination == null && !snapshot.settings.syncEnabled)
    }
}

internal fun CalendarDeviceState.effectiveSuspendedRules(snapshot: CalendarIntegrationSnapshot): Set<String> {
    val legacy = legacySuspendedRules(snapshot)
    return snapshot.enabledSyncRules().filter {
        snapshot.syncRuleIntents[it] ?: (it in legacy)
    }.mapTo(mutableSetOf()) { it.deviceToken() }
}

internal fun syncAllowed(snapshot: CalendarIntegrationSnapshot, work: CalendarWork, suspendedRules: Set<String>): Boolean =
    snapshot.managed(work) && snapshot.syncRule(work.key)?.let { rule ->
        snapshot.syncRuleIntents[rule] ?: (rule.deviceToken() in suspendedRules)
    } != true

internal fun reconcileSyncCandidate(allowed: Boolean, leftHistory: Boolean, activeMapping: Boolean): Boolean =
    allowed && (!leftHistory || activeMapping)

// A running worker may already have read the previous state. Keep one successor;
// an ENQUEUED/BLOCKED worker has not taken its next projection yet.
internal fun needsCalendarSyncSuccessor(states: List<WorkInfo.State>): Boolean =
    states.none { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
