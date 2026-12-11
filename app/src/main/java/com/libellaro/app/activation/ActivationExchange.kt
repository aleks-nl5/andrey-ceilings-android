package com.libellaro.app.activation

import io.nayuki.qrcodegen.QrCode
import io.nayuki.qrcodegen.QrSegment
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.interfaces.ECPublicKey

/** QR, clipboard and system Share all carry exactly this ASCII request. No private key or PII. */
internal object ActivationExchange {
    const val REQUEST_PREFIX = "LBR1"
    const val REQUEST_LENGTH = 127 // "LBR1." + unpadded base64url of 91-byte P-256 SPKI

    fun request(identity: ActivationDeviceIdentity): String {
        val key = LicenseCodec.publicKey(LicenseCodec.decode(identity.publicKeySpki))
        require(LicenseCodec.fingerprint(key) == identity.fingerprint)
        return REQUEST_PREFIX + "." + LicenseCodec.encode(key.encoded)
    }

    /** Also defines the future Admin/CLI request parser. Request is not a license or remote attestation. */
    fun parseRequest(value: String): ECPublicKey {
        require(value.length == REQUEST_LENGTH && value.startsWith(REQUEST_PREFIX + "."))
        return LicenseCodec.publicKey(LicenseCodec.decode(value.substring(REQUEST_PREFIX.length + 1)))
    }

    /** Validate before calling the licensed, local-only encoder. Fixed input and QR version bounds. */
    fun qr(value: String): QrCode {
        parseRequest(value)
        return QrCode.encodeSegments(
            listOf(QrSegment.makeBytes(value.toByteArray(Charsets.US_ASCII))),
            QrCode.Ecc.MEDIUM, 1, 10, -1, true,
        )
    }

    /** The SAF provider may lie about size or MIME. Bound bytes while streaming, not after allocation. */
    fun readLicense(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(128)
        while (true) {
            val n = input.read(buffer, 0, minOf(buffer.size, LicenseCodec.MAX_TOKEN_BYTES + 1 - output.size()))
            if (n < 0) break
            if (n == 0) {
                val byte = input.read()
                if (byte < 0) break
                require(byte in 0..127)
                output.write(byte)
            } else {
                require((0 until n).all { buffer[it].toInt() in 0..127 })
                output.write(buffer, 0, n)
            }
            require(output.size() <= LicenseCodec.MAX_TOKEN_BYTES)
        }
        return LicenseCodec.normalize(output.toString("US-ASCII"))
    }
}
