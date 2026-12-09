package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.db.requireIntegrityAdmission
import com.andreyceilings.shared.db.observeIntegrityRead
import com.andreyceilings.shared.db.newRecordUuid
import com.andreyceilings.shared.money.EstimateCurrency
import com.andreyceilings.shared.profile.IssuerProfileRepository
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.encodeToString

internal class ConsolidatedEstimateRepository(private val database: PrototypeDatabase) {
    private val quotes = database.consolidatedQuotesQueries
    private val individual = ImmutableEstimateRepository(database)
    private val business = database.businessSchemaQueries
    private val issuance = database.estimateIssuanceQueries
    private val issuer = IssuerProfileRepository(database)

    fun head(projectId: Long) = quotes.seriesForProject(projectId).executeAsOneOrNull()?.let {
        quotes.head(it).executeAsOne().revisionUuid
    }

    fun save(command: ConsolidatedSave, date: LocalDate, now: Long): ConsolidatedRevisionIdentity = write {
        require(isEstimateUuid(command.operationUuid) && isEstimateUuid(command.projectUuid) && now > 0)
        require(validEstimateTitle(command.draft.title) == command.draft.title)
        val encodedCommand = frozenEstimateJson.encodeToString(command)
        quotes.receipt(command.operationUuid).executeAsOneOrNull()?.let {
            if (it.command != encodedCommand) throw ConsolidatedConflict()
            val saved = read(it.revisionUuid, historical = true) ?: throw ConsolidatedConflict()
            return@write saved.frozen.identity()
        }
        with(command.operationUuid) {
            require(issuance.selectIssuanceReceipt(this).executeAsOneOrNull() == null &&
                database.frozenEstimateQueries.selectEstimateSaveReceipt(this).executeAsOneOrNull() == null &&
                database.frozenRevisionQueries.selectRevisionReceipt(this).executeAsOneOrNull() == null)
        }
        val project = business.selectProjectById(command.projectId).executeAsOneOrNull()
            ?.takeIf { it.uuid == command.projectUuid } ?: throw ConsolidatedConflict()
        val series = quotes.seriesForProject(project.id).executeAsOneOrNull()
        val head = series?.let { quotes.head(it).executeAsOne() }
        if (head?.revisionUuid != command.expectedHead || head?.versionNumber == Long.MAX_VALUE) {
            throw ConsolidatedConflict()
        }
        head?.let { requireFrozen(read(it.revisionUuid, historical = true)) }
        if (command.basedOn != null) {
            val base = read(command.basedOn) ?: throw ConsolidatedConflict()
            require(base.frozen.seriesUuid == series)
        }
        val issuerDigest = issuer.currentDigest()
        if (issuerDigest != command.expectedIssuerDigest) throw ConsolidatedConflict()
        issuerDigest?.let { issuer.snapshot(it) }
        val draftProof = draftProof(command.draft, issuerDigest)
        if (series != null && quotes.identicalDraft(series, draftProof).executeAsOneOrNull() != null) {
            throw DuplicateConsolidatedContent()
        }
        val sources = sourcesForWrite(project.id, project.uuid, command.draft.selection)
        val currency = sources.map { it.frozen.currency }.distinct().singleOrNull() ?: throw ConsolidatedConflict()
        val members = sources.zip(command.draft.selection) { saved, ref -> saved.member(ref) }
        val amounts = consolidatedAmounts(members.map { it.finalCents }, command.draft.discount)
            ?: throw ConsolidatedConflict()
        // Every admitted revision must be renderable from its frozen source.
        sources.forEach { FrozenEstimateDocument.from(it, null, TimeZone.UTC) }
        val revisionUuid = newRecordUuid()
        require(individual.revision(revisionUuid) == null)
        fun insert(seriesUuid: String): ConsolidatedRevisionIdentity {
            val number = issuance.selectReservation(seriesUuid).executeAsOne()
            check(number.estimateType == EstimateType.CONSOLIDATED.name && number.operationUuid == null)
            val frozen = FrozenConsolidatedEstimate(
                seriesUuid = seriesUuid, revisionUuid = revisionUuid, version = (head?.versionNumber ?: 0) + 1,
                parentRevisionUuid = head?.revisionUuid, projectUuid = project.uuid, projectTitle = project.title,
                projectAddress = project.address.takeIf(String::isNotBlank), issueDate = number.issueDate,
                publicNumber = number.publicNumber, createdAt = now, operationUuid = command.operationUuid,
                commandProof = consolidatedProof(encodedCommand), draft = command.draft, members = members,
                currency = currency, issuerDigest = issuerDigest, amounts = amounts
            )
            val payload = frozenEstimateJson.encodeToString(frozen)
            quotes.insertRevision(revisionUuid, seriesUuid, project.id, frozen.version, frozen.parentRevisionUuid,
                now, command.draft.title, amounts.finalCents, command.draft.discount.mode.name, command.draft.discount.value,
                payload, consolidatedProof(payload), revisionDraftProof(draftProof, revisionUuid), command.operationUuid, encodedCommand, currency)
            issuer.bindRevision(revisionUuid, issuerDigest, consolidated = true)
            members.forEachIndexed { position, member ->
                quotes.insertMember(revisionUuid, position.toLong(), member.ref.measurementUuid, member.ref.revisionUuid)
            }
            quotes.insertWorkflow(revisionUuid, project.id, now)
            return frozen.identity()
        }
        if (series != null) insert(series)
        else EstimateNumberAllocator(database).issue(EstimateType.CONSOLIDATED, date) { reservation ->
            quotes.insertSeries(reservation.seriesUuid, project.id)
            insert(reservation.seriesUuid)
        }
    }

