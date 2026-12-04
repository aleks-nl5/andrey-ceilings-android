package com.andreyceilings.shared.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AppBackPreview internal constructor(
    private val layer: GraphicsLayer,
    private val scope: CoroutineScope,
) {
    private val frames = BackPreviewFrames<ImageBitmap>()
    private var readback: Job? = null

    internal fun record(scene: AppNavigationState?, modifier: Modifier): Modifier = modifier.drawWithContent {
        readback?.cancel()
        frames.record(scene, IntSize(size.width.roundToInt(), size.height.roundToInt()))
        if (scene?.isBackPreviewSource() == true) {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        } else drawContent()
    }

    fun depart(scene: AppNavigationState?, child: AppNavigationState) {
        readback?.cancel()
        val ticket = frames.depart(scene, child) ?: return
        readback = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val bitmap = try {
                layer.toImageBitmap()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalStateException) {
                return@launch
            } catch (_: UnsupportedOperationException) {
                return@launch
            }
            frames.publish(ticket, IntSize(bitmap.width, bitmap.height), bitmap)
        }
    }

    fun clear() {
        readback?.cancel()
        frames.clear()
    }

    internal fun frame(origin: AppNavigationState?, destination: AppNavigationState?) = frames.frame(origin, destination)
}

@Composable
fun rememberAppBackPreview(session: Any): AppBackPreview = key(session) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val preview = remember(layer, scope) { AppBackPreview(layer, scope) }
    DisposableEffect(preview) { onDispose { preview.clear() } }
    preview
}

@Composable
fun AppPredictiveBackSurface(
    progress: State<Float>,
    fromLeftEdge: State<Boolean>,
    preview: AppBackPreview,
    scene: AppNavigationState?,
    destination: AppNavigationState?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val image = preview.frame(scene, destination)?.image
            if (image != null && progress.value > 0f && size.width == image.width.toFloat() &&
                size.height == image.height.toFloat()) drawImage(image)
        }
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val frame = preview.frame(scene, destination)
                val matchesViewport = frame != null && size.width == frame.image.width.toFloat() &&
                    size.height == frame.image.height.toFloat()
                val fraction = if (matchesViewport) progress.value.coerceIn(0f, 1f) else 0f
                val direction = if (fromLeftEdge.value) 1f else -1f
                translationX = direction * size.width * 0.25f * fraction
                scaleX = 1f - 0.035f * fraction
                scaleY = 1f - 0.035f * fraction
                shape = RoundedCornerShape((20f * fraction).dp)
                clip = fraction > 0.001f
            }.let { preview.record(scene, it) }
        ) {
            content()
        }
    }
}
