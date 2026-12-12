package com.libellaro.app.ui.screens

import android.content.ClipData
import android.content.Context
import com.libellaro.app.activation.AndroidActivationRuntime
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.libellaro.shared.prices.PRICE_CSV_MAX_BYTES
import com.libellaro.shared.prices.PriceCsvFiles
import com.libellaro.shared.prices.PriceCsvFormatError
import com.libellaro.shared.prices.PriceCsvFormatException
import com.libellaro.shared.prices.PriceCsvStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class PriceCsvFileProvider : FileProvider() {
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val app = context ?: throw java.io.FileNotFoundException("Provider unavailable")
        if (!AndroidActivationRuntime.allowsEntry(app)) throw java.io.FileNotFoundException("Activation required")
        return super.openFile(uri, mode)
            ?: throw java.io.FileNotFoundException("File unavailable")
    }
}

private const val MIME = "text/csv"
private const val SHARE_CACHE = "price-csv-share"
private const val SHARE_TTL_MILLIS = 24 * 60 * 60 * 1000L

/** Keep an abandoned request occupied until its result arrives. Never send that result to a new caller. */
internal class CsvDocumentRequest {
    private var pending: CancellableContinuation<Uri?>? = null

    suspend fun await(launch: () -> Unit): Uri? = suspendCancellableCoroutine { continuation ->
        if (pending != null) {
            continuation.resumeWithException(IllegalStateException())
        } else {
            pending = continuation
            try {
                launch()
            } catch (failure: Exception) {
                pending = null
                continuation.resumeWithException(failure)
            }
        }
    }

    fun complete(uri: Uri?) {
        val continuation = pending
        pending = null
        continuation?.resume(uri)
    }
}

@Composable
internal fun rememberAndroidPriceCsvFiles(session: PriceCsvStore?): PriceCsvFiles {
    val context = LocalContext.current
    val openRequest = remember { CsvDocumentRequest() }
    val saveRequest = remember { CsvDocumentRequest() }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), openRequest::complete)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME), saveRequest::complete)
    return remember(context, session, open, save) {
        object : PriceCsvFiles {
            override suspend fun open(): ByteArray? {
                check(AndroidActivationRuntime.allowsEntryAsync(context)) { "Activation required" }
                // Some document providers label CSV as octet-stream or text/plain.
                val uri = openRequest.await { open.launch(arrayOf("*/*")) } ?: return null
                checkNotNull(session).requireActiveSession()
                val caller = currentCoroutineContext()
                return priceCsvIo {
                    caller.ensureActive()
                    AndroidActivationRuntime.requireEntry(context)
                    val input = context.contentResolver.openInputStream(uri) ?: throw IOException()
                    input.use { readPriceCsv(it, caller::ensureActive) }
                }
            }

            override suspend fun save(bytes: ByteArray): Boolean {
                check(AndroidActivationRuntime.allowsEntryAsync(context)) { "Activation required" }
                val uri = saveRequest.await { save.launch(priceCsvFilename()) } ?: return false
                checkNotNull(session).requireActiveSession()
                val caller = currentCoroutineContext()
                return priceCsvIo {
                    caller.ensureActive()
                    AndroidActivationRuntime.requireEntry(context)
                    val descriptor = context.contentResolver.openFileDescriptor(uri, "wt") ?: throw IOException()
                    ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { output ->
                        bytes.writeInChunks(caller::ensureActive, output::write)
                        caller.ensureActive()
                        output.flush()
                        val size = descriptor.statSize
                        if (size >= 0L && size != bytes.size.toLong()) throw IOException()
                    }
                    true
                }
            }

            override suspend fun share(bytes: ByteArray, beforeChooser: suspend () -> Unit) {
                var stage: File? = null
                var handedOff = false
                try {
                    check(AndroidActivationRuntime.allowsEntryAsync(context)) { "Activation required" }
                    checkNotNull(session).requireActiveSession()
                    val file = withContext(Dispatchers.IO) {
                        val root = File(context.cacheDir, SHARE_CACHE)
                        check(root.mkdirs() || root.isDirectory)
                        pruneExpiredPriceCsvShareCache(context)
                        val directory = Files.createTempDirectory(root.toPath(), "csv-").toFile()
                        stage = directory
                        File(directory, priceCsvFilename()).apply {
                            outputStream().use { output -> bytes.writeInChunks(coroutineContext::ensureActive, output::write) }
                            if (length() != bytes.size.toLong()) throw IOException()
                        }
                    }
                    session.requireActiveSession()
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.price-csv", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = MIME
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri(file.name, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    beforeChooser()
                    check(AndroidActivationRuntime.allowsEntryAsync(context)) { "Activation required" }
                    currentCoroutineContext().ensureActive()
                    session.requireActiveSession()
                    context.startActivity(Intent.createChooser(send, null))
                    handedOff = true
                } finally {
                    if (!handedOff) withContext(NonCancellable + Dispatchers.IO) { stage?.deleteRecursively() }
                }
            }
        }
    }
}

private fun priceCsvFilename() = "Libellaro_prices_${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.csv"

// Interruption is best-effort: a remote SAF provider may ignore it. The caller
// still suppresses cancelled results, checks between chunks and closes its stream.
internal suspend fun <T> priceCsvIo(block: () -> T): T = runInterruptible(Dispatchers.IO, block)

internal fun readPriceCsv(input: InputStream, checkpoint: () -> Unit): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        checkpoint()
        val count = input.read(buffer, 0, minOf(buffer.size, PRICE_CSV_MAX_BYTES + 1 - output.size()))
        if (count < 0) return output.toByteArray()
        if (count == 0) throw IOException()
        if (output.size() + count > PRICE_CSV_MAX_BYTES) throw PriceCsvFormatException(PriceCsvFormatError.SIZE)
        output.write(buffer, 0, count)
    }
}

internal fun ByteArray.writeInChunks(
    checkpoint: () -> Unit, write: (ByteArray, Int, Int) -> Unit
) {
    var offset = 0
    while (offset < size) {
        checkpoint()
        val count = minOf(16 * 1024, size - offset)
        write(this, offset, count)
        offset += count
    }
}

// A receiving app can open the URI after the chooser returns. Retain the private
// cache entry for a bounded lifetime and sweep it on next app start or share.
internal fun pruneExpiredPriceCsvShareCache(context: Context) {
    val expired = System.currentTimeMillis() - SHARE_TTL_MILLIS
    File(context.cacheDir, SHARE_CACHE).listFiles()?.filter { directory ->
        directory.isDirectory && directory.name.startsWith("csv-") && directory.lastModified() < expired &&
            directory.listFiles().orEmpty().all { it.lastModified() < expired }
    }?.forEach { directory ->
        directory.listFiles().orEmpty().forEach { file ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.price-csv", file)
            context.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        directory.deleteRecursively()
    }
}
