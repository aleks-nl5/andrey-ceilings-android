package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.db.requireIntegrityAdmission

import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.measurement.*
import kotlinx.serialization.encodeToString
import kotlinx.datetime.LocalDate

/** Typed expected failures stay in the preview; unexpected SQL errors roll back the outer transaction. */
class IndividualEstimateSaveFailure(val reason: Reason) : IllegalStateException(reason.name) {
    enum class Reason { INVALID_COMMAND, STALE_SOURCE, STALE_CATALOG, NOT_READY, ACK_REQUIRED, OPERATION_CONFLICT, NUMBER_POLICY, NUMBER_COLLISION, SEQUENCE_EXHAUSTED, STALE_REVISION, STALE_STATUS, VERSION_EXHAUSTED, SERIES_EXISTS, DUPLICATE_CONTENT, UNAVAILABLE }
}

/** Extension of the existing canonical series repository, using its counter and immutable history. */
internal fun ImmutableEstimateRepository.saveIndividual(
    database: PrototypeDatabase, request: IndividualEstimateSaveRequest, issueDate: LocalDate?, now: Long, target: IndividualRevisionTarget? = null
): CreatedEstimateSeries = database.transactionWithResult {
    fun fail(reason: IndividualEstimateSaveFailure.Reason): Nothing = throw IndividualEstimateSaveFailure(reason)
    // SQLite writer lock is claimed before receipt/source/settings reads. The host has already
    // registered this operation; Android's outer transaction owns the physical restore lease.
    database.priceGroupsQueries.claimCatalogWrite()
    database.requireIntegrityAdmission()
    if (!isEstimateUuid(request.operationUuid) || !isEstimateUuid(request.sessionId) || request.projectId <= 0 ||
        validEstimateTitle(request.title) != request.title || now <= 0 || target == null && (issueDate == null || issueDate.year !in 1000..9999))
        fail(IndividualEstimateSaveFailure.Reason.INVALID_COMMAND)
    val q = database.frozenEstimateQueries
    val revisions = database.frozenRevisionQueries
    val command = if (target == null) frozenEstimateJson.encodeToString(request)
        else frozenEstimateJson.encodeToString(AppendIndividualRevisionRequest(target, request))
    if (database.estimateIssuanceQueries.selectIssuanceReceipt(request.operationUuid).executeAsOneOrNull() != null ||
        database.consolidatedQuotesQueries.receipt(request.operationUuid).executeAsOneOrNull() != null)
        fail(IndividualEstimateSaveFailure.Reason.OPERATION_CONFLICT)
    if (target != null && q.selectEstimateSaveReceipt(request.operationUuid).executeAsOneOrNull() != null ||
        target == null && revisions.selectRevisionReceipt(request.operationUuid).executeAsOneOrNull() != null)
        fail(IndividualEstimateSaveFailure.Reason.OPERATION_CONFLICT)
    if (target != null) revisions.selectRevisionReceipt(request.operationUuid).executeAsOneOrNull()?.let { receipt ->
        if (receipt.command != command) fail(IndividualEstimateSaveFailure.Reason.OPERATION_CONFLICT)
        val existing = checkNotNull(series(receipt.seriesUuid))
        requireFrozen(historicalIndividual(receipt.seriesUuid, receipt.revisionUuid))
        return@transactionWithResult CreatedEstimateSeries(existing.seriesUuid, existing.documentNumber, receipt.revisionUuid, existing.localSequence)
    }
    q.selectEstimateSaveReceipt(request.operationUuid).executeAsOneOrNull()?.let { receipt ->
        if (receipt.command != command) fail(IndividualEstimateSaveFailure.Reason.OPERATION_CONFLICT)
        val existing = checkNotNull(series(receipt.seriesUuid))
        requireFrozen(historicalIndividual(receipt.seriesUuid, receipt.revisionUuid))
        return@transactionWithResult CreatedEstimateSeries(existing.seriesUuid, existing.documentNumber,
            receipt.revisionUuid, existing.localSequence)
    }
    val resuming = target?.expectedSeriesDeletedAt
    val previous = target?.let { t ->
        if (!isEstimateUuid(t.seriesUuid) || !isEstimateUuid(t.expectedLatestRevisionUuid) ||
            !isEstimateUuid(t.parentUuid) || t.expectedVersion <= 0 || t.expectedStatusVersion <= 0 ||
            (t.historicalHead != null && t.parentVersion <= t.expectedVersion) || (resuming != null && resuming <= 0))
            fail(IndividualEstimateSaveFailure.Reason.INVALID_COMMAND)
        val root = series(t.seriesUuid) ?: fail(IndividualEstimateSaveFailure.Reason.UNAVAILABLE)
        if (root.projectId != request.projectId || root.measurementUuid != request.selection.measurementUuid)
            fail(IndividualEstimateSaveFailure.Reason.INVALID_COMMAND)
        if (root.deletedAt != resuming) fail(IndividualEstimateSaveFailure.Reason.STALE_REVISION)
        if (t.openedRevisionUuid != null && exactIndividual(t.seriesUuid, t.openedRevisionUuid) == null)
            fail(IndividualEstimateSaveFailure.Reason.UNAVAILABLE)
        val latest = latestIndividual(t.seriesUuid)
        val historicalHead = database.estimateHistoryQueries.selectLatestEstimateRevision(t.seriesUuid).executeAsOneOrNull()
        if (historicalHead == null || historicalHead.revisionUuid != t.parentUuid || historicalHead.versionNumber != t.parentVersion)
            fail(IndividualEstimateSaveFailure.Reason.STALE_REVISION)
        if (t.parentVersion == Long.MAX_VALUE) fail(IndividualEstimateSaveFailure.Reason.VERSION_EXHAUSTED)
        val frozen = if (resuming != null) {
            if (latest != null || t.historicalHead != null || t.openedRevisionUuid != null ||
                revisions.selectIndividualSeriesForCeiling(request.projectId, request.selection.measurementUuid)
                    .executeAsList() != listOf(t.seriesUuid))
                fail(IndividualEstimateSaveFailure.Reason.STALE_REVISION)
            historicalIndividual(t.seriesUuid, t.expectedLatestRevisionUuid)
        } else {
            if (latest == null || latest.revisionUuid != t.expectedLatestRevisionUuid || latest.versionNumber != t.expectedVersion)
                fail(IndividualEstimateSaveFailure.Reason.STALE_REVISION)
            latest
        } ?: fail(IndividualEstimateSaveFailure.Reason.UNAVAILABLE)
        if (frozen.statusVersion != t.expectedStatusVersion) fail(IndividualEstimateSaveFailure.Reason.STALE_STATUS)
        if (t.parentUuid != frozen.revisionUuid) requireFrozen(historicalIndividual(t.seriesUuid, t.parentUuid))
        frozen
    }
    val selection = request.selection
    val read = LivePricingReader(database).readInTransaction(request.projectId, selection.measurementUuid,
        selection.basisSourceSignature, selection.basisCatalogSignature)
    if (read is PricingReadResult.Unavailable) fail(when (read.problem) {
        PricingProblemCode.STALE_SOURCE -> IndividualEstimateSaveFailure.Reason.STALE_SOURCE
        PricingProblemCode.STALE_CATALOG -> IndividualEstimateSaveFailure.Reason.STALE_CATALOG
        else -> IndividualEstimateSaveFailure.Reason.UNAVAILABLE
    })
    read as PricingReadResult.Loaded
    val roles = BusinessRoleBindings(read.source.signature, read.source.elements.mapNotNull { e -> e.businessRole?.let { e.uuid to it } }.toMap())
    val live = LivePricingEngine.buildPreview(read.source, read.catalog, roles, selection.compositionUuid,
        request.overrides, selection.scopeSignature)
    val preview = IndividualEstimatePricing.previewSelection(selection, live)
    if (!preview.canFinalizeFull && !preview.canRequestPartialAcknowledgement) fail(IndividualEstimateSaveFailure.Reason.NOT_READY)
    val discount = QuoteDiscount.parse(request.discountText, request.expectedAmounts.discountMode)
        ?: fail(IndividualEstimateSaveFailure.Reason.INVALID_COMMAND)
    val amounts = QuoteDiscount.calculate(preview.selectedIncludedTotalCents, discount)
        ?: fail(IndividualEstimateSaveFailure.Reason.INVALID_COMMAND)
    val currency = read.catalog.currency
    val issuer = com.andreyceilings.shared.profile.IssuerProfileRepository(database)
    val issuerDigest = read.issuerDigest
    issuerDigest?.let { issuer.snapshot(it) }
    val fingerprint = quoteSaveFingerprint(request.sessionId, preview.signature, request.discountText, amounts,
        currency, issuerDigest)
    if (amounts != request.expectedAmounts || fingerprint != request.expectedFingerprint)
        fail(IndividualEstimateSaveFailure.Reason.STALE_SOURCE)
    val omissions = preview.excluded.filter { it.bucket == PricingBucket.CONFIRMED }
    if (omissions != request.expectedOmissions || preview.isPartial && request.acknowledgedFingerprint != fingerprint)
        fail(IndividualEstimateSaveFailure.Reason.ACK_REQUIRED)
    // Reject overrides of omitted/unavailable lines, even when the pure pricing layer didn't use them.
    val included = preview.included.filter { it.selectedForDocument }.map { it.line }
    if (request.overrides.any { override -> included.none { it.elementUuid == override.measurementElementUuid } })
        fail(IndividualEstimateSaveFailure.Reason.INVALID_COMMAND)
    val m = checkNotNull(MeasurementRepository(database).findByUuid(selection.measurementUuid))
    val project = checkNotNull(ProjectRepository(database).find(request.projectId))
    // Freeze category identity and title under the same writer lock as prices and rows.
    val groups = PriceGroupRepository(database)
    val catalogItems = read.catalog.items.associateBy { it.uuid }
    val categories = included.associate { line ->
        val item = checkNotNull(catalogItems[line.catalogItemUuid])
        val group = checkNotNull(groups.find(item.groupUuid))
        check(group.updatedAt == item.groupUpdatedAt)
        line.catalogItemUuid to FrozenPriceCategory(item.groupUuid, group.name)
    }
    val original = previous?.frozen?.takeIf { resuming == null }
    if (original != null && original.title == request.title && original.amounts == amounts &&
        original.currency == currency && original.issuerDigest == issuerDigest &&
        QuoteDiscount.parse(original.discountText, original.amounts.discountMode) == discount &&
        original.source.projectTitle == project.title && original.source.measurementName == m.name &&
        original.source.metadata["notes"].orEmpty() == m.notes &&
        original.omissions.toSet() == omissions.toSet() &&
        original.rows.map { it.line }.toSet() == included.toSet() &&
        original.rows.all { it.category == null || it.category == categories[it.line.catalogItemUuid] } &&
        !original.hasMeasurementDrift(read.source)
    ) fail(IndividualEstimateSaveFailure.Reason.DUPLICATE_CONTENT)
    val source = FrozenIndividualSource(project.uuid, project.title, m.uuid, m.name, m.drawingJson,
        mapOf("shape" to m.shape, "lengthMeters" to m.lengthMeters.toString(), "widthMeters" to m.widthMeters.toString(),
            "areaSquareMeters" to m.areaSquareMeters.toString(), "perimeterMeters" to m.perimeterMeters.toString(),
            "notes" to m.notes, "createdAt" to m.createdAt.toString(), "updatedAt" to m.updatedAt.toString()),
        read.source.versions, read.source.elements, read.source.points, read.source.lines, read.source.areas,
        database.livePricingQueries.selectPricingWalls(m.uuid).executeAsList().map { w ->
            mapOf("uuid" to w.uuid, "ordinal" to w.ordinal.toString(), "ax" to w.ax.toString(), "ay" to w.ay.toString(),
                "bx" to w.bx.toString(), "by" to w.by_.toString(), "geometryVersion" to w.geometryVersion.toString(), "active" to w.active.toString()) },
        database.livePricingQueries.selectPricingReceipts(m.uuid).executeAsList().map { r ->
            mapOf("uuid" to r.uuid, "expectedUpdatedAt" to r.expectedUpdatedAt.toString(), "payload" to r.payload,
                "createdAt" to r.createdAt.toString(), "measurementVersion" to r.measurementVersion.toString(),
                "pointVersions" to r.pointVersions.orEmpty(), "elementVersions" to r.elementVersions.orEmpty(),
                "lineVersions" to r.lineVersions.orEmpty(), "areaVersions" to r.areaVersions.orEmpty()) })
    if (target == null && revisions.selectIndividualSeriesForCeiling(
            request.projectId, request.selection.measurementUuid).executeAsList().isNotEmpty()
    ) fail(IndividualEstimateSaveFailure.Reason.SERIES_EXISTS)
    val history = database.estimateHistoryQueries
    fun persist(created: CreatedEstimateSeries, policy: EstimateNumberPolicy, publicNumber: String): CreatedEstimateSeries {
        require(database.consolidatedQuotesQueries.revision(created.initialRevisionUuid).executeAsOneOrNull() == null)
        val version = if (target == null) 1L else target.parentVersion + 1
        val rule = "individual-quote-v5"
        val frozen = FrozenIndividualEstimate(currency = currency, issuerDigest = issuerDigest,
            revisionIdentity = target?.let { FrozenRevisionIdentity(it.seriesUuid, created.initialRevisionUuid, version, it.parentUuid) }, title = request.title, source = source, sourceSignature = read.source.signature,
            catalogSignature = read.catalog.signature, scopeSignature = selection.scopeSignature, compositionUuid = selection.compositionUuid,
            sessionId = request.sessionId, discountText = request.discountText, previewSignature = preview.signature,
            fingerprint = fingerprint, acknowledgedFingerprint = request.acknowledgedFingerprint, partial = preview.isPartial,
            omissions = omissions, rows = included.map { FrozenIndividualLine(newRecordUuid(), it, categories.getValue(it.catalogItemUuid)) }, amounts = amounts,
            numberPolicy = policy, publicNumber = publicNumber)
        val payload = frozen.encode()
        // These REAL values support legacy history tools only. All P4C1 reads use the exact frozen table.
        if (resuming != null) {
            // Whole-series deletion in older builds only marked the series. Preserve every
            // old version’s invisibility before lifting that marker.
            revisions.preserveDeletedSeriesRevisions(resuming, created.seriesUuid)
            if (revisions.resumeDeletedIndividualSeries(created.seriesUuid, resuming).executeAsOneOrNull() == null)
                fail(IndividualEstimateSaveFailure.Reason.STALE_STATUS)
        }
        history.insertImmutableEstimateRevision(created.initialRevisionUuid, created.seriesUuid, target?.parentUuid, version, now,
            m.drawingJson, payload, read.source.geometry.precisionStepMeters, rule, currency,
            frozen.rounding, amounts.finalCents.toDouble() / 100)
        if (target == null) {
            q.insertFrozenV1(created.initialRevisionUuid, payload, amounts.subtotalCents, amounts.discountBasisPoints.toLong(), amounts.discountCents, amounts.finalCents)
            q.insertEstimateWorkflow(created.seriesUuid, now) // Legacy archive; never used for active revision status.
            database.revisionWorkflowQueries.insertRevisionChoice(created.seriesUuid)
            q.insertEstimateSaveReceipt(request.operationUuid, command, created.seriesUuid, created.initialRevisionUuid)
        } else {
            revisions.insertFrozenRevision(created.initialRevisionUuid, payload, amounts.subtotalCents, amounts.discountBasisPoints.toLong(), amounts.discountCents, amounts.finalCents)
            revisions.insertRevisionReceipt(request.operationUuid, command, created.seriesUuid, created.initialRevisionUuid)
        }
        issuer.bindRevision(created.initialRevisionUuid, issuerDigest, consolidated = false)
        database.revisionWorkflowQueries.insertRevisionWorkflow(created.initialRevisionUuid, now)
        return created
    }
    if (target == null) {
        issueIndividual(request.projectId, m.uuid, checkNotNull(issueDate), now) { number ->
            persist(CreatedEstimateSeries(number.seriesUuid, number.documentNumber, newRecordUuid(), number.sequence),
                number.policy, number.publicNumber)
        }
    } else {
        val root = checkNotNull(series(target.seriesUuid))
        val frozenRoot = checkNotNull(previous).frozen
        persist(CreatedEstimateSeries(root.seriesUuid, root.documentNumber, newRecordUuid(), root.localSequence),
            frozenRoot.numberPolicy, frozenRoot.publicNumber)
    }
}
