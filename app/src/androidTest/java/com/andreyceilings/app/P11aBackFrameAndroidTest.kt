package com.andreyceilings.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.andreyceilings.shared.calendar.CalendarIntegrationWarnings
import com.andreyceilings.shared.calendar.LocalCalendarIntegrationWarnings
import androidx.compose.runtime.CompositionLocalProvider
import com.andreyceilings.shared.navigation.AppBackPreview
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppPredictiveBackSurface
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.navigation.rememberAppBackPreview
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test

class P11aBackFrameAndroidTest {
    @get:Rule val compose = createComposeRule()

    @SdkSuppress(minSdkVersion = 31)
    @Test fun availableReadbackUsesRenderedParentPixelsAndExpiresWithPresentation() {
        val root = AppNavigationState().selectTab(AppRoute.SETTINGS)
        val child = root.openSettingsPage(SettingsPage.APPEARANCE)
        val warnings = mutableStateOf(CalendarIntegrationWarnings())
        val parentDrawn = AtomicBoolean(false)
        val scene = mutableStateOf(root)
        val progress = mutableFloatStateOf(0f)
        val leftEdge = mutableStateOf(true)
        val preview = AtomicReference<AppBackPreview>()
        compose.setContent {
            CompositionLocalProvider(LocalCalendarIntegrationWarnings provides warnings.value) {
                val current = rememberAppBackPreview(LocalCalendarIntegrationWarnings.current)
                val route = scene.value
                SideEffect { preview.set(current) }
                AppPredictiveBackSurface(progress, leftEdge, current, route, route.back(), Modifier.size(100.dp)) {
                    Box(Modifier.fillMaxSize().background(if (route == root) Color.Red else Color.Blue)
                        .drawBehind { if (route == root) parentDrawn.set(true) })
                }
            }
        }

        // Require an actual parent draw, not a particular async readback
        // timing. A redraw/transition may invalidate the ticket by design;
        // the production contract then uses ordinary guarded Back.
        compose.waitUntil(5_000) { parentDrawn.get() }
        val original = compose.runOnIdle {
            preview.get().also {
                it.depart(root, child)
                scene.value = child
                progress.floatValue = 0.6f
            }
        }
        fun assertAvailableParent() {
            original.frame(child, root)?.image?.let { bitmap ->
                assertEquals(Color.Red, bitmap.toPixelMap()[bitmap.width / 2, bitmap.height / 2])
            }
        }
        compose.runOnIdle {
            assertAvailableParent()
            leftEdge.value = false
        }
        compose.runOnIdle {
            assertAvailableParent()
            progress.floatValue = 0f
            warnings.value = CalendarIntegrationWarnings(system = true)
        }
        compose.runOnIdle {
            assertNotSame(original, preview.get())
            assertNull(original.frame(child, root))
            assertNull(preview.get().frame(child, root))
        }
    }

    @SdkSuppress(minSdkVersion = 31)
    @Test fun immediateRouteChangeNeverPublishesChildPixelsAsParent() {
        val root = AppNavigationState().selectTab(AppRoute.SETTINGS)
        val child = root.openSettingsPage(SettingsPage.APPEARANCE)
        val scene = mutableStateOf(root)
        val progress = mutableFloatStateOf(0f)
        val leftEdge = mutableStateOf(true)
        val preview = AtomicReference<AppBackPreview>()
        compose.setContent {
            val current = rememberAppBackPreview(Unit)
            val route = scene.value
            SideEffect { preview.set(current) }
            AppPredictiveBackSurface(progress, leftEdge, current, route, route.back(), Modifier.size(100.dp)) {
                Box(Modifier.fillMaxSize().background(if (route == root) Color.Red else Color.Blue))
            }
        }
        // Match AppRoot: do not wait for asynchronous readback before navigation.
        compose.runOnIdle {
            preview.get().depart(root, child)
            scene.value = child
        }
        compose.runOnIdle {
            assertEquals(child, scene.value)
            val frame = preview.get().frame(child, root)
            // Either the real parent is available, or the gesture falls back
            // to ordinary Back. The newly drawn child must never be shown.
            if (frame != null) {
                val bitmap = frame.image
                assertEquals(Color.Red, bitmap.toPixelMap()[bitmap.width / 2, bitmap.height / 2])
            }
            progress.floatValue = 0.6f
        }
        compose.runOnIdle {
            preview.get().frame(child, root)?.image?.let { bitmap ->
                assertEquals(Color.Red, bitmap.toPixelMap()[bitmap.width / 2, bitmap.height / 2])
            }
            progress.floatValue = 0f
            preview.get().depart(child, root)
            scene.value = root
        }
        compose.runOnIdle {
            assertEquals(root, scene.value)
            assertNull(preview.get().frame(child, root))
        }
    }

}
