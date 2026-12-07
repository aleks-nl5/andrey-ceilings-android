package com.andreyceilings.shared.objects

import com.andreyceilings.shared.estimate.ConsolidatedDiscount
import com.andreyceilings.shared.estimate.EstimateWorkflowStatus
import com.andreyceilings.shared.estimate.consolidatedAmounts
import com.andreyceilings.shared.livepricing.PricingMath
import com.andreyceilings.shared.livepricing.PricingOverflow
import com.andreyceilings.shared.money.EstimateCurrency

internal data class ProjectQuoteCandidate(
    val ceilingId: Long,
    val status: String,
    val currency: String,
    val finalCents: Long,
    val ceilingUuid: String = "",
    val revisionUuid: String = ""
)

internal data class CeilingQuoteSummary(val finalCents: Long, val status: EstimateWorkflowStatus,
    val currency: String = EstimateCurrency.DEFAULT)

internal data class ProjectQuoteSummary(
    val ceilings: Map<Long, CeilingQuoteSummary>,
    val unavailableCeilings: Set<Long>,
    val approvedByCurrency: Map<String, Long>,
    val approvedUnavailable: Boolean,
    val hasApprovedQuote: Boolean = approvedByCurrency.isNotEmpty()
) {
    val approvedCents: Long? get() = approvedByCurrency.values.singleOrNull()
}

internal data class ApprovedConsolidatedFinance(
    val finalCents: Long,
    val members: Map<String, String>,
    val discount: ConsolidatedDiscount?,
    val valid: Boolean,
    val currency: String = EstimateCurrency.DEFAULT
)

internal fun projectQuoteSummary(
    candidates: List<ProjectQuoteCandidate>,
    consolidated: ApprovedConsolidatedFinance? = null
): ProjectQuoteSummary {
    val ceilings = mutableMapOf<Long, CeilingQuoteSummary>()
    val unavailable = mutableSetOf<Long>()
    val approved = mutableMapOf<String, Long>()
    consolidated?.let { approved[it.currency] = it.finalCents }
    val covered = consolidated?.members.orEmpty()
    val matched = mutableMapOf<String, Long>()
    var approvedUnavailable = consolidated?.let { !it.valid || !EstimateCurrency.supports(it.currency) } == true
    for ((ceilingId, rows) in candidates.groupBy { it.ceilingId }) {
        // Unknown approval due to missing/malformed metadata is not a losing candidate.
        // A legitimate historical null status retains its existing selection semantics.
        if (rows.any { it.status == "INVALID_WORKFLOW" }) {
            unavailable.add(ceilingId)
            approvedUnavailable = true
            continue
        }
        val approvedRows = rows.filter { it.status == EstimateWorkflowStatus.APPROVED.name }
        val eligible = rows.filter { it.status != EstimateWorkflowStatus.REJECTED.name }
        val selected = if (approvedRows.isEmpty()) eligible.singleOrNull() else approvedRows.singleOrNull()
        val status = EstimateWorkflowStatus.entries.firstOrNull { it.name == selected?.status }
        val cents = selected?.finalCents
        if (eligible.isEmpty()) continue
        if (selected == null || status == null || cents == null || cents < 0 || !EstimateCurrency.supports(selected.currency)) {
            unavailable.add(ceilingId)
            if (approvedRows.isNotEmpty() || status == null) approvedUnavailable = true
            continue
        }
        ceilings[ceilingId] = CeilingQuoteSummary(cents, status, selected.currency)
        if (status == EstimateWorkflowStatus.APPROVED) {
            val expected = covered[selected.ceilingUuid]
            if (expected != null) {
                if (expected == selected.revisionUuid && selected.currency == consolidated?.currency) matched[selected.ceilingUuid] = cents
                continue
            }
            try {
                approved[selected.currency] = PricingMath.add(approved[selected.currency] ?: 0L, cents)
            } catch (_: PricingOverflow) {
                approvedUnavailable = true
            }
        }
    }
    if (consolidated != null) {
        val expectedPayable = try {
            consolidated.discount?.let { consolidatedAmounts(matched.values.toList(), it)?.finalCents }
        } catch (_: PricingOverflow) {
            null
        }
        if (matched.keys != covered.keys || expectedPayable != consolidated.finalCents) approvedUnavailable = true
    }
    return ProjectQuoteSummary(
        ceilings, unavailable, if (approvedUnavailable) emptyMap() else approved.entries.sortedBy { it.key }.associate { it.toPair() }, approvedUnavailable,
        consolidated != null || candidates.any { it.status == EstimateWorkflowStatus.APPROVED.name }
    )
}