    fun read(revisionUuid: String, historical: Boolean = false): SavedConsolidatedEstimate? =
        database.observeIntegrityRead(recheck = { readInTransaction(revisionUuid, historical, audit = true) }) {
            readInTransaction(revisionUuid, historical)
        }

    internal fun readForAudit(revisionUuid: String): SavedConsolidatedEstimate? =
        database.transactionWithResult { readInTransaction(revisionUuid, historical = true, audit = true) }

    private fun readInTransaction(revisionUuid: String, historical: Boolean, audit: Boolean = false): SavedConsolidatedEstimate? {
        if (!audit) database.requireIntegrityAdmission()
        val row = quotes.revision(revisionUuid).executeAsOneOrNull() ?: return null
        val workflow = requireFrozen(quotes.workflow(revisionUuid).executeAsOneOrNull())
        val project = requireFrozen(quotes.projectIdentity(row.projectId).executeAsOneOrNull())
        val status = validateFrozenValue { EstimateWorkflowStatus.valueOf(workflow.status) }
        checkFrozen(workflow.projectId == row.projectId && workflow.version > 0 && workflow.updatedAt > 0 &&
            (status != EstimateWorkflowStatus.APPROVED || workflow.deletedAt == null && project.deletedAt == null) &&
            (workflow.deletedAt == null || workflow.deletedAt > 0))
        if (!historical && (workflow.deletedAt != null || project.deletedAt != null)) return null
        val frozen = decode(row.payload, row.proof)
        val command = validateFrozenValue { frozenEstimateJson.decodeFromString<ConsolidatedSave>(row.command) }
        val reservation = requireFrozen(issuance.selectReservation(row.seriesUuid).executeAsOneOrNull())
        validateFrozenValue {
            verifyFrozenReservation(reservation.seriesUuid, reservation.issueDate, reservation.issueYear,
                reservation.policy, reservation.sequence, reservation.publicNumber)
        }
        checkFrozen(quotes.seriesForProject(row.projectId).executeAsOneOrNull() == row.seriesUuid &&
            (row.versionNumber == 1L) == (row.parentRevisionUuid == null) &&
            row.versionNumber > 0 && row.createdAt > 0 && individual.revision(revisionUuid) == null &&
            database.frozenRevisionQueries.documentOperationUses(row.operationUuid).executeAsOne() == 1L)
        checkFrozen(frozen.revisionUuid == row.revisionUuid && frozen.seriesUuid == row.seriesUuid &&
            isEstimateUuid(frozen.revisionUuid) && isEstimateUuid(frozen.operationUuid) &&
            isEstimateUuid(frozen.projectUuid) && frozen.version == row.versionNumber &&
            frozen.parentRevisionUuid == row.parentRevisionUuid && frozen.createdAt == row.createdAt &&
            frozen.draft.title == row.title && validEstimateTitle(row.title) == row.title &&
            frozen.amounts.finalCents == row.finalCents && frozen.currency == row.currency &&
            frozen.draft.discount.mode.name == row.discountMode && frozen.draft.discount.value == row.discountValue &&
            frozen.operationUuid == row.operationUuid && command.operationUuid == row.operationUuid &&
            frozen.commandProof == consolidatedProof(row.command) &&
            validRevisionDraftProof(row.draftProof, frozen) &&
            command.projectId == row.projectId &&
            command.projectUuid == frozen.projectUuid && command.draft == frozen.draft &&
            command.expectedIssuerDigest == frozen.issuerDigest &&
            command.expectedHead == row.parentRevisionUuid &&
            reservation.estimateType == EstimateType.CONSOLIDATED.name && reservation.operationUuid == null &&
            reservation.publicNumber == frozen.publicNumber && reservation.issueDate == frozen.issueDate &&
            project.uuid == frozen.projectUuid)
        issuer.verifyRevision(revisionUuid, frozen.issuerDigest, consolidated = true)
        row.parentRevisionUuid?.let {
            val parent = requireFrozen(quotes.revision(it).executeAsOneOrNull())
            checkFrozen(parent.seriesUuid == row.seriesUuid && parent.versionNumber == row.versionNumber - 1)
        }
        command.basedOn?.let {
            val base = requireFrozen(quotes.revision(it).executeAsOneOrNull())
            val baseDocument = decode(base.payload, base.proof)
            checkFrozen(baseDocument.revisionUuid == base.revisionUuid && baseDocument.seriesUuid == base.seriesUuid &&
                baseDocument.version == base.versionNumber && base.seriesUuid == row.seriesUuid && base.versionNumber < row.versionNumber &&
                validRevisionDraftProof(base.draftProof, baseDocument) &&
                draftProof(baseDocument.draft, baseDocument.issuerDigest) != draftProof(frozen.draft, frozen.issuerDigest))
        }
        val members = quotes.members(revisionUuid).executeAsList()
        checkFrozen(members.size == frozen.members.size && members.withIndex().all { (index, member) ->
            val ref = frozen.members[index].ref
            member.position == index.toLong() && member.measurementUuid == ref.measurementUuid &&
                member.individualRevisionUuid == ref.revisionUuid
        })
        val approved = status == EstimateWorkflowStatus.APPROVED
        val sources = readSources(row.projectId, frozen.projectUuid, frozen.draft.selection, active = approved, audit = audit)
        checkFrozen(sources.all { it.frozen.currency == frozen.currency && (!approved || it.status == status) } &&
            sources.zip(frozen.draft.selection) { saved, ref -> saved.member(ref) } == frozen.members &&
            validateFrozenValue { consolidatedAmounts(frozen.members.map { it.finalCents }, frozen.draft.discount) } == frozen.amounts)
        if (approved) checkFrozen(quotes.approved(row.projectId).executeAsList().singleOrNull()?.revisionUuid == revisionUuid)
        return SavedConsolidatedEstimate(frozen, status, workflow.version, workflow.deletedAt != null, sources)
    }

