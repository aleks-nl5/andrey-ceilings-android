package com.andreyceilings.shared.profile

import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.estimate.checkFrozen
import com.andreyceilings.shared.estimate.frozenEstimateJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

internal class IssuerProfileRepository(private val database: PrototypeDatabase) {
    private val queries = database.documentSettingsQueries

    fun currentDigest(): String? = queries.selectProfileDigest().executeAsOneOrNull()

    fun currentFields(): IssuerFields = currentDigest()?.let {
        frozenEstimateJson.decodeFromString<IssuerFields>(queries.selectSnapshot(it).executeAsOne().fields)
    } ?: IssuerFields()

    fun current(): IssuerProfile = database.transactionWithResult {
        currentDigest()?.let(::snapshot) ?: IssuerProfile()
    }

    /** Must share the writer claim with edits to numbering that depend on this profile. */
    fun saveInTransaction(profile: IssuerProfile) {
        profile.fields.validate()
        if (profile == IssuerProfile()) {
            queries.clearProfile()
        } else {
            val logo = profile.logo?.let { persist(it, IssuerImageKind.LOGO) }
            val signature = profile.signature?.let { persist(it, IssuerImageKind.SIGNATURE) }
            val fields = frozenEstimateJson.encodeToString(profile.fields)
            val digest = snapshotDigest(profile.fields, logo, signature)
            val existing = queries.selectSnapshot(digest).executeAsOneOrNull()
            if (existing == null) queries.insertSnapshot(digest, fields, logo, signature)
            else check(existing.fields == fields && existing.logoDigest == logo && existing.signatureDigest == signature)
            queries.setProfile(digest)
        }
        queries.collectSnapshots()
        queries.collectAssets()
    }

    fun snapshot(digest: String): IssuerProfile {
        val row = queries.selectSnapshot(digest).executeAsOne()
        val fields = frozenEstimateJson.decodeFromString<IssuerFields>(row.fields)
        fields.validate()
        check(frozenEstimateJson.encodeToString(fields) == row.fields)
        check(snapshotDigest(fields, row.logoDigest, row.signatureDigest) == digest)
        return IssuerProfile(fields,
            row.logoDigest?.let { loadAsset(it).also { image -> image.requireValidFor(IssuerImageKind.LOGO) } },
            row.signatureDigest?.let { loadAsset(it).also { image -> image.requireValidFor(IssuerImageKind.SIGNATURE) } },
        )
    }

    fun bindRevision(revisionUuid: String, digest: String?, consolidated: Boolean) {
        if (digest == null) return
        if (consolidated) queries.bindConsolidatedIssuer(revisionUuid, digest)
        else queries.bindIndividualIssuer(revisionUuid, digest)
    }

    fun verifyRevision(revisionUuid: String, expected: String?, consolidated: Boolean) {
        val query = if (consolidated) queries.selectConsolidatedIssuer(revisionUuid)
        else queries.selectIndividualIssuer(revisionUuid)
        checkFrozen(query.executeAsOneOrNull() == expected)
    }

    fun verifyContents() {
        queries.allAssetDigests().executeAsList().forEach(::loadAsset)
        queries.allSnapshotDigests().executeAsList().forEach(::snapshot)
    }

    private fun loadAsset(digest: String): IssuerImage {
        val row = queries.selectAsset(digest).executeAsOne()
        return IssuerImage.checked(row.mimeType, row.width.toInt(), row.height.toInt(), row.content)
            .also { check(it.digest == digest) }
    }

    private fun persist(image: IssuerImage, kind: IssuerImageKind): String {
        image.requireValidFor(kind)
        val bytes = image.bytes()
        val existing = queries.selectAsset(image.digest).executeAsOneOrNull()
        if (existing == null) queries.insertAsset(image.digest, image.mimeType, image.width.toLong(), image.height.toLong(), bytes)
        else check(existing.mimeType == image.mimeType && existing.width == image.width.toLong() &&
            existing.height == image.height.toLong() && existing.content.contentEquals(bytes))
        return image.digest
    }
}

@Serializable
private data class IssuerSnapshotContent(
    val fields: IssuerFields,
    val logo: String?,
    val signature: String?,
)

private fun snapshotDigest(fields: IssuerFields, logo: String?, signature: String?) =
    digestIssuerBytes(("libellaro-issuer-v1:" +
        frozenEstimateJson.encodeToString(IssuerSnapshotContent(fields, logo, signature))).encodeToByteArray())
