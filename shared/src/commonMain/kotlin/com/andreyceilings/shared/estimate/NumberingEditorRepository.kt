package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.profile.IssuerProfileRepository
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
internal data class PrefixSource(val useInitials: Boolean = false, val extra: String = "") {
    fun resolve(manual: String, issuer: IssuerFields): String? {
        if (!useInitials) return manual
        val given = initial(issuer.givenName) ?: return null
        val family = initial(issuer.familyName) ?: return null
        return given + family + extra
    }

    private fun initial(name: String): String? {
        val first = name.firstOrNull() ?: return null
        val width = if (first.isHighSurrogate() && name.getOrNull(1)?.isLowSurrogate() == true) 2 else 1
        return name.take(width).takeIf { it.matches(Regex("\\p{L}")) }?.uppercase()
    }
}

@Serializable
internal data class NumberingEditorOptions(
    val individual: PrefixSource = PrefixSource(),
    val consolidated: PrefixSource = PrefixSource(),
    val presets: List<String> = emptyList(),
) {
    fun resolve(policy: EstimateIssuancePolicy, issuer: IssuerFields): EstimateIssuancePolicy? {
        val resolved = policy.copy(
            individualPrefix = individual.resolve(policy.individualPrefix, issuer) ?: return null,
            consolidatedPrefix = consolidated.resolve(policy.consolidatedPrefix, issuer) ?: return null,
        )
        return resolved.takeIf { EstimateNumbering.validate(it).isEmpty() }
    }

    fun validate() {
        require(presets.size <= 12 && presets.distinct().size == presets.size)
        require(presets.all { EstimateNumbering.validatePublic(EstimateNumberPolicy(template = it)).isEmpty() })
        require(listOf(individual, consolidated).all { it.extra.matches(Regex("[\\p{L}\\p{Nd}_-]{0,18}")) })
    }
}

internal data class NumberingEditorState(val policy: EstimateIssuancePolicy, val options: NumberingEditorOptions)

internal enum class ProfileSaveResult { SAVED, CHANGED, PREFIX_CONFLICT }

internal class NumberingEditorRepository(private val database: PrototypeDatabase) {
    private val queries = database.documentSettingsQueries
    private val numbering = EstimateNumberAllocator(database)
    private val profiles = IssuerProfileRepository(database)

    fun load(): NumberingEditorState = NumberingEditorState(numbering.policy(),
        queries.selectNumberingEditor().executeAsOneOrNull()?.let {
            validateFrozenValue { frozenEstimateJson.decodeFromString<NumberingEditorOptions>(it).also(NumberingEditorOptions::validate) }
        } ?: NumberingEditorOptions())

    fun minimumNext(state: NumberingEditorState, date: LocalDate): Map<EstimateType, Long>? =
        database.transactionWithResult {
            val policy = state.options.resolve(state.policy, profiles.currentFields()) ?: return@transactionWithResult null
            numbering.minimumNext(date, policy)
        }

    fun preview(state: NumberingEditorState, date: LocalDate, floors: Map<EstimateType, Long>) =
        database.transactionWithResult {
            val policy = state.options.resolve(state.policy, profiles.currentFields()) ?: return@transactionWithResult null
            numbering.examples(date, policy, floors)
        }

    fun save(state: NumberingEditorState, expected: NumberingEditorState, date: LocalDate,
        floors: Map<EstimateType, Long>): Boolean = database.transactionWithResult {
        database.priceGroupsQueries.claimCatalogWrite()
        if (load() != expected) return@transactionWithResult false
        state.options.validate()
        val policy = state.options.resolve(state.policy, profiles.currentFields()) ?: return@transactionWithResult false
        if (!numbering.raiseFloors(date, policy, floors)) return@transactionWithResult false
        check(numbering.configure(policy, expected.policy))
        queries.setNumberingEditor(frozenEstimateJson.encodeToString(state.options))
        true
    }

    fun replaceProfile(profile: IssuerProfile, expectedDigest: String?, manualPrefixes: Pair<String, String>?): ProfileSaveResult =
        database.transactionWithResult {
            database.priceGroupsQueries.claimCatalogWrite()
            if (profiles.currentDigest() != expectedDigest) return@transactionWithResult ProfileSaveResult.CHANGED
            val current = load()
            val options = if (manualPrefixes == null) current.options else
                current.options.copy(individual = PrefixSource(), consolidated = PrefixSource())
            val draft = manualPrefixes?.let {
                current.policy.copy(individualPrefix = it.first, consolidatedPrefix = it.second)
            } ?: current.policy
            val resolved = options.resolve(draft, profile.fields) ?: return@transactionWithResult ProfileSaveResult.PREFIX_CONFLICT
            check(numbering.configure(resolved, current.policy))
            queries.setNumberingEditor(frozenEstimateJson.encodeToString(options))
            profiles.saveInTransaction(profile)
            ProfileSaveResult.SAVED
        }

    fun verify() {
        val state = load()
        checkFrozen(state.options.resolve(state.policy, profiles.currentFields()) == state.policy)
    }
}