    internal fun requireKnownApprovalScope(projectId: Long) {
        val candidates = quotes.approvedFinance(projectId).executeAsList()
        checkFrozen(candidates.size <= 1 && candidates.all { it.version > 0 })
    }

    internal fun linkedApproval(projectId: Long, measurementUuid: String, individualRevisionUuid: String): Pair<String, Long>? =
        database.transactionWithResult {
            requireKnownApprovalScope(projectId)
            val rows = quotes.approved(projectId).executeAsList()
            if (rows.isEmpty()) return@transactionWithResult null
            val row = requireFrozen(rows.singleOrNull())
            val saved = requireFrozen(read(row.revisionUuid))
            checkFrozen(saved.status == EstimateWorkflowStatus.APPROVED && saved.statusVersion == row.version)
            if (saved.frozen.members.any {
                    it.ref.measurementUuid == measurementUuid && it.ref.revisionUuid == individualRevisionUuid
                }) row.revisionUuid to row.version else null
        }

    fun confirmation(revisionUuid: String, status: EstimateWorkflowStatus): ConsolidatedStatusConfirmation? =
        database.transactionWithResult {
            read(revisionUuid)?.let { confirmation(it, status) }
        }

    private fun confirmation(target: SavedConsolidatedEstimate, status: EstimateWorkflowStatus): ConsolidatedStatusConfirmation {
        val revisionUuid = target.frozen.revisionUuid
        val projectId = requireFrozen(quotes.revision(revisionUuid).executeAsOneOrNull()).projectId
        val prior = if (status == EstimateWorkflowStatus.APPROVED || target.status == EstimateWorkflowStatus.APPROVED) {
            requireKnownApprovalScope(projectId)
            target.frozen.draft.selection.forEach { individual.requireKnownApprovalScope(projectId, it.measurementUuid) }
            quotes.approved(projectId).executeAsOneOrNull()
        } else null
        val included = target.frozen.draft.selection
        val affected = if (status == EstimateWorkflowStatus.APPROVED) {
            val old = prior?.takeIf { it.revisionUuid != revisionUuid }?.let {
                requireFrozen(read(it.revisionUuid)).frozen.draft.selection
            }.orEmpty()
            val previous = (included + old).distinctBy { it.measurementUuid }.flatMap {
                individual.requireKnownApprovalScope(projectId, it.measurementUuid)
                database.revisionWorkflowQueries.selectApprovedQuoteVersions(projectId, it.measurementUuid)
                    .executeAsList().also { rows -> checkFrozen(rows.size <= 1) }.map { row -> row.revisionUuid }
            }
            included.map { it.revisionUuid } + previous
        } else included.map { it.revisionUuid }
        val states = affected.distinct().associateWith {
            val row = database.revisionWorkflowQueries.selectActiveQuoteWorkflow(it).executeAsOneOrNull()
            if (row == null) null to 0L else {
                val saved = individual.requireActiveWorkflowRevision(it)
                checkFrozen(row.status == saved.status?.name && row.version == saved.statusVersion)
                saved.status to saved.statusVersion
            }
        }
        return ConsolidatedStatusConfirmation(revisionUuid, status, target.statusVersion,
            prior?.let { it.revisionUuid to it.version }, states)
    }

