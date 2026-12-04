package com.andreyceilings.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.andreyceilings.shared.navigation.AppBackPreview
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppPredictiveBackSurface
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.navigation.rememberAppBackPreview
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test

class P11aBackFrameAndroidTest {
    @get:Rule val compose = createComposeRule()

    @SdkSuppress(minSdkVersion = 31)
    @Test fun readbackUsesRenderedParentPixelsAndExpiresWithPresentation() {
        val root = AppNavigationState().selectTab(AppRoute.SETTINGS)
        val child = root.openSettingsPage(SettingsPage.APPEARANCE)
        val presentation = mutableStateOf(0)
        val scene = mutableStateOf(root)
        val progress = mutableFloatStateOf(0f)
        val leftEdge = mutableStateOf(true)
        val preview = AtomicReference<AppBackPreview>()
        compose.setContent {
            val current = rememberAppBackPreview(presentation.value)
            val route = scene.value
            SideEffect { preview.set(current) }
            AppPredictiveBackSurface(progress, leftEdge, current, route, route.back(), Modifier.size(100.dp)) {
                Box(Modifier.fillMaxSize().background(if (route == root) Color.Red else Color.Blue))
            }
        }

        compose.runOnIdle { preview.get().depart(root, child) }
        compose.waitUntil(5_000) { preview.get().frame(child, root) != null }
        compose.runOnIdle {
            val bitmap = assertNotNull(preview.get().frame(child, root)).image
            assertEquals(Color.Red, bitmap.toPixelMap()[bitmap.width / 2, bitmap.height / 2])
            scene.value = child
            progress.floatValue = 0.6f
        }
        compose.runOnIdle {
            assertNotNull(preview.get().frame(child, root))
            leftEdge.value = false
            progress.floatValue = 0f
        }
        compose.runOnIdle {
            assertNotNull(preview.get().frame(child, root))
            presentation.value++
        }
        compose.runOnIdle { assertNull(preview.get().frame(child, root)) }
    }
}
