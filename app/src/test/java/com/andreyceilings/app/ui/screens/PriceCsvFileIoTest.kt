package com.andreyceilings.app.ui.screens

import com.andreyceilings.shared.prices.PRICE_CSV_MAX_BYTES
import com.andreyceilings.shared.prices.PriceCsvFormatError
import com.andreyceilings.shared.prices.PriceCsvFormatException
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceCsvFileIoTest {
    @Test fun readsUnknownSizeAndStopsAtFirstOversizeByte() {
        val exactly = ByteArray(PRICE_CSV_MAX_BYTES)
        assertArrayEquals(exactly, readPriceCsv(ByteArrayInputStream(exactly)) {})
        assertEquals(PriceCsvFormatError.SIZE, assertThrows(PriceCsvFormatException::class.java) {
            readPriceCsv(ByteArrayInputStream(exactly + 1.toByte())) {}
        }.reason)
    }

    @Test fun abandonedPickerResultCannotBeSentToTheNextRequest() = runBlocking {
        val request = CsvDocumentRequest()
        val abandoned = launch(start = CoroutineStart.UNDISPATCHED) { request.await {} }
        abandoned.cancelAndJoin()
        val whilePending = runCatching { request.await { error("Unexpected picker launch") } }
        assertTrue(whilePending.exceptionOrNull() is IllegalStateException)
        request.complete(null)
        val next = async(start = CoroutineStart.UNDISPATCHED) { request.await {} }
        request.complete(null)
        assertNull(next.await())
    }

    @Test fun interruptibleFileIoStopsAnInterruptibleBlockingProvider() = runBlocking {
        val started = CountDownLatch(1)
        val interrupted = AtomicBoolean(false)
        val task = launch {
            priceCsvIo {
                started.countDown()
                try {
                    Thread.sleep(30_000)
                } catch (failure: InterruptedException) {
                    interrupted.set(true)
                    throw failure
                }
            }
        }
        try {
            withContext(Dispatchers.IO) { assertTrue(started.await(5, TimeUnit.SECONDS)) }
            withTimeout(5_000) { task.cancelAndJoin() }
            assertTrue(interrupted.get())
        } finally {
            task.cancelAndJoin()
        }
    }

    @Test fun deniedReadBrokenStreamCancellationAndWriteErrorPropagate() {
        assertThrows(SecurityException::class.java) {
            readPriceCsv(object : InputStream() {
                override fun read(): Int = throw SecurityException()
            }) {}
        }
        assertThrows(IOException::class.java) {
            readPriceCsv(object : InputStream() {
                override fun read(): Int = error("Unexpected single-byte read")
                override fun read(bytes: ByteArray, offset: Int, length: Int): Int = 0
            }) {}
        }
        assertThrows(CancellationException::class.java) {
            readPriceCsv(ByteArrayInputStream(byteArrayOf(1))) { throw CancellationException() }
        }
        var written = 0
        assertThrows(IOException::class.java) {
            ByteArray(40_000).writeInChunks({}) { _, _, count ->
                if (written != 0) throw IOException()
                written += count
            }
        }
        assertEquals(16 * 1024, written)
    }
}