    fun changeStatus(confirmed: ConsolidatedStatusConfirmation, revokeIndividuals: Boolean, now: Long): Boolean =
        try {
            write {
                require(now > 0)
                val target = read(confirmed.revisionUuid) ?: throw ConsolidatedConflict()
                val requested = confirmed.targetStatus
                val actual = confirmation(target, requested)
                if (actual != confirmed || requested == EstimateWorkflowStatus.DRAFT) throw ConsolidatedConflict()
                if (target.status == requested) return@write true
                val included = target.frozen.draft.selection
                if (requested == EstimateWorkflowStatus.APPROVED) {
                    val projectId = quotes.revision(confirmed.revisionUuid).executeAsOne().projectId
                    sourcesForWrite(projectId, target.frozen.projectUuid, included)
                    val old = confirmed.priorApproval
                    if (old != null) {
                        val previous = checkNotNull(read(old.first))
                        setConsolidated(old.first, old.second, EstimateWorkflowStatus.SENT, now)
                        if (revokeIndividuals) {
                            val ceilings = included.map { it.measurementUuid }.toSet()
                            previous.frozen.draft.selection.filter { it.measurementUuid !in ceilings }.forEach { ref ->
                                val state = confirmed.individuals.getValue(ref.revisionUuid)
                                check(state.first == EstimateWorkflowStatus.APPROVED)
                                setIndividual(ref.revisionUuid, state.second, EstimateWorkflowStatus.SENT, now)
                            }
                        }
                    }
                    for (ref in included) {
                        val state = confirmed.individuals.getValue(ref.revisionUuid)
                        val previous = database.revisionWorkflowQueries.selectApprovedQuoteVersions(projectId, ref.measurementUuid)
                            .executeAsList()
                        previous.filter { it.revisionUuid != ref.revisionUuid }.forEach {
                            setIndividual(it.revisionUuid, it.version, EstimateWorkflowStatus.SENT, now)
                        }
                        if (state.first != EstimateWorkflowStatus.APPROVED) {
                            setIndividual(ref.revisionUuid, state.second, EstimateWorkflowStatus.APPROVED, now)
                        }
                    }
                } else if (target.status == EstimateWorkflowStatus.APPROVED && revokeIndividuals) {
                    included.forEach { ref ->
                        val state = confirmed.individuals.getValue(ref.revisionUuid)
                        check(state.first == EstimateWorkflowStatus.APPROVED)
                        setIndividual(ref.revisionUuid, state.second, EstimateWorkflowStatus.SENT, now)
                    }
                }
                setConsolidated(confirmed.revisionUuid, confirmed.statusVersion, requested, now)
                true
            }
        } catch (_: ConsolidatedConflict) {
            false
        }

