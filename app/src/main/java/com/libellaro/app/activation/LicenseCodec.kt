package com.libellaro.app.activation

import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.UUID

/** D1 production-format verification only. No issuance or embedded test trust. */
internal object LicenseCodec {
    const val PREFIX = "LBL1"
    const val MAX_TOKEN_BYTES = 512
    private val domain = "LIBELLARO-LICENSE-V1\u0000".toByteArray(Charsets.US_ASCII)
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()
    private val curve: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC").apply {
            init(ECGenParameterSpec("secp256r1"))
        }.getParameterSpec(ECParameterSpec::class.java)
    }

    data class Verified(val licenseId: UUID)

    fun hash(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
    fun encode(bytes: ByteArray): String = encoder.encodeToString(bytes)
    fun decode(value: String): ByteArray {
        require(value.isNotEmpty())
        return decoder.decode(value).also { require(encode(it) == value) }
    }

    /** Reject alternate encodings, non-P256 parameters and invalid public points. */
    fun publicKey(spki: ByteArray): ECPublicKey {
        require(spki.size == 91)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(spki)) as ECPublicKey
        require(key.encoded.contentEquals(spki))
        val params = key.params
        require(params.curve == curve.curve && params.generator == curve.generator &&
            params.order == curve.order && params.cofactor == curve.cofactor)
        val p = (curve.curve.field as ECFieldFp).p
        val x = key.w.affineX
        val y = key.w.affineY
        require(x.signum() >= 0 && x < p && y.signum() >= 0 && y < p)
        require(y.multiply(y).mod(p) == x.pow(3).add(curve.curve.a.multiply(x))
            .add(curve.curve.b).mod(p))
        return key
    }

    fun fingerprint(key: PublicKey): String = encode(hash(publicKey(key.encoded).encoded))

    /** Bound before trimming. Only ASCII exterior whitespace is permitted. */
    fun normalize(input: String): String {
        require(input.length in 1..MAX_TOKEN_BYTES && input.all { it.code in 0..127 })
        return input.trim(' ', '\t', '\r', '\n').also { require(it.isNotEmpty()) }
    }

    /** Fixed binary layout: domain + SHA256(issuer SPKI) + SHA256(device SPKI) + UUID. */
    fun payload(issuer: PublicKey, device: PublicKey, id: UUID): ByteArray =
        ByteBuffer.allocate(domain.size + 80).put(domain)
            .put(hash(publicKey(issuer.encoded).encoded))
            .put(hash(publicKey(device.encoded).encoded))
            .putLong(id.mostSignificantBits).putLong(id.leastSignificantBits).array()

    /** Parse DER structure only; cryptographic verification always uses JCA. Both valid S forms allowed. */
    private fun canonicalSignature(sig: ByteArray): Boolean {
        if (sig.size !in 8..72 || sig[0].toInt() != 0x30 ||
            (sig[1].toInt() and 255) != sig.size - 2) return false
        var pos = 2
        repeat(2) {
            if (pos + 2 > sig.size || sig[pos++].toInt() != 2) return false
            val n = sig[pos++].toInt() and 255
            if (n !in 1..33 || pos + n > sig.size) return false
            if (sig[pos].toInt() < 0 ||
                (n > 1 && sig[pos].toInt() == 0 && sig[pos + 1].toInt() >= 0)) return false
            val value = BigInteger(1, sig.copyOfRange(pos, pos + n))
            if (value.signum() == 0 || value >= curve.order) return false
            pos += n
        }
        return pos == sig.size
    }

    fun verifySignature(key: PublicKey, bytes: ByteArray, signature: ByteArray): Boolean {
        if (!canonicalSignature(signature)) return false
        return Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKey(key.encoded))
            update(bytes)
            verify(signature)
        }
    }

    /** Trust comes from caller-owned pinned keys, NEVER from a token. Empty trust denies every license. */
    class Verifier(trustedIssuerSpkis: List<ByteArray>) {
        private val trusted = trustedIssuerSpkis.map { publicKey(it.copyOf()) }
            .associateBy { fingerprint(it) }

        fun verify(input: String, device: PublicKey): Verified? = try {
            val parts = normalize(input).split('.')
            if (parts.size != 3 || parts[0] != PREFIX) null else {
                val data = decode(parts[1])
                val signature = decode(parts[2])
                if (data.size != domain.size + 80) null else {
                    val issuer = trusted[encode(data.copyOfRange(domain.size, domain.size + 32))]
                    if (issuer == null) null else {
                        val idBytes = ByteBuffer.wrap(data, data.size - 16, 16)
                        val id = UUID(idBytes.long, idBytes.long)
                        if (!MessageDigest.isEqual(data, payload(issuer, device, id)) ||
                            !verifySignature(issuer, data, signature)) null else Verified(id)
                    }
                }
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: java.security.SignatureException) {
            null
        }
    }
}
