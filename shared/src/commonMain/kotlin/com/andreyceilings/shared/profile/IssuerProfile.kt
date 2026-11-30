package com.andreyceilings.shared.profile

import kotlinx.serialization.Serializable
import org.kotlincrypto.hash.sha2.SHA256

@Serializable
internal data class IssuerFields(
    val givenName: String = "",
    val familyName: String = "",
    val phone: String = "",
    val extraPhone: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val company: String = "",
    val taxId: String = "",
    val legalAddress: String = "",
    val iban: String = "",
    val bank: String = "",
    val signatureRole: String = "",
) {
    private fun values() = listOf(givenName, familyName, phone, extraPhone, email, website, address,
        company, taxId, legalAddress, iban, bank, signatureRole)

    fun validate() {
        require(values().all { value ->
            value.length <= 512 && value == value.trim() &&
                value.none { it.isISOControl() && it != '\n' }
        })
    }
}

internal enum class IssuerImageKind(val maxHeight: Int, val maxBytes: Int) {
    LOGO(1024, 500 * 1024), SIGNATURE(512, 200 * 1024)
}

internal class IssuerImage private constructor(
    val mimeType: String,
    val width: Int,
    val height: Int,
    private val encoded: ByteArray,
) {
    val digest = digestIssuerBytes(encoded)

    fun bytes() = encoded.copyOf()

    fun requireValidFor(kind: IssuerImageKind) {
        require(width in 1..1024 && height in 1..kind.maxHeight && encoded.size in 1..kind.maxBytes)
        require(kind != IssuerImageKind.SIGNATURE || mimeType == PNG)
    }

    companion object {
        const val PNG = "image/png"
        const val JPEG = "image/jpeg"

        fun checked(mimeType: String, width: Int, height: Int, bytes: ByteArray): IssuerImage {
            require(bytes.size in 1..IssuerImageKind.LOGO.maxBytes)
            val copy = bytes.copyOf()
            val dimensions = when (mimeType) {
                PNG -> pngDimensions(copy)
                JPEG -> jpegDimensions(copy)
                else -> null
            }
            require(dimensions == (width to height))
            return IssuerImage(mimeType, width, height, copy).also { it.requireValidFor(IssuerImageKind.LOGO) }
        }
    }
}

internal data class IssuerProfile(
    val fields: IssuerFields = IssuerFields(),
    val logo: IssuerImage? = null,
    val signature: IssuerImage? = null,
)

internal fun digestIssuerBytes(bytes: ByteArray) = SHA256().digest(bytes).toHexString()

private fun ByteArray.unsigned(index: Int) = this[index].toInt() and 255

private fun ByteArray.uint16(index: Int) = (unsigned(index) shl 8) or unsigned(index + 1)

private fun pngDimensions(bytes: ByteArray): Pair<Int, Int>? {
    val magic = listOf(137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82)
    if (bytes.size < 45 || magic.indices.any { bytes.unsigned(it) != magic[it] }) return null
    val end = listOf(0, 0, 0, 0, 73, 69, 78, 68, 174, 66, 96, 130)
    if (end.indices.any { bytes.unsigned(bytes.size - end.size + it) != end[it] }) return null
    fun dimension(start: Int) = (start..start + 3).fold(0) { value, index ->
        (value shl 8) or bytes.unsigned(index)
    }
    return dimension(16) to dimension(20)
}

private fun jpegDimensions(bytes: ByteArray): Pair<Int, Int>? {
    if (bytes.size < 12 || bytes.uint16(0) != 0xffd8 || bytes.uint16(bytes.size - 2) != 0xffd9) return null
    var cursor = 2
    while (cursor + 3 < bytes.size) {
        if (bytes.unsigned(cursor++) != 0xff) return null
        while (cursor < bytes.size && bytes.unsigned(cursor) == 0xff) cursor++
        if (cursor + 2 >= bytes.size) return null
        val marker = bytes.unsigned(cursor++)
        val length = bytes.uint16(cursor)
        if (length < 2 || cursor + length > bytes.size) return null
        if (marker in setOf(0xc0, 0xc1, 0xc2)) {
            if (length < 8) return null
            return bytes.uint16(cursor + 5) to bytes.uint16(cursor + 3)
        }
        if (marker == 0xda) return null
        cursor += length
    }
    return null
}