    fun shareDispatched(confirmed: ConsolidatedStatusConfirmation, now: Long): Boolean = try {
        write {
            require(now > 0 && confirmed.targetStatus == EstimateWorkflowStatus.SENT)
            val target = read(confirmed.revisionUuid) ?: throw ConsolidatedConflict()
            val actual = confirmation(target, EstimateWorkflowStatus.SENT)
            val drafts = confirmed.individuals.filterValues { it.first == EstimateWorkflowStatus.DRAFT }
            if (target.status == EstimateWorkflowStatus.SENT && confirmed.statusVersion < Long.MAX_VALUE &&
                actual == confirmed.copy(statusVersion = confirmed.statusVersion + 1,
                    individuals = confirmed.individuals.mapValues { (_, state) ->
                        if (state.first == EstimateWorkflowStatus.DRAFT && state.second < Long.MAX_VALUE) {
                            EstimateWorkflowStatus.SENT to state.second + 1
                        } else state
                    })) return@write true
            if (actual != confirmed || target.status != EstimateWorkflowStatus.DRAFT ||
                confirmed.individuals.values.any { it.second == 0L }) throw ConsolidatedConflict()
            val projectId = quotes.revision(confirmed.revisionUuid).executeAsOne().projectId
            sourcesForWrite(projectId, target.frozen.projectUuid, target.frozen.draft.selection)
            drafts.forEach { (revision, state) -> setIndividual(revision, state.second, EstimateWorkflowStatus.SENT, now) }
            setConsolidated(confirmed.revisionUuid, confirmed.statusVersion, EstimateWorkflowStatus.SENT, now)
            true
        }
    } catch (_: ConsolidatedConflict) {
        false
    }

    fun delete(projectId: Long, expected: Map<String, Long>, entireSeries: Boolean, now: Long): Boolean = try {
        write {
            require(now > 0 && expected.isNotEmpty() && (entireSeries || expected.size == 1))
            val active = quotes.activeVersions(projectId).executeAsList().associateBy { it.revisionUuid }
            if (entireSeries && active.keys != expected.keys) throw ConsolidatedConflict()
            for ((uuid, version) in expected) {
                if (active[uuid]?.version != version) throw ConsolidatedConflict()
                val saved = requireFrozen(read(uuid))
                checkFrozen(saved.statusVersion == version)
            }
            for ((uuid, version) in expected) {
                quotes.deleteRevision(now, uuid, version).executeAsOneOrNull() ?: throw ConsolidatedConflict()
            }
            true
        }
    } catch (_: ConsolidatedConflict) {
        false
    }

    private fun setConsolidated(revisionUuid: String, version: Long, status: EstimateWorkflowStatus, now: Long) {
        quotes.updateWorkflow(status.name, now, revisionUuid, version).executeAsOneOrNull()
            ?: throw ConsolidatedConflict()
    }

    private fun setIndividual(revisionUuid: String, version: Long, status: EstimateWorkflowStatus, now: Long) {
        database.revisionWorkflowQueries.updateRevisionWorkflow(status.name, now, revisionUuid, version)
            .executeAsOneOrNull() ?: throw ConsolidatedConflict()
    }

