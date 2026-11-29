package com.andreyceilings.app.data.security

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.io.DataInputStream

/**
 * Binary payload stored inside PortableBackupEnvelope.
 * Contains the SQLCipher database bytes and its passphrase so a restore can
 * re-wrap the passphrase with the destination installation's Android Keystore.
 */
internal object PortableBackupPayload {
    private const val MAGIC = "STELDB01"
    private const val VERSION = 1
    private const val MAX_DATABASE_BYTES = 512 * 1024 * 1024
    private const val PASSPHRASE_BYTES = 32

    data class Contents(
        val database: ByteArray,
        val passphrase: ByteArray,
        // Derived by validation. The portable envelope itself is unchanged.
        val clearsPreV22Estimates: Boolean = false
    )

    fun encode(database: ByteArray, passphrase: ByteArray): ByteArray {
        require(database.isNotEmpty() && database.size <= MAX_DATABASE_BYTES) {
            "Некоректний розмір файлу бази даних."
        }
        require(passphrase.size == PASSPHRASE_BYTES) {
            "Некоректний ключ бази даних."
        }
        return payloadBuffer(database.size, passphrase).put(database).array()
    }

    /** Read the private verified snapshot directly into the final v1 payload. */
    fun encodeSnapshot(snapshot: File, passphrase: ByteArray): ByteArray {
        val size = snapshot.length()
        require(size in 1L..MAX_DATABASE_BYTES.toLong()) { "Некоректний розмір файлу бази даних." }
        require(passphrase.size == PASSPHRASE_BYTES) { "Некоректний ключ бази даних." }
        val buffer = payloadBuffer(size.toInt(), passphrase)
        val bytes = buffer.array()
        try {
            DataInputStream(snapshot.inputStream()).use { input ->
                input.readFully(bytes, buffer.position(), size.toInt())
                check(input.read() == -1) { "Файл резервної копії пошкоджений або містить зайві дані." }
            }
            return bytes
        } catch (failure: Throwable) {
            bytes.fill(0)
            throw failure
        }
    }

    private fun payloadBuffer(size: Int, passphrase: ByteArray): ByteBuffer =
        ByteBuffer.allocate(MAGIC.length + 4 + 4 + PASSPHRASE_BYTES + size)
            .put(MAGIC.toByteArray(Charsets.US_ASCII))
            .putInt(VERSION).putInt(size).put(passphrase)

    fun decode(payload: ByteArray): Contents {
        require(payload.size >= MAGIC.length + 4 + 4 + PASSPHRASE_BYTES + 1) {
            "Дані резервної копії неповні."
        }
        val input = DataInputStream(ByteArrayInputStream(payload))
        val magic = ByteArray(MAGIC.length).also(input::readFully)
        require(String(magic, Charsets.US_ASCII) == MAGIC) {
            "Невідомий формат даних резервної копії."
        }
        require(input.readInt() == VERSION) { "Непідтримувана версія даних резервної копії." }
        val dbSize = input.readInt()
        require(dbSize in 1..MAX_DATABASE_BYTES) { "Некоректний розмір бази даних у резервній копії." }
        require(input.available().toLong() == PASSPHRASE_BYTES.toLong() + dbSize) {
            "Файл резервної копії пошкоджений або містить зайві дані."
        }
        val passphrase = ByteArray(PASSPHRASE_BYTES).also(input::readFully)
        try {
            val database = ByteArray(dbSize).also(input::readFully)
            return Contents(database, passphrase)
        } catch (failure: Throwable) {
            passphrase.fill(0)
            throw failure
        }
    }
}
