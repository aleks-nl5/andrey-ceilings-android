package com.andreyceilings.app

import android.content.Context
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.ViewModelProvider
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.ui.theme.CeilingsTheme
import com.andreyceilings.app.ui.theme.ThemeMode
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.localization.AndroidAppLanguageResources
import com.andreyceilings.shared.localization.AppLanguageState
import com.andreyceilings.shared.localization.AppLanguageStorage
import com.andreyceilings.shared.measurement.LocalMeasurementEditorLifecycleObserver
import com.andreyceilings.shared.measurement.LocalMeasurementPanelDrawObserver
import com.andreyceilings.shared.measurement.MeasurementCreateDraft
import com.andreyceilings.shared.measurement.MeasurementCreateStore
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.objects.LocalProjectDetailsLayoutObserver
import com.andreyceilings.shared.ui.CeilingsWorkspaceScaffold
import java.util.concurrent.ConcurrentLinkedQueue
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Opt-in visual diagnostics: original frame assertions retained, not an ordinary CI gate. */
class Nav3AppRootVisualDiagnosticTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun ordinaryBackPreservesQuiescentPanelsAndGuardsDirtyExitWithoutWrites() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sqldelight_test_nav3_app_root_visual.db"
        context.deleteDatabase(name)
        try {
            CeilingsDatabase.openIsolatedForTesting(context, name, ByteArray(32) { 0x43 },
                enableWalForTesting = true).use { database ->
                val projectId = ProjectRepository(database.database).createReturningId(null, "N0 project", createdAt = 1)
                val ceilingId = MeasurementCreateStore(database.database) { 2 }.create(MeasurementCreateDraft(
                    projectId, MeasurementPrecision.ONE_MILLIMETER, "N0 ceiling", "",
                    MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "5", "width" to "4")),
                ))
                val repository = MeasurementRepository(database.database)
                val original = repository.find(ceilingId)
                val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(projectId)
                val ceiling = project.openCeilingWorkspace(projectId, ceilingId)
                val route = mutableStateOf(project)
                val mounted = mutableStateOf(true)
                val draws = ConcurrentLinkedQueue<Pair<String, Boolean>>()
                val editorLifetimes = ConcurrentLinkedQueue<Pair<String, Boolean>>()
                val projectFrames = ConcurrentLinkedQueue<ProjectFrame>()
                val drawMarker = mutableStateOf(false)
                val language = AppLanguageState(object : AppLanguageStorage {
                    override fun read(): String = "en"
                    override fun write(value: String) = Unit
                })
                compose.setContent {
                    if (mounted.value) AndroidAppLanguageResources(language) {
                        CeilingsTheme(mode = ThemeMode.LIGHT) {
                            CompositionLocalProvider(
                                LocalMeasurementPanelDrawObserver provides { panel, active ->
                                    draws.add(panel to active)
                                    if (drawMarker.value) {
                                        val side = 32.dp.toPx()
                                        drawRect(Color.Magenta, Offset((size.width - side) / 2f, (size.height - side) / 2f),
                                            Size(side, side))
                                    }
                                },
                                LocalMeasurementEditorLifecycleObserver provides { token, mounted ->
                                    editorLifetimes.add(token to mounted)
                                },
                                LocalProjectDetailsLayoutObserver provides { active, top, bottom, status ->
                                    projectFrames.add(ProjectFrame(active, top, bottom, status))
                                },
                            ) {
                                CeilingsApp("test", database, { error("Unexpected database replacement") },
                                    ThemeMode.LIGHT, {}, navigationState = route, appLanguage = language)
                            }
                        }
                    }
                }
                try {
                    // Exercise the real host admission check independently of
                    // repository scheduling. This holds the exact shared gate,
                    // not a fake navigation flag; it is not a real write test.
                    if (BuildConfig.OBJECTS_NAV3_ENABLED) {
                        compose.waitUntil(10_000) {
                            compose.onAllNodesWithText("N0 ceiling").fetchSemanticsNodes().isNotEmpty()
                        }
                        val gate = compose.runOnIdle {
                            ViewModelProvider(compose.activity)[MeasurementEditorSession::class.java].projectOperations
                        }
                        val token = compose.runOnIdle { checkNotNull(gate.tryAcquire()) }
                        try {
                            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                            compose.waitForIdle()
                            compose.runOnIdle { assertEquals(project, route.value) }
                            compose.onNodeWithText("N0 ceiling").performClick()
                            compose.waitForIdle()
                            compose.runOnIdle { assertEquals(project, route.value) }
                            assertEquals(original, repository.find(ceilingId))
                        } finally {
                            compose.runOnIdle { gate.release(token) }
                        }
                    }
                    for (panel in listOf("CONTOUR", "ELEMENTS", "COST", "QUOTES")) {
                        compose.waitUntil(10_000) {
                            compose.onAllNodesWithText("N0 ceiling").fetchSemanticsNodes().isNotEmpty()
                        }
                        compose.onNodeWithText("N0 ceiling").performClick()
                        compose.waitUntil(10_000) { compose.runOnIdle { route.value == ceiling } }
                        compose.waitUntil(10_000) {
                            compose.onAllNodesWithTag("measurement-edit-back").fetchSemanticsNodes().isNotEmpty()
                        }
                        draws.clear()
                        // Select the real context tab, not a surrogate model or route.
                        val tag = "measurement-edit-context-${panel.lowercase()}"
                        compose.onNodeWithTag(tag).performClick()
                        // The contour tab may already be selected, hence its draw
                        // could be reused; other modes must draw after selection.
                        if (panel != "CONTOUR") compose.waitUntil(10_000) { draws.contains(panel to true) }
                        compose.waitForIdle()
                        compose.mainClock.autoAdvance = false
                        try {
                            draws.clear()
                            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                            // Sample before the 225 ms Shared Axis pop completes.
                            // The platform draw is separate from the Compose clock.
                            compose.mainClock.advanceTimeBy(80)
                            compose.waitForIdle()
                            compose.runOnIdle { assertEquals(project, route.value, panel) }
                            if (BuildConfig.OBJECTS_NAV3_ENABLED) {
                                assertTrue(draws.contains(panel to false), "No outgoing panel draw: $panel")
                                compose.onNodeWithTag("measurement-edit-back").assertDoesNotExist()
                            }
                            compose.mainClock.advanceTimeBy(400)
                            compose.waitForIdle()
                        } finally {
                            compose.mainClock.autoAdvance = true
                        }
                        compose.onNodeWithTag("measurement-edit-back").assertDoesNotExist()
                        compose.runOnIdle { assertEquals(project, route.value, panel) }
                        assertEquals(original, repository.find(ceilingId), panel)
                    }

                    if (BuildConfig.OBJECTS_NAV3_ENABLED) {
                        drawMarker.value = true
                        for (edge in listOf(BackEventCompat.EDGE_LEFT, BackEventCompat.EDGE_RIGHT)) {
                            compose.waitUntil(10_000) { projectFrames.any(ProjectFrame::active) }
                            val settledParent = checkNotNull(projectFrames.lastOrNull { it.active }).copy(active = false)
                            projectFrames.clear()
                            compose.mainClock.autoAdvance = false
                            try {
                                compose.onNodeWithText("N0 ceiling").performClick()
                                repeat(4) { advanceAndDraw(16) }
                                compose.runOnIdle { assertEquals(ceiling, route.value) }
                                assertStableParentFrames(projectFrames, settledParent, "Outgoing")
                                advanceAndDraw(400)
                            } finally {
                                compose.mainClock.autoAdvance = true
                            }
                            compose.waitUntil(10_000) {
                                compose.onAllNodesWithTag("measurement-edit-back").fetchSemanticsNodes().isNotEmpty()
                            }
                            compose.waitForIdle()
                            compose.mainClock.autoAdvance = false
                            try {
                                projectFrames.clear()
                                val initialMarker = markerSample()
                                val full = initialMarker.strength
                                assertTrue(full > 0.95f, "Editor marker missing: $full")
                                val firstTrace = mutableListOf<String>()
                                fun traceFrame(trace: MutableList<String>, phase: String) {
                                    val frame = markerSample()
                                    trace.add("$phase:$frame draws=${draws.size} lastDraw=${draws.lastOrNull()} parent=${projectFrames.lastOrNull()}")
                                }
                                seekBack(edge) { phase -> traceFrame(firstTrace, phase) }
                                val previewMarker = markerSample()
                                val preview = previewMarker.strength
                                assertTrue(preview > 0.1f && preview < full - 0.04f, "Expected an intermediate faded editor: $preview")
                                // English/LTR test fixture: both gesture edges move
                                // the outgoing editor in the logical Back direction.
                                assertTrue(previewMarker.centerX > initialMarker.centerX + 2f,
                                    "Expected horizontal Back motion: ${initialMarker.centerX} → ${previewMarker.centerX}")
                                assertStableParentFrames(projectFrames, settledParent, "Preview")
                                compose.runOnIdle { compose.activity.onBackPressedDispatcher.dispatchOnBackCancelled() }
                                advanceAndDraw(16)
                                compose.runOnIdle { assertEquals(ceiling, route.value) }
                                val firstCancel = markerStrength()
                                assertTrue(firstCancel > 0.1f && firstCancel < full - 0.02f, "Cancel jumped: $firstCancel")
                                advanceAndDraw(650)
                                val restoredMarker = markerSample()
                                assertTrue(restoredMarker.strength > 0.95f)
                                assertTrue(kotlin.math.abs(restoredMarker.centerX - initialMarker.centerX) <= 2f,
                                    "Cancel did not restore horizontal position")
                                assertTrue(editorLifetimes.groupBy { it.first }.count { it.value.last().second } == 1)

                                // A fully opaque screenshot is not sufficient to prove
                                // the cancelled NavDisplay seek coroutine has settled.
                                // Drain the test clock with auto-advance before admitting
                                // a new gesture on the same entry.
                                compose.mainClock.autoAdvance = true
                                compose.waitForIdle()
                                compose.mainClock.autoAdvance = false
                                val beforeSecondGesture = markerSample()
                                assertTrue(beforeSecondGesture.strength > 0.95f,
                                    "Editor not settled before second gesture: $beforeSecondGesture")
                                val secondTrace = mutableListOf<String>()
                                draws.clear()
                                projectFrames.clear()
                                seekBack(edge) { phase -> traceFrame(secondTrace, phase) }
                                val secondPreview = markerSample()
                                val beforeCommit = secondPreview.strength
                                assertTrue(beforeCommit > 0.1f && beforeCommit < beforeSecondGesture.strength - 0.04f,
                                    "Second seek not visibly intermediate: edge=$edge start=$beforeSecondGesture preview=$secondPreview firstTrace=$firstTrace secondTrace=$secondTrace")
                                assertTrue(secondPreview.centerX > beforeSecondGesture.centerX + 2f,
                                    "Second seek did not translate: edge=$edge start=$beforeSecondGesture preview=$secondPreview")
                                draws.clear()
                                compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                                advanceAndDraw(16)
                                compose.runOnIdle { assertEquals(project, route.value) }
                                val firstCommit = markerStrength()
                                assertTrue(draws.contains("CONTOUR" to false), "Commit disposed the editor before an outgoing draw")
                                assertTrue(firstCommit > 0.1f && firstCommit <= beforeCommit + 0.10f, "Commit jumped: edge=$edge $beforeCommit → $firstCommit")
                                advanceAndDraw(48)
                                assertTrue(markerStrength() < firstCommit - 0.03f, "Commit did not fade on subsequent frames: edge=$edge first=$firstCommit")
                                advanceAndDraw(650)
                                assertTrue(markerStrength() < 0.9f, "The marker survived settlement")
                                compose.onNodeWithTag("global-bottom-navigation").assertIsDisplayed()
                                compose.onNodeWithTag("measurement-edit-back").assertDoesNotExist()
                                assertTrue(editorLifetimes.groupBy { it.first }.none { it.value.last().second })
                            } finally {
                                compose.mainClock.autoAdvance = true
                            }
                            assertEquals(original, repository.find(ceilingId))
                        }
                        drawMarker.value = false
                    }

                    // Reopen the very same key, edit real form input, and verify
                    // ordinary Back cannot retire the editor before consent.
                    compose.onNodeWithText("N0 ceiling").performClick()
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == ceiling } }
                    compose.waitUntil(10_000) {
                        compose.onAllNodesWithTag("measurement-edit-back").fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithTag("measurement-edit-context-contour").performClick()
                    val nameField = compose.onNodeWithTag("measurement-edit-contour-name")
                    nameField.performScrollTo().performTextReplacement("Unsaved ceiling")
                    // Leaving the field commits its input group, not a database write.
                    compose.onNodeWithTag("measurement-edit-context-cost").performClick()
                    compose.waitForIdle()
                    draws.clear()
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.onNodeWithTag("measurement-exit-continue").assertIsDisplayed()
                    compose.runOnIdle { assertEquals(ceiling, route.value) }
                    assertTrue(draws.none { !it.second }, "Dirty Back retired an editor before consent")
                    assertEquals(original, repository.find(ceilingId))
                    compose.onNodeWithTag("measurement-exit-continue").performClick()
                    compose.onNodeWithTag("measurement-edit-context-contour").performClick()
                    nameField.performScrollTo().assertTextContains("Unsaved ceiling")
                    compose.onNodeWithTag("measurement-edit-context-cost").performClick()
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.onNodeWithTag("measurement-exit-discard").assertIsDisplayed().performClick()
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == project } }
                    compose.onNodeWithTag("measurement-edit-back").assertDoesNotExist()
                    assertEquals(original, repository.find(ceilingId))

                    // Same route ID, new incarnation: discarded form state must
                    // not be restored by a retained entry or deferred callback.
                    compose.onNodeWithText("N0 ceiling").performClick()
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == ceiling } }
                    compose.waitUntil(10_000) {
                        compose.onAllNodesWithTag("measurement-edit-back").fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithTag("measurement-edit-context-contour").performClick()
                    nameField.performScrollTo().assertTextContains("N0 ceiling")
                    compose.onNodeWithTag("measurement-edit-context-cost").performClick()
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == project } }
                    compose.onNodeWithTag("measurement-exit-continue").assertDoesNotExist()
                    assertEquals(original, repository.find(ceilingId))
                    compose.waitForIdle()
                    val lifetimes = editorLifetimes.groupBy { it.first }.values
                    assertTrue(lifetimes.size >= 6)
                    assertTrue(lifetimes.all { events -> events.map { it.second } == listOf(true, false) })
                } finally {
                    compose.mainClock.autoAdvance = true
                    compose.runOnIdle { mounted.value = false }
                    compose.waitForIdle()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun firstWorkspaceDrawUsesMeasuredHeaderAndSafeInset() {
        val heights = ConcurrentLinkedQueue<Dp>()
        compose.setContent {
            CeilingsTheme(mode = ThemeMode.LIGHT) {
                CeilingsWorkspaceScaffold(
                    safePadding = PaddingValues(top = 11.dp, bottom = 17.dp),
                    keyboard = WindowInsets(0, 0, 0, 0),
                    fullscreen = false,
                    header = { Spacer(Modifier.height(96.dp)) },
                    overlay = {},
                ) { headerHeight ->
                    Box(Modifier.fillMaxSize().drawBehind { heights.add(headerHeight) })
                }
            }
        }
        compose.waitUntil(10_000) { heights.isNotEmpty() }
        // Compare in Dp so the tolerance covers rounding to actual device pixels.
        assertTrue((heights.first().value - 107f) in -1f..1f, "First draw used ${heights.first()}")
    }

    private data class ProjectFrame(val active: Boolean, val top: Int, val bottom: Int, val status: Int)

    private fun assertStableParentFrames(frames: ConcurrentLinkedQueue<ProjectFrame>, expected: ProjectFrame, phase: String) {
        val observed = frames.filterNot { it.active }
        assertTrue(observed.isNotEmpty(), "$phase: no inactive parent draw observed")
        assertTrue(observed.all { it == expected }, "$phase: parent padding or status offset changed: expected=$expected, observed=${observed.distinct()}")
    }

    private fun advanceAndDraw(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun seekBack(edge: Int, trace: (String) -> Unit = {}) {
        compose.runOnIdle {
            compose.activity.onBackPressedDispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, edge))
        }
        advanceAndDraw(32)
        trace("start+32ms")
        compose.runOnIdle {
            compose.activity.onBackPressedDispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 0f, 0.42f, edge))
        }
        repeat(4) {
            advanceAndDraw(16)
            trace("progress42+${(it + 1) * 16}ms")
        }
    }

    private data class MarkerSample(val strength: Float, val centerX: Float)

    private fun markerStrength(): Float = markerSample().strength

    private fun markerSample(): MarkerSample {
        val image = compose.onRoot().captureToImage().toPixelMap()
        var strength = 0f
        fun chroma(x: Int, y: Int): Float {
            val pixel = image[x, y]
            // Magenta's red/blue combination disappears as the marker blends
            // into the neutral project page underneath the retained editor.
            return minOf(pixel.red, pixel.blue) - pixel.green
        }
        for (y in 0 until image.height step 2) for (x in 0 until image.width step 2) {
            strength = maxOf(strength, chroma(x, y))
        }
        var xSum = 0.0
        var count = 0
        if (strength > 0.1f) {
            for (y in 0 until image.height step 2) for (x in 0 until image.width step 2) {
                if (chroma(x, y) >= strength * 0.9f) {
                    xSum += x
                    count++
                }
            }
        }
        return MarkerSample(strength, if (count > 0) (xSum / count).toFloat() else Float.NaN)
    }
}
