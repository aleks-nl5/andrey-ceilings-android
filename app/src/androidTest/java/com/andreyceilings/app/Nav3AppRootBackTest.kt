package com.andreyceilings.app

import android.content.Context
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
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
import com.andreyceilings.shared.measurement.MeasurementCreateDraft
import com.andreyceilings.shared.measurement.MeasurementCreateStore
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.navigation.AndroidObjectsNavigation
import com.andreyceilings.shared.navigation.rememberAndroidAppNavigation
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppQuickCreate
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.SettingsPage
import java.util.concurrent.ConcurrentLinkedQueue
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Real AppRoot, real isolated SQLCipher store, actual Activity ordinary Back entry. */
class Nav3AppRootBackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // Exercise the same adapter factory as AppRoot. A successful route pop alone
    // cannot establish that the isolated visual Back bridge admitted the gesture.
    @Test fun outerAppAdapterAdmitsProjectedEditorBackAndRejectsStaleOrigin() {
        val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(7)
        val global = AppNavigationState().selectTab(AppRoute.MEASUREMENTS)
        lateinit var adapter: AndroidObjectsNavigation
        compose.setContent {
            val navigation = rememberAndroidAppNavigation()
            SideEffect { adapter = navigation }
        }
        compose.runOnIdle {
            for (parent in listOf(project, global)) {
                val editor = parent.openCeilingWorkspace(7, 42)
                assertTrue(adapter.hasAppParent(editor))
                adapter.begin(editor, 1, 2, 3L, true)
                assertTrue(adapter.revalidate(editor, 1, 2, 3L, true))
                adapter.cancel()
                assertFalse(adapter.revalidate(editor, 1, 2, 3L, true))
                adapter.begin(editor, 1, 2, 3L, true)
                assertFalse(adapter.revalidate(editor, 1, 2, 4L, true))
                assertFalse(adapter.revalidate(editor, 1, 2, 3L, true))
                adapter.begin(editor, 1, 2, 3L, false)
                assertFalse(adapter.revalidate(editor, 1, 2, 3L, true))
            }
            adapter.reset()
        }
    }

    @Test fun quickCreateIsConsumedOnceAndTheRegistryKeepsItsDialog() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sqldelight_test_nav3_quick_create.db"
        context.deleteDatabase(name)
        try {
            CeilingsDatabase.openIsolatedForTesting(context, name, ByteArray(32) { 0x43 },
                enableWalForTesting = true).use { database ->
                val registry = AppNavigationState().selectTab(AppRoute.OBJECTS)
                val route = mutableStateOf(AppNavigationState().requestQuickCreate(AppQuickCreate.OBJECT))
                val mounted = mutableStateOf(true)
                val language = AppLanguageState(object : AppLanguageStorage {
                    override fun read(): String = "en"
                    override fun write(value: String) = Unit
                })
                compose.setContent {
                    if (mounted.value) AndroidAppLanguageResources(language) {
                        CeilingsTheme(mode = ThemeMode.LIGHT) {
                            CeilingsApp("test", database, { error("Unexpected database replacement") },
                                ThemeMode.LIGHT, {}, navigationState = route, appLanguage = language)
                        }
                    }
                }
                try {
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == registry } }
                    compose.onNodeWithText("New project").assertIsDisplayed()
                    compose.onNodeWithText("Cancel").performClick()
                    compose.onNodeWithText("New project").assertDoesNotExist()
                    compose.onNodeWithTag("global-bottom-navigation").assertIsDisplayed()
                    compose.runOnIdle { assertEquals(registry, route.value) }
                } finally {
                    compose.runOnIdle { mounted.value = false }
                    compose.waitForIdle()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun settingsBackCancelsThenCommitsAndReturnsToTheLinkedProject() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sqldelight_test_nav3_settings_return.db"
        context.deleteDatabase(name)
        try {
            CeilingsDatabase.openIsolatedForTesting(context, name, ByteArray(32) { 0x43 },
                enableWalForTesting = true).use { database ->
                val projectId = ProjectRepository(database.database).createReturningId(null, "Settings origin", createdAt = 1)
                val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(projectId)
                val settings = project.navigate(AppRoute.SETTINGS)
                val appearance = settings.openSettingsPage(SettingsPage.APPEARANCE)
                val palette = appearance.openSettingsPage(SettingsPage.PALETTE)
                val route = mutableStateOf(AppNavigationState.restore(palette.snapshot()))
                val mounted = mutableStateOf(true)
                val language = AppLanguageState(object : AppLanguageStorage {
                    override fun read(): String = "en"
                    override fun write(value: String) = Unit
                })
                compose.setContent {
                    if (mounted.value) AndroidAppLanguageResources(language) {
                        CeilingsTheme(mode = ThemeMode.LIGHT) {
                            CeilingsApp("test", database, { error("Unexpected database replacement") },
                                ThemeMode.LIGHT, {}, navigationState = route, appLanguage = language)
                        }
                    }
                }
                try {
                    compose.onNodeWithTag("settings-scroll").assertIsDisplayed()
                    seekBack(BackEventCompat.EDGE_RIGHT)
                    compose.runOnIdle {
                        assertEquals(palette, route.value)
                        compose.activity.onBackPressedDispatcher.dispatchOnBackCancelled()
                    }
                    compose.waitForIdle()
                    compose.runOnIdle { assertEquals(palette, route.value) }
                    seekBack(BackEventCompat.EDGE_RIGHT)
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == appearance } }
                    compose.onNodeWithTag("settings-scroll").assertIsDisplayed()
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == settings } }
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == project } }
                    compose.onNodeWithTag("global-bottom-navigation").assertIsDisplayed()
                } finally {
                    compose.runOnIdle { mounted.value = false }
                    compose.waitForIdle()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun ordinaryBackPreservesQuiescentPanelsAndGuardsDirtyExitWithoutWrites() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sqldelight_test_nav3_app_root_back.db"
        context.deleteDatabase(name)
        try {
            CeilingsDatabase.openIsolatedForTesting(context, name, ByteArray(32) { 0x43 },
                enableWalForTesting = true).use { database ->
                val projectId = ProjectRepository(database.database).createReturningId(null, "Test project", createdAt = 1)
                val ceilingId = MeasurementCreateStore(database.database) { 2 }.create(MeasurementCreateDraft(
                    projectId, MeasurementPrecision.ONE_MILLIMETER, "Test ceiling", "",
                    MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "5", "width" to "4")),
                ))
                val repository = MeasurementRepository(database.database)
                val original = repository.find(ceilingId)
                val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(projectId)
                val ceiling = project.openCeilingWorkspace(projectId, ceilingId)
                val route = mutableStateOf(project)
                val mounted = mutableStateOf(true)
                val editorLifetimes = ConcurrentLinkedQueue<Pair<String, Boolean>>()
                val language = AppLanguageState(object : AppLanguageStorage {
                    override fun read(): String = "en"
                    override fun write(value: String) = Unit
                })
                compose.setContent {
                    if (mounted.value) AndroidAppLanguageResources(language) {
                        CeilingsTheme(mode = ThemeMode.LIGHT) {
                            CompositionLocalProvider(
                                LocalMeasurementEditorLifecycleObserver provides { token, mounted ->
                                    editorLifetimes.add(token to mounted)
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
                    compose.waitUntil(10_000) {
                        compose.onAllNodesWithText("Test ceiling").fetchSemanticsNodes().isNotEmpty()
                    }
                    val gate = compose.runOnIdle {
                        ViewModelProvider(compose.activity)[MeasurementEditorSession::class.java].projectOperations
                    }
                    val token = compose.runOnIdle { checkNotNull(gate.tryAcquire()) }
                    try {
                        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                        compose.waitForIdle()
                        compose.runOnIdle { assertEquals(project, route.value) }
                        compose.onNodeWithText("Test ceiling").performClick()
                        compose.waitForIdle()
                        compose.runOnIdle { assertEquals(project, route.value) }
                        assertEquals(original, repository.find(ceilingId))
                    } finally {
                        compose.runOnIdle { gate.release(token) }
                    }

                    fun activeEditors(): Set<String> = editorLifetimes.groupBy { it.first }
                        .filterValues { it.last().second }.keys

                    fun openEditor(): Set<String> {
                        compose.waitUntil(10_000) {
                            compose.onAllNodesWithText("Test ceiling").fetchSemanticsNodes().isNotEmpty()
                        }
                        compose.onNodeWithText("Test ceiling").assertIsDisplayed().performClick()
                        compose.waitUntil(10_000) { compose.runOnIdle { route.value == ceiling } }
                        compose.waitUntil(10_000) {
                            compose.onAllNodesWithTag("measurement-edit-back").fetchSemanticsNodes().isNotEmpty()
                        }
                        compose.waitForIdle()
                        compose.onNodeWithTag("measurement-edit-back").assertIsDisplayed()
                        return activeEditors().also { assertEquals(1, it.size) }
                    }

                    fun assertProjectSettled() {
                        compose.waitForIdle()
                        compose.runOnIdle { assertEquals(project, route.value) }
                        compose.onNodeWithTag("global-bottom-navigation").assertIsDisplayed()
                        compose.onNodeWithTag("measurement-edit-back").assertDoesNotExist()
                        assertTrue(activeEditors().isEmpty(), "Editor survived settled pop")
                        assertEquals(original, repository.find(ceilingId))
                    }

                    for (panel in listOf("CONTOUR", "ELEMENTS", "COST", "QUOTES")) {
                        val active = openEditor()
                        compose.onNodeWithTag("measurement-edit-context-${panel.lowercase()}").performClick()
                        compose.waitForIdle()
                        assertEquals(active, activeEditors(), panel)
                        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                        assertProjectSettled()
                    }

                    for (edge in listOf(BackEventCompat.EDGE_LEFT, BackEventCompat.EDGE_RIGHT)) {
                        val active = openEditor()
                        // Real Activity input and guarded route, with the Compose
                        // clock auto-advancing. No screenshot or frame-time oracle.
                        seekBack(edge)
                        compose.runOnIdle { assertEquals(ceiling, route.value) }
                        assertEquals(active, activeEditors())
                        assertEquals(original, repository.find(ceilingId))
                        compose.runOnIdle { compose.activity.onBackPressedDispatcher.dispatchOnBackCancelled() }
                        compose.waitForIdle()
                        compose.runOnIdle { assertEquals(ceiling, route.value) }
                        compose.onNodeWithTag("measurement-edit-back").assertIsDisplayed()
                        assertEquals(active, activeEditors())
                        assertEquals(original, repository.find(ceilingId))

                        // Do not reopen or replace the same editor between gestures.
                        seekBack(edge)
                        compose.runOnIdle { assertEquals(ceiling, route.value) }
                        assertEquals(active, activeEditors())
                        assertEquals(original, repository.find(ceilingId))
                        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                        assertProjectSettled()
                    }

                    // Reopen the very same key, edit real form input, and verify
                    // ordinary Back cannot retire the editor before consent.
                    compose.onNodeWithText("Test ceiling").performClick()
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
                    val dirtyEditor = activeEditors()
                    assertEquals(1, dirtyEditor.size)
                    compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    compose.onNodeWithTag("measurement-exit-continue").assertIsDisplayed()
                    compose.runOnIdle { assertEquals(ceiling, route.value) }
                    assertEquals(dirtyEditor, activeEditors(), "Dirty Back retired an editor before consent")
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
                    compose.onNodeWithText("Test ceiling").performClick()
                    compose.waitUntil(10_000) { compose.runOnIdle { route.value == ceiling } }
                    compose.waitUntil(10_000) {
                        compose.onAllNodesWithTag("measurement-edit-back").fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithTag("measurement-edit-context-contour").performClick()
                    nameField.performScrollTo().assertTextContains("Test ceiling")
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
                    compose.runOnIdle { mounted.value = false }
                    compose.waitForIdle()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun seekBack(edge: Int) {
        compose.runOnIdle {
            compose.activity.onBackPressedDispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, edge))
        }
        compose.waitForIdle()
        compose.runOnIdle {
            compose.activity.onBackPressedDispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 0f, 0.42f, edge))
        }
        compose.waitForIdle()
    }
}
