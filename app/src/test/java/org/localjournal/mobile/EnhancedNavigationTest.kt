package org.localjournal.mobile

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.isaakhanimann.journal.ui.main.navigation.Nav3TabManager
import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedMedicationBackupRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedMedicationRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ExperienceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.FAQRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.FeedbackRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhancedNavigationTest {
    @Test fun feedbackOpensWithinSettingsAndReturnsToItsRoot() {
        val manager = Nav3TabManager(
            backStacks = TopLevelDestinations.all.associateWith { NavBackStack<NavKey>(it.startRoute) },
            initialTab = TopLevelDestinations.Journal,
        )
        manager.navigate(FeedbackRoute)
        assertEquals(TopLevelDestinations.Settings, manager.selectedTab)
        assertEquals(FeedbackRoute, manager.currentBackStack.last())
        assertTrue(manager.pop())
        assertTrue(manager.isAtRoot(TopLevelDestinations.Settings))
    }
    @Test
    fun featureRoutesReturnToTheOriginalTabAndScreen() {
        val manager = Nav3TabManager(
            backStacks = TopLevelDestinations.all.associateWith { NavBackStack<NavKey>(it.startRoute) },
            initialTab = TopLevelDestinations.Journal
        )
        val experience = ExperienceRoute(42)
        for ((tab, original) in listOf(TopLevelDestinations.Journal to experience, TopLevelDestinations.Settings to FAQRoute)) {
            manager.navigate(original)
            manager.navigate(EnhancedMedicationRoute)
            manager.navigate(EnhancedMedicationBackupRoute)
            assertEquals(tab, manager.selectedTab)
            assertTrue(manager.pop())
            assertEquals(EnhancedMedicationRoute, manager.currentBackStack.last())
            assertTrue(manager.pop())
            assertEquals(original, manager.currentBackStack.last())
        }
        manager.switchToTab(TopLevelDestinations.Journal)
        assertEquals(experience, manager.currentBackStack.last())
    }
}
