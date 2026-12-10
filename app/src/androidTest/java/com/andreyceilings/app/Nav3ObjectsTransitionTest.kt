package com.andreyceilings.app

import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.db.createEncryptedPrototypeDriver
import com.andreyceilings.shared.measurement.MeasurementCreateDraft
import com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard
import com.andreyceilings.shared.measurement.MeasurementCreateStore
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.navigation.AndroidObjectsNavigation
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.rememberAndroidObjectsNavigation
import com.andreyceilings.shared.objects.ObjectsClientsRows
import com.andreyceilings.shared.objects.ObjectsClientsScreen
import com.andreyceilings.shared.objects.ObjectsClientsStore
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Narrow nested Objects host; the outer production adapter is covered by Nav3AppRootBackTest. */
class Nav3ObjectsTransitionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cancelKeepsTheEditorAndGuardedCommitReleasesItWithoutWriting() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "nav3-transition-compose.db"
        context.deleteDatabase(name)
        try {
            createEncryptedPrototypeDriver(context, ByteArray(32) { 0x37 }, name, enableWalForTesting = true).use { driver ->
                val database = PrototypeDatabase(driver)
                val projectId = ProjectRepository(database).createReturningId(null, "Test project", createdAt = 1)
                val ceilingId = MeasurementCreateStore(database) { 2 }.create(MeasurementCreateDraft(
                    projectId, MeasurementPrecision.ONE_MILLIMETER, "Test ceiling", "",
                    MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "5", "width" to "4")),
                ))
                val store = ObjectsClientsStore(database) { 3 }
                val repository = MeasurementRepository(database)
                val original = repository.find(ceilingId)
                val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(projectId)
                val ceiling = project.openCeilingWorkspace(projectId, ceilingId)
                val route = mutableStateOf(project)
                val generation = mutableLongStateOf(0)
                val guard = MeasurementCreateNavigationGuard()
                lateinit var navigationHost: AndroidObjectsNavigation
                compose.setContent {
                    val adapter = rememberAndroidObjectsNavigation()
                    SideEffect { navigationHost = adapter }
                    adapter.Provide(
                        route.value, { route.value }, { generation.longValue },
                        onGuardedBack = { error("The retained entry cannot request Back") },
                    ) {
                        ObjectsClientsScreen(
                            rows = ObjectsClientsRows(emptyList(), emptyList()),
                            detailsProjectId = route.value.projectDetails?.projectId,
                            detailsStore = store,
                            onOpenProject = {},
                            onCloseProject = {},
                            databaseAvailable = true,
                            onSaveClient = { _, _ -> error("Back must not write") },
                            onSaveProject = { _, _ -> error("Back must not write") },
                            onDeleteClient = { error("Back must not write") },
                            onDeleteProject = { error("Back must not write") },
                            onDial = {},
                            onExternalAction = { _, _ -> },
                            measurementEdit = route.value.measurementEdit,
                            measurementCreateNavigationGuard = guard,
                        )
                    }
                }
                compose.waitUntil(5_000) { compose.onAllNodesWithText("Test ceiling").fetchSemanticsNodes().isNotEmpty() }
                compose.runOnIdle {
                    check(navigationHost.hasLoadedParent(ceiling, store))
                    route.value = ceiling
                    generation.longValue++
                }
                compose.waitUntil(5_000) { compose.runOnIdle { guard.canPreviewExistingEditorBack(ceiling) } }
                val editorGeneration = generation.longValue
                compose.runOnIdle {
                    navigationHost.begin(ceiling, 0, 0, editorGeneration, true)
                    assertTrue(navigationHost.revalidate(ceiling, 0, 0, editorGeneration, true))
                    navigationHost.progress(ceiling, 0, 0, editorGeneration, true, 0.6f, true)
                }
                compose.waitForIdle()
                compose.runOnIdle { navigationHost.cancel() }
                compose.onNodeWithTag("measurement-edit-back").assertIsDisplayed()
                compose.runOnIdle {
                    assertEquals(ceiling, route.value)
                    navigationHost.begin(ceiling, 0, 0, editorGeneration, true)
                    assertTrue(navigationHost.revalidate(ceiling, 0, 0, editorGeneration, true))
                    navigationHost.progress(ceiling, 0, 0, editorGeneration, true, 0.6f, false)
                }
                compose.waitForIdle()
                compose.runOnIdle {
                    route.value = guard.transition(ceiling, project)
                    generation.longValue++
                    navigationHost.finish(ceiling, 0, 0, editorGeneration, true, route.value)
                }
                compose.onNodeWithTag("measurement-edit-back").assertDoesNotExist()
                compose.runOnIdle {
                    assertEquals(project, route.value)
                    assertFalse(guard.canPreviewExistingEditorBack(ceiling))
                }
                assertEquals(original, repository.find(ceilingId))
                store.closeProjectReads()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
