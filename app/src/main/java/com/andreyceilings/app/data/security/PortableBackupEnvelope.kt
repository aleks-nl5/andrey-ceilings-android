package com.andreyceilings.app.data.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-protected envelope for portable backups.
 *
 * The caller must supply a payload that already contains all material required
 * to restore the SQLCipher database on another installation. This class does
 * not read the live database, persist passwords, or install database keys.
 */
internal object PortableBackupEnvelope {
    private const val MAGIC = "STELYAPRO"
    private const val FORMAT_VERSION = 1
    private const val ITERATIONS = 310_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val MAX_PAYLOAD_BYTES = 512 * 1024 * 1024
    private const val HEADER_BYTES = 9 + 4 + 4 + 1 + 1 + 4 + SALT_BYTES + NONCE_BYTES
    private const val TAG_BYTES = TAG_BITS / 8

    /** Encrypts a payload using a password-derived AES-256-GCM key. */
    fun seal(payload: ByteArray, password: CharArray, onKeyDerived: () -> Unit = {}): ByteArray {
        require(payload.isNotEmpty()) { "Резервна копія порожня." }
        require(payload.size <= MAX_PAYLOAD_BYTES) { "Резервна копія завелика." }
        require(password.size >= 10) { "Пароль має містити щонайменше 10 символів." }

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { out ->
                out.write(MAGIC.toByteArray(Charsets.US_ASCII))
                out.writeInt(FORMAT_VERSION)
                out.writeInt(ITERATIONS)
                out.writeByte(SALT_BYTES)
                out.writeByte(NONCE_BYTES)
                out.writeInt(payload.size)
                out.write(salt)
                out.write(nonce)
            }
            bytes.toByteArray()
        }

        val key = deriveKey(password, salt, ITERATIONS)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            onKeyDerived()
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(header)
            val encryptedSize = cipher.getOutputSize(payload.size)
            check(encryptedSize == payload.size + TAG_BYTES)
            val result = ByteArray(header.size + encryptedSize)
            header.copyInto(result)
            try {
                check(cipher.doFinal(payload, 0, payload.size, result, header.size) == encryptedSize)
                result
            } catch (failure: Throwable) {
                result.fill(0)
                throw failure
            }
        } finally {
            key.fill(0)
        }
    }

    private data class Header(val iterations: Int, val payloadSize: Int, val salt: ByteArray, val nonce: ByteArray)

    private fun parseHeader(header: ByteArray): Header {
        check(header.size == HEADER_BYTES)
        val input = DataInputStream(ByteArrayInputStream(header))
        val magic = ByteArray(MAGIC.length).also(input::readFully)
        require(String(magic, Charsets.US_ASCII) == MAGIC) { "Це не файл резервної копії СтеляПро." }
        val version = input.readInt()
        require(version == FORMAT_VERSION) { "Непідтримувана версія резервної копії: $version." }
        val iterations = input.readInt()
        require(iterations in 200_000..1_000_000) { "Некоректні параметри захисту файлу." }
        val saltSize = input.readUnsignedByte()
        val nonceSize = input.readUnsignedByte()
        val payloadSize = input.readInt()
        require(saltSize == SALT_BYTES && nonceSize == NONCE_BYTES) { "Некоректний заголовок резервної копії." }
        require(payloadSize in 1..MAX_PAYLOAD_BYTES) { "Некоректний розмір резервної копії." }
        val salt = ByteArray(saltSize).also(input::readFully)
        val nonce = ByteArray(nonceSize).also(input::readFully)
        return Header(iterations, payloadSize, salt, nonce)
    }

    /** Bound SAF reads by the validated header before allocating the body. */
    fun readEnvelope(source: InputStream, declaredLength: Long, checkActive: () -> Unit = {}): ByteArray {
        require(declaredLength in (HEADER_BYTES + TAG_BYTES + 1L)..(HEADER_BYTES + TAG_BYTES + MAX_PAYLOAD_BYTES.toLong()))
        val input = DataInputStream(source)
        val header = ByteArray(HEADER_BYTES).also(input::readFully)
        val parsed = parseHeader(header)
        val size = HEADER_BYTES + parsed.payloadSize + TAG_BYTES
        require(declaredLength == size.toLong())
        val envelope = ByteArray(size)
        try {
            header.copyInto(envelope)
            var offset = HEADER_BYTES
            while (offset < envelope.size) {
                checkActive()
                val count = minOf(envelope.size - offset, 64 * 1024)
                input.readFully(envelope, offset, count)
                offset += count
            }
            checkActive()
            require(input.read() == -1)
            return envelope
        } catch (failure: Throwable) {
            envelope.fill(0)
            throw failure
        }
    }

    /** Unknown-length providers must supply the entire bounded body before allocation. */
    fun readUnknownLengthEnvelope(source: InputStream, cacheDir: File, checkActive: () -> Unit = {}): ByteArray {
        val input = DataInputStream(source)
        val header = ByteArray(HEADER_BYTES).also(input::readFully)
        val parsed = parseHeader(header)
        val temporary = File.createTempFile("portable_ciphertext_", ".tmp", cacheDir)
        try {
            temporary.outputStream().use { out ->
                out.write(header)
                val buffer = ByteArray(64 * 1024)
                var remaining = parsed.payloadSize + TAG_BYTES
                try {
                    while (remaining > 0) {
                        checkActive()
                        val count = minOf(remaining, buffer.size)
                        input.readFully(buffer, 0, count)
                        out.write(buffer, 0, count)
                        remaining -= count
                    }
                    checkActive()
                    require(input.read() == -1)
                } finally {
                    buffer.fill(0)
                }
            }
            return temporary.inputStream().use { readEnvelope(it, temporary.length(), checkActive) }
        } finally {
            temporary.delete()
        }
    }

    /** Authenticates and decrypts an envelope; wrong passwords fail closed. */
    fun open(envelope: ByteArray, password: CharArray, onKeyDerived: () -> Unit = {}): ByteArray {
        require(envelope.size >= HEADER_BYTES + TAG_BYTES) {
            "Файл резервної копії пошкоджений або неповний."
        }
        val headerSize = HEADER_BYTES
        val header = envelope.copyOfRange(0, headerSize)
        val (iterations, payloadSize, salt, nonce) = parseHeader(header)
        require(envelope.size.toLong() == (HEADER_BYTES + payloadSize + TAG_BYTES).toLong()) {
            "Файл резервної копії обрізаний або містить зайві дані."
        }
        val key = deriveKey(password, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            onKeyDerived()
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(header)
            cipher.doFinal(envelope, headerSize, envelope.size - headerSize)
        } catch (_: javax.crypto.AEADBadTagException) {
            throw IllegalArgumentException("Неправильний пароль або файл резервної копії пошкоджений.")
        } finally {
            key.fill(0)
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
