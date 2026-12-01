package com.andreyceilings.app.ui.settings

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.andreyceilings.shared.profile.IssuerCrop
import com.andreyceilings.shared.profile.IssuerImageInput
import com.andreyceilings.shared.profile.IssuerImagePicker
import com.andreyceilings.shared.profile.OptimizedIssuerImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import kotlin.math.roundToInt

private const val MAX_INPUT_BYTES = 12 * 1024 * 1024
private const val MAX_SOURCE_PIXELS = 48_000_000L
private const val MAX_WORKING_PIXELS = 4_000_000L

@Composable
internal fun rememberIssuerImagePicker(): IssuerImagePicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var callback by remember { mutableStateOf<((Result<IssuerImageInput>?) -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val deliver = callback
        callback = null
        if (uri == null) deliver?.invoke(null)
        else scope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeIssuerImage(resolver, uri) }
                deliver?.invoke(Result.success(IssuerImageInput(bitmap.asImageBitmap()) { crop, signature ->
                    withContext(Dispatchers.Default) { optimizeIssuerImage(bitmap, crop, signature) }
                }))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                deliver?.invoke(Result.failure(failure))
            }
        }
    }
    return remember(launcher) {
        IssuerImagePicker { newCallback ->
            callback = newCallback
            launcher.launch("image/*")
        }
    }
}

private fun decodeIssuerImage(resolver: ContentResolver, uri: Uri): Bitmap {
    val bytes = checkNotNull(resolver.openInputStream(uri)).use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        try {
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                require(output.size() + size <= MAX_INPUT_BYTES)
                output.write(buffer, 0, size)
            }
            output.toByteArray()
        } finally {
            buffer.fill(0)
        }
    }
    try {
        require(bytes.size in 1..MAX_INPUT_BYTES)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outMimeType == "image/png" || bounds.outMimeType == "image/jpeg")
        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width > 0 && height > 0 && width.toLong() * height <= MAX_SOURCE_PIXELS)
        var sample = 1
        while (((width + sample - 1L) / sample) * ((height + sample - 1L) / sample) > MAX_WORKING_PIXELS) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
        val transform = if (bounds.outMimeType == "image/jpeg") jpegOrientation(bytes) else null
        return if (transform == null) bitmap else
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
                .also { if (it !== bitmap) bitmap.recycle() }
    } finally {
        bytes.fill(0)
    }
}

private fun jpegOrientation(bytes: ByteArray): Matrix? {
    val orientation = ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    return when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { setScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { setRotate(180f) }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { setScale(1f, -1f) }
        ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply { setRotate(90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { setRotate(90f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply { setRotate(-90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { setRotate(-90f) }
        else -> null
    }
}

private fun optimizeIssuerImage(source: Bitmap, crop: IssuerCrop, signature: Boolean): OptimizedIssuerImage {
    val x = (source.width * crop.left).roundToInt().coerceIn(0, source.width - 1)
    val y = (source.height * crop.top).roundToInt().coerceIn(0, source.height - 1)
    val right = (source.width * (1 - crop.right)).roundToInt().coerceIn(x + 1, source.width)
    val bottom = (source.height * (1 - crop.bottom)).roundToInt().coerceIn(y + 1, source.height)
    val cropped = Bitmap.createBitmap(source, x, y, right - x, bottom - y)
    val usePng = signature || source.hasAlpha()
    val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
    val mime = if (usePng) "image/png" else "image/jpeg"
    val maxHeight = if (signature) 512 else 1024
    val maxBytes = if (signature) 200 * 1024 else 500 * 1024
    val scale = minOf(1.0, 1024.0 / cropped.width, maxHeight.toDouble() / cropped.height)
    try {
        for (factor in listOf(1.0, 0.85, 0.72, 0.65)) {
            val width = (cropped.width * scale * factor).roundToInt().coerceAtLeast(1)
            val height = (cropped.height * scale * factor).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createScaledBitmap(cropped, width, height, true)
            try {
                for (quality in if (usePng) listOf(100) else listOf(94, 86, 78)) {
                    val output = ByteArrayOutputStream()
                    check(bitmap.compress(format, quality, output))
                    if (output.size() <= maxBytes) {
                        return OptimizedIssuerImage(mime, width, height, output.toByteArray())
                    }
                }
            } finally {
                if (bitmap !== cropped) bitmap.recycle()
            }
        }
    } finally {
        if (cropped !== source) cropped.recycle()
    }
    error("Could not optimize image within its storage limit")
}
