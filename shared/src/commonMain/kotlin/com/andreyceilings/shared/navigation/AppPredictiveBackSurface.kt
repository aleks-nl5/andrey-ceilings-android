package com.andreyceilings.shared.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Identifies the visible screen independently of transient commands and Back history. */
fun AppNavigationState.predictiveBackScene(clientsTab: Boolean = false): List<String> =
    copy(backStack = emptyList(), registrySourceProject = null, calendarLinkReturn = null).snapshot().let {
        if (current == AppRoute.OBJECTS && projectDetails == null && !quickMeasurement && clientsTab)
            it + "CLIENTS"
        else it
    }

/** Session-local pixels from the actual CMP surface. Never saved or exposed to accessibility. */
class AppBackPreview internal constructor(
    private val layer: GraphicsLayer,
    private val scope: CoroutineScope,
) {
    private val frames = mutableStateMapOf<List<String>, ImageBitmap>()
    private val recency = LinkedHashSet<List<String>>()
    private var drawnScene: List<String>? = null
    private var captureInProgress = false
    private val byteLimit = 32L * 1024 * 1024

    internal fun record(scene: List<String>, modifier: Modifier): Modifier = modifier.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawnScene = scene
        drawLayer(layer)
    }

    fun capture(scene: List<String>) {
        if (captureInProgress || scene != drawnScene || layer.size.width <= 0 || layer.size.height <= 0 ||
            layer.size.width.toLong() * layer.size.height * 4 > byteLimit) return
        // Start the platform copy while this scene is still drawn. Navigation need not wait for readback.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            captureInProgress = true
            val bitmap = try {
                layer.toImageBitmap()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalStateException) {
                return@launch
            } finally {
                captureInProgress = false
            }
            recency.remove(scene)
            recency.add(scene)
            frames[scene] = bitmap
            while (recency.size > 4 || frames.values.sumOf { it.width.toLong() * it.height * 4 } > byteLimit) {
                frames.remove(recency.first().also(recency::remove))
            }
        }
    }

    internal operator fun get(scene: List<String>): ImageBitmap? = frames[scene]
}

@Composable
fun rememberAppBackPreview(session: Any): AppBackPreview =
    androidx.compose.runtime.key(session) {
        val layer = rememberGraphicsLayer()
        val scope = rememberCoroutineScope()
        remember(layer, scope) { AppBackPreview(layer, scope) }
    }

@Composable
fun AppPredictiveBackSurface(
    progress: State<Float>,
    fromLeftEdge: State<Boolean>,
    preview: AppBackPreview,
    scene: List<String>,
    destination: List<String>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val frame = preview[destination]
    Box(modifier) {
        if (frame != null && progress.value > 0f) {
            Image(frame, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Activity recreation and direct entry can reach a route without a captured frame.
                val fraction = if (frame == null) 0f else progress.value.coerceIn(0f, 1f)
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
