package com.andreyceilings.app

import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppQuickCreate
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.SettingsPage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupRouteAdmissionTest {
    @Test fun rootAndNestedNavigationRemainAvailableBeforeBusinessAdmission() {
        val initial = AppNavigationState()
        for (tab in AppRoute.entries) {
            assertTrue(startupNavigationAllowedWithoutDatabase(initial, initial.selectTab(tab)))
        }
        val objects = initial.selectTab(AppRoute.OBJECTS)
        assertTrue(startupNavigationAllowedWithoutDatabase(objects, objects.back()))
        assertFalse(startupRouteMayRenderWithoutDatabase(objects, opening = true))
    }

    @Test fun restoredEditorIsRetainedButCannotMountAndCanExit() {
        val root = AppNavigationState().selectTab(AppRoute.OBJECTS)
        val project = root.openProject(7)
        val restored = project.openCeilingWorkspace(7, 9)
        assertFalse(startupRouteMayRenderWithoutDatabase(restored, opening = true))
        assertFalse(startupRouteMayRenderWithoutDatabase(restored, opening = false))
        assertTrue(startupNavigationAllowedWithoutDatabase(restored, restored.back()))
        assertTrue(startupNavigationAllowedWithoutDatabase(restored, restored.selectTab(AppRoute.SETTINGS)))
        assertFalse(startupNavigationAllowedWithoutDatabase(root, project))
        assertFalse(startupNavigationAllowedWithoutDatabase(project, project.createMeasurement(7)))
        assertFalse(startupNavigationAllowedWithoutDatabase(root, root.requestQuickCreate(AppQuickCreate.OBJECT)))
        assertFalse(startupNavigationAllowedWithoutDatabase(root, root.requestQuickCreate(AppQuickCreate.MEASUREMENT)))
    }

    @Test fun settingsShellIsAvailableButRestoreWaitsForOpeningOutcome() {
        val settings = AppNavigationState().selectTab(AppRoute.SETTINGS)
        val appearance = settings.openSettingsPage(SettingsPage.APPEARANCE)
        val restore = settings.openSettingsPage(SettingsPage.DATA).openSettingsPage(SettingsPage.RESTORE)
        assertTrue(startupRouteMayRenderWithoutDatabase(settings, opening = true))
        assertTrue(startupRouteMayRenderWithoutDatabase(appearance, opening = true))
        assertFalse(startupRouteMayRenderWithoutDatabase(restore, opening = true))
        assertTrue(startupRouteMayRenderWithoutDatabase(restore, opening = false))
        assertTrue(startupNavigationAllowedWithoutDatabase(restore, restore.back()))
    }
}