    private fun sourcesForWrite(projectId: Long, projectUuid: String, refs: List<ConsolidatedDocumentRef>): List<SavedIndividualQuote> {
        require(validSourceReferences(refs))
        return refs.map { ref ->
            val ceiling = business.selectMeasurementByUuid(ref.measurementUuid).executeAsOneOrNull()
            if (ceiling == null || ceiling.projectId != projectId || ceiling.deletedAt != null) throw ConsolidatedConflict()
            val saved = individual.exactIndividual(ref.seriesUuid, ref.revisionUuid) ?: throw ConsolidatedConflict()
            if (saved.status == null || !matchesSource(saved, ref, projectId, projectUuid)) throw ConsolidatedConflict()
            saved
        }
    }

    private fun readSources(projectId: Long, projectUuid: String, refs: List<ConsolidatedDocumentRef>,
        active: Boolean, audit: Boolean): List<SavedIndividualQuote> {
        checkFrozen(validSourceReferences(refs))
        return refs.map { ref ->
            if (active) {
                val room = requireFrozen(business.selectMeasurementByUuid(ref.measurementUuid).executeAsOneOrNull())
                checkFrozen(room.projectId == projectId && room.deletedAt == null)
            }
            val saved = requireFrozen(if (audit) individual.individualForAudit(ref.seriesUuid, ref.revisionUuid, includeDeleted = !active)
                else if (active) individual.exactIndividual(ref.seriesUuid, ref.revisionUuid)
                else individual.historicalIndividual(ref.seriesUuid, ref.revisionUuid))
            checkFrozen(matchesSource(saved, ref, projectId, projectUuid))
            saved
        }
    }

    private fun validSourceReferences(refs: List<ConsolidatedDocumentRef>) =
        refs.isNotEmpty() && refs.distinctBy { it.measurementUuid }.size == refs.size &&
            refs.distinctBy { it.revisionUuid }.size == refs.size

    private fun matchesSource(saved: SavedIndividualQuote, ref: ConsolidatedDocumentRef, projectId: Long, projectUuid: String) =
        saved.projectId == projectId && saved.frozen.source.projectUuid == projectUuid &&
            saved.frozen.source.measurementUuid == ref.measurementUuid && saved.frozen.consolidatedSourceProof() == ref.fingerprint

    private fun SavedIndividualQuote.member(ref: ConsolidatedDocumentRef) =
        ConsolidatedMember(ref, frozen.source.measurementName, versionNumber, frozen.amounts.finalCents)

    private fun FrozenConsolidatedEstimate.identity() = ConsolidatedRevisionIdentity(seriesUuid, revisionUuid, version)

    private fun decode(payload: String, proof: String): FrozenConsolidatedEstimate = validateFrozenValue {
        val frozen = frozenEstimateJson.decodeFromString<FrozenConsolidatedEstimate>(payload)
        check(frozen.formatVersion == 2 && EstimateCurrency.supports(frozen.currency) &&
            (frozen.issuerDigest == null || frozen.issuerDigest.matches(Regex("[0-9a-f]{64}"))) &&
            consolidatedProof(frozenEstimateJson.encodeToString(frozen)) == proof)
        frozen
    }

    private fun draftProof(draft: ConsolidatedDraft, issuerDigest: String?) =
        consolidatedProof("${issuerDigest.orEmpty()}:${frozenEstimateJson.encodeToString(draft)}")

    // Keep the content digest independently checkable, while the immutable row
    // key is unique per revision. Legacy unsuffixed proofs remain exact.
    private fun revisionDraftProof(content: String, revisionUuid: String) = "$content:$revisionUuid"

    private fun validRevisionDraftProof(stored: String, frozen: FrozenConsolidatedEstimate): Boolean {
        val content = draftProof(frozen.draft, frozen.issuerDigest)
        return stored == content || stored == revisionDraftProof(content, frozen.revisionUuid)
    }

    internal fun <T> write(operation: () -> T): T = database.transactionWithResult {
        database.priceGroupsQueries.claimCatalogWrite()
        database.requireIntegrityAdmission()
        operation()
    }
}
