package com.isaakhanimann.journal.ui.main.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.isaakhanimann.journal.ui.theme.LibraryCardKey
import com.isaakhanimann.journal.ui.theme.LocalLibraryList
import com.isaakhanimann.journal.ui.theme.revealBounds
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.isaakhanimann.journal.ui.VOLUMETRIC_DOSE_ARTICLE_URL
import com.isaakhanimann.journal.ui.main.navigation.routes.AddCustomSubstanceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.AddCustomUnitsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.AddIngestionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.AddRatingRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.AddTimedNoteRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.AdministrationRouteExplanationRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CalendarRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CategoryRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CheckInteractionsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CheckSaferUseRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ChooseDoseCustomUnitRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ChooseDoseRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ChooseRouteOfAddCustomUnitRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ChooseRouteOfAddIngestionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ChooseTimeRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CombinationSettingsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CustomChooseDoseRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CustomChooseRouteRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CustomUnitArchiveRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.CustomUnitsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.DonateRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.DosageExplanationOnJournalTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.DosageExplanationOnSaferTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.DosageExplanationOnSubstancesTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.DosageGuideRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.DrugTestingRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EditCustomSubstanceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EditCustomUnitRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EditExperienceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EditRatingRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EditTimedNoteRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ExperienceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ExplainTimelineOnJournalTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ExplainTimelineOnSubstancesTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ExtensionPackRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.FAQRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.FeedbackRoute
import com.isaakhanimann.journal.ui.tabs.settings.FeedbackScreen
import com.isaakhanimann.journal.ui.main.navigation.routes.FinishAddCustomUnitRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.IconPickerRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.IngestionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.JournalRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.JournalTabUrlRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.PreferencesRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.QuickTimedNoteRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.ReagentTestingRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferHallucinogensOnSubstancesTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferHallucinogensRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferSniffingOnJournalTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferStimulantsOnSubstancesTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferStimulantsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SaferTabUrlRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedHrtRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedHrtSubstanceRoute
import org.localjournal.mobile.SubstanceReminderCard
import androidx.compose.runtime.LaunchedEffect
import org.localjournal.mobile.substanceReminderKey
import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedMedicationRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.EnhancedMedicationBackupRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SettingsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.HrtTrackerRoute
import org.localjournal.mobile.hrt.HrtTrackerScreen
import com.isaakhanimann.journal.ui.main.navigation.routes.LibraryCategoryRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.StatsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstanceColorsRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstanceCompanionRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstanceRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstancesRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.SubstancesTabUrlRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.TimeCapsuleRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.TimelineScreenRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.VolumetricDosingOnJournalTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.VolumetricDosingOnSaferTabRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.VolumetricDosingOnSubstancesTabRoute
import com.isaakhanimann.journal.ui.tabs.journal.JournalScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.ChooseDoseScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.ChooseDoseViewModel
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.customsubstance.CustomChooseDose
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.customsubstance.CustomChooseDoseViewModel
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.customunit.ChooseDoseCustomUnitScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.customunit.ChooseDoseCustomUnitViewModel
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.interactions.CheckInteractionsScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.interactions.CheckInteractionsViewModel
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.route.ChooseRouteScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.route.ChooseRouteViewModel
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.route.CustomSubstanceChooseRouteScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.saferuse.CheckSaferUseScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.saferuse.SaferUseViewModel
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.search.AddIngestionSearchScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.time.FinishIngestionScreen
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.time.FinishIngestionScreenViewModel
import com.isaakhanimann.journal.ui.tabs.journal.calendar.CalendarJournalScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.OneExperienceScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.OneExperienceViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.edit.EditExperienceScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.edit.EditExperienceViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.editingestion.EditIngestionScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.editingestion.EditIngestionViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.rating.add.AddRatingScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.rating.add.AddRatingViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.rating.edit.EditRatingScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.rating.edit.EditRatingViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timednote.add.AddTimedNoteScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.timednote.add.AddTimedNoteViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timednote.add.QuickTimedNoteScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.timednote.add.QuickTimedNoteViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timednote.edit.EditTimedNoteScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.timednote.edit.EditTimedNoteViewModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.ExplainTimelineScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.screen.TimelineScreen
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.screen.TimelineScreenViewModel
import com.isaakhanimann.journal.ui.tabs.journal.timecapsule.TimeCapsuleScreen
import com.isaakhanimann.journal.ui.tabs.safer.DoseExplanationScreen
import com.isaakhanimann.journal.ui.tabs.safer.DoseGuideScreen
import com.isaakhanimann.journal.ui.tabs.safer.DrugTestingScreen
import com.isaakhanimann.journal.ui.tabs.safer.ReagentTestingScreen
import com.isaakhanimann.journal.ui.tabs.safer.RouteExplanationScreen
import com.isaakhanimann.journal.ui.tabs.safer.SaferHallucinogensScreen
import com.isaakhanimann.journal.ui.tabs.safer.SaferUseScreen
import com.isaakhanimann.journal.ui.tabs.safer.VolumetricDosingScreen
import com.isaakhanimann.journal.ui.tabs.search.SearchScreen
import com.isaakhanimann.journal.ui.tabs.search.SearchViewModel
import com.isaakhanimann.journal.ui.tabs.search.custom.AddCustomSubstance
import com.isaakhanimann.journal.ui.tabs.search.custom.EditCustomSubstance
import com.isaakhanimann.journal.ui.tabs.search.custom.EditCustomSubstanceViewModel
import com.isaakhanimann.journal.ui.tabs.search.substance.SaferSniffingScreen
import com.isaakhanimann.journal.ui.tabs.search.substance.SaferStimulantsScreen
import com.isaakhanimann.journal.ui.tabs.search.substance.SubstanceScreen
import com.isaakhanimann.journal.ui.tabs.search.substance.SubstanceViewModel
import com.isaakhanimann.journal.ui.tabs.search.substance.UrlScreen
import com.isaakhanimann.journal.ui.tabs.search.substance.category.CategoryScreen
import com.isaakhanimann.journal.ui.tabs.search.substance.category.CategoryViewModel
import com.isaakhanimann.journal.ui.tabs.settings.DonateScreen
import com.isaakhanimann.journal.ui.tabs.settings.ExtensionPackScreen
import com.isaakhanimann.journal.ui.tabs.settings.FAQScreen
import com.isaakhanimann.journal.ui.tabs.settings.IconPickerScreen
import com.isaakhanimann.journal.ui.tabs.settings.PreferencesScreen
import com.isaakhanimann.journal.ui.tabs.settings.SettingsScreen
import com.isaakhanimann.journal.ui.tabs.settings.colors.SubstanceColorsScreen
import com.isaakhanimann.journal.ui.tabs.settings.combinations.CombinationSettingsScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.CustomUnitsScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.add.ChooseRouteDuringAddCustomUnitScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.add.ChooseSubstanceScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.add.FinishAddCustomUnitScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.add.FinishAddCustomUnitViewModel
import com.isaakhanimann.journal.ui.tabs.settings.customunits.archive.CustomUnitArchiveScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.edit.EditCustomUnitScreen
import com.isaakhanimann.journal.ui.tabs.settings.customunits.edit.EditCustomUnitViewModel
import com.isaakhanimann.journal.ui.tabs.stats.StatsScreen
import com.isaakhanimann.journal.ui.tabs.stats.substancecompanion.SubstanceCompanionScreen
import com.isaakhanimann.journal.ui.tabs.stats.substancecompanion.SubstanceCompanionViewModel
import com.isaakhanimann.journal.ui.utils.rememberOpenLink

/**
 * Registers every app destination with Nav3's key-to-content provider.
 *
 * A destination whose ViewModel needs its navigation argument receives the key through the
 * ViewModel's assisted factory; the `NavEntryDecorator`s in `Nav3TabManager.decoratedEntries`
 * scope the resulting ViewModel to the entry it was created for.
 */
fun nav3EntryProvider(manager: Nav3TabManager, onJournalSaved: () -> Unit) = entryProvider<NavKey> {
    entry<JournalRoute>(metadata = mapOf(DATE_MOTION_ROLE to DateMotionRole.List)) {
        JournalScreen(
            navigateToExperiencePopNothing = { manager.navigate(ExperienceRoute(it)) },
            navigateToAddIngestion = { manager.navigate(AddIngestionRoute) },
            navigateToCalendar = { manager.navigate(CalendarRoute) },
            navigateToQuickTimedNote = { manager.navigate(QuickTimedNoteRoute(it)) },
            navigateToMedication = { manager.navigate(EnhancedMedicationRoute) }
        )
    }
    entry<EditExperienceRoute> { route ->
        EditExperienceScreen(
            onSaved = {
                if (manager.currentBackStack.lastOrNull() == route) manager.pop()
                onJournalSaved()
            },
            viewModel = hiltViewModel<EditExperienceViewModel, EditExperienceViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<AddRatingRoute> { route ->
        AddRatingScreen(
            viewModel = hiltViewModel<AddRatingViewModel, AddRatingViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateBack = { manager.pop() }
        )
    }
    entry<AddTimedNoteRoute> { route ->
        AddTimedNoteScreen(
            viewModel = hiltViewModel<AddTimedNoteViewModel, AddTimedNoteViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateBack = { manager.pop() }
        )
    }
    entry<QuickTimedNoteRoute> { route ->
        QuickTimedNoteScreen(
            viewModel = hiltViewModel<QuickTimedNoteViewModel, QuickTimedNoteViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateBack = { manager.pop() }
        )
    }
    entry<TimeCapsuleRoute> {
        TimeCapsuleScreen(
            navigateBack = { manager.pop() },
            navigateToExperience = { manager.navigate(ExperienceRoute(it)) }
        )
    }
    entry<EditRatingRoute> { route ->
        EditRatingScreen(
            viewModel = hiltViewModel<EditRatingViewModel, EditRatingViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateBack = { manager.pop() }
        )
    }
    entry<EditTimedNoteRoute> { route ->
        EditTimedNoteScreen(
            viewModel = hiltViewModel<EditTimedNoteViewModel, EditTimedNoteViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateBack = { manager.pop() }
        )
    }
    entry<TimelineScreenRoute> { route ->
        TimelineScreen(
            viewModel = hiltViewModel<TimelineScreenViewModel, TimelineScreenViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<VolumetricDosingOnJournalTabRoute> {
        VolumetricDosingScreen {
            manager.navigate(JournalTabUrlRoute(VOLUMETRIC_DOSE_ARTICLE_URL))
        }
    }
    entry<ExperienceRoute>(metadata = mapOf(DATE_MOTION_ROLE to DateMotionRole.Reader)) { route ->
        OneExperienceScreen(
            viewModel = hiltViewModel<OneExperienceViewModel, OneExperienceViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateToAddIngestionSearch = { manager.navigate(AddIngestionRoute) },
            navigateToExplainTimeline = { manager.navigate(ExplainTimelineOnJournalTabRoute) },
            navigateToEditExperienceScreen = { manager.navigate(EditExperienceRoute(route.experienceId)) },
            navigateToIngestionScreen = { manager.navigate(IngestionRoute(it)) },
            navigateBack = { manager.pop() },
            navigateToAddRatingScreen = { manager.navigate(AddRatingRoute(route.experienceId)) },
            navigateToAddTimedNoteScreen = { manager.navigate(AddTimedNoteRoute(route.experienceId)) },
            navigateToURL = { manager.navigate(JournalTabUrlRoute(it)) },
            navigateToEditRatingScreen = { manager.navigate(EditRatingRoute(it)) },
            navigateToTimelineScreen = { consumer, substance ->
                manager.navigate(TimelineScreenRoute(consumer, route.experienceId, substance))
            },
            navigateToEditTimedNoteScreen = {
                manager.navigate(EditTimedNoteRoute(it, route.experienceId))
            }
        )
    }
    entry<IngestionRoute> { route ->
        EditIngestionScreen(
            viewModel = hiltViewModel<EditIngestionViewModel, EditIngestionViewModel.Factory>(
                creationCallback = { it.create(route) }
            ),
            navigateBack = { manager.pop() }
        )
    }
    entry<JournalTabUrlRoute> { route -> UrlScreen(url = route.url, onHandled = { manager.pop() }) }
    entry<ExplainTimelineOnJournalTabRoute> { ExplainTimelineScreen() }
    entry<DosageExplanationOnJournalTabRoute> { DoseExplanationScreen() }
    entry<SaferSniffingOnJournalTabRoute> { SaferSniffingScreen() }
    entry<CalendarRoute> { CalendarJournalScreen { manager.navigate(ExperienceRoute(it)) } }

    entry<AddIngestionRoute> {
        AddIngestionSearchScreen(
            navigateToCheckInteractions = { manager.navigate(CheckInteractionsRoute(it)) },
            navigateToCheckSaferUse = { manager.navigate(CheckSaferUseRoute(it)) },
            navigateToCustomSubstanceChooseRoute = {
                manager.navigate(CustomChooseRouteRoute(it))
            },
            navigateToChooseTime = { substanceName, route, dose, units, estimate, sd, customUnit, releaseForm ->
                manager.navigate(
                    ChooseTimeRoute(route, estimate, units, dose, sd, substanceName, customUnitId = customUnit, releaseForm = releaseForm)
                )
            },
            navigateToCustomDose = { customSubstanceId, route ->
                manager.navigate(CustomChooseDoseRoute(customSubstanceId, route))
            },
            navigateToDose = { substanceName, route ->
                manager.navigate(ChooseDoseRoute(substanceName, route))
            },
            navigateToChooseRoute = { manager.navigate(ChooseRouteOfAddIngestionRoute(it)) },
            navigateToAddCustomSubstanceScreen = { manager.navigate(AddCustomSubstanceRoute) },
            navigateToCustomUnitChooseDose = { manager.navigate(ChooseDoseCustomUnitRoute(it)) }
        )
    }
    entry<CheckInteractionsRoute> { route ->
        CheckInteractionsScreen(
            navigateToNext = { manager.navigate(ChooseRouteOfAddIngestionRoute(route.substanceName)) },
            navigateToURL = { manager.navigate(JournalTabUrlRoute(it)) },
            viewModel = hiltViewModel<CheckInteractionsViewModel, CheckInteractionsViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<CheckSaferUseRoute> { route ->
        CheckSaferUseScreen(
            navigateToNext = { manager.navigate(CheckInteractionsRoute(route.substanceName)) },
            viewModel = hiltViewModel<SaferUseViewModel, SaferUseViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<ChooseDoseCustomUnitRoute> { route ->
        ChooseDoseCustomUnitScreen(
            navigateToChooseTimeAndMaybeColor = { administrationRoute, units, estimate, dose, sd, substanceName, customUnitId ->
                manager.navigate(ChooseTimeRoute(administrationRoute, estimate, units, dose, sd, substanceName, customUnitId = customUnitId))
            },
            viewModel = hiltViewModel<ChooseDoseCustomUnitViewModel, ChooseDoseCustomUnitViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<ChooseRouteOfAddIngestionRoute> { route ->
        ChooseRouteScreen(
            navigateToChooseDose = { manager.navigate(ChooseDoseRoute(route.substanceName, it)) },
            navigateToURL = { manager.navigate(JournalTabUrlRoute(it)) },
            navigateToRouteExplanationScreen = { manager.navigate(AdministrationRouteExplanationRoute) },
            viewModel = hiltViewModel<ChooseRouteViewModel, ChooseRouteViewModel.Factory>(
                creationCallback = { it.create(route.substanceName) }
            )
        )
    }
    entry<CustomChooseRouteRoute> { route ->
        CustomSubstanceChooseRouteScreen { manager.navigate(CustomChooseDoseRoute(route.customSubstanceId, it)) }
    }
    entry<CustomChooseDoseRoute> { route ->
        CustomChooseDose(
            navigateToChooseTimeAndMaybeColor = { units, estimate, dose, sd ->
                manager.navigate(ChooseTimeRoute(route.administrationRoute, estimate, units, dose, sd, customSubstanceId = route.customSubstanceId))
            },
            navigateToSaferSniffingScreen = { manager.navigate(SaferSniffingOnJournalTabRoute) },
            navigateToURL = { manager.navigate(JournalTabUrlRoute(it)) },
            viewModel = hiltViewModel<CustomChooseDoseViewModel, CustomChooseDoseViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<ChooseDoseRoute> { route ->
        ChooseDoseScreen(
            navigateToChooseTimeAndMaybeColor = { units, estimate, dose, sd, customUnitId ->
                manager.navigate(ChooseTimeRoute(route.administrationRoute, estimate, units, dose, sd, route.substanceName, customUnitId = customUnitId))
            },
            navigateToVolumetricDosingScreenOnJournalTab = { manager.navigate(VolumetricDosingOnJournalTabRoute) },
            navigateToSaferSniffingScreen = { manager.navigate(SaferSniffingOnJournalTabRoute) },
            navigateToURL = { manager.navigate(JournalTabUrlRoute(it)) },
            viewModel = hiltViewModel<ChooseDoseViewModel, ChooseDoseViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<ChooseTimeRoute> { route ->
        FinishIngestionScreen(
            dismissAddIngestionScreens = {
                manager.dismissFlow(AddIngestionRoute)
                onJournalSaved()
            },
            viewModel = hiltViewModel<FinishIngestionScreenViewModel, FinishIngestionScreenViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }

    entry<StatsRoute> {
        StatsScreen(
            openHrt = { manager.navigate(HrtTrackerRoute) },
            navigateToSubstanceCompanion = { substanceName, consumerName ->
                manager.navigate(SubstanceCompanionRoute(substanceName, consumerName))
            }
        )
    }
    entry<SubstanceCompanionRoute> { route ->
        SubstanceCompanionScreen(
            navigateToCategoryScreen = { manager.navigate(CategoryRoute(it)) },
            navigateToSubstanceScreen = { manager.navigate(SubstanceRoute(it)) },
            navigateToIngestion = { manager.navigateWithinTab(IngestionRoute(it)) },
            viewModel = hiltViewModel<SubstanceCompanionViewModel, SubstanceCompanionViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }

    entry<SubstancesRoute>(metadata = libraryMotion(LibraryRole.Root)) {
        val list = "library"
        LibraryPage(list = list) {
            SearchScreen(
                searchViewModel = hiltViewModel<SearchViewModel, SearchViewModel.Factory>(
                    creationCallback = { it.create(null) }
                ),
                onSubstanceTap = { manager.navigate(SubstanceRoute(it.name, list)) },
                onCustomSubstanceTap = { manager.navigate(EditCustomSubstanceRoute(it, list)) },
                navigateToAddCustomSubstanceScreen = { manager.navigate(AddCustomSubstanceRoute) },
                onCategoryTap = { manager.navigate(LibraryCategoryRoute(it)) }
            )
        }
    }
    entry<LibraryCategoryRoute>(metadata = libraryMotion(LibraryRole.GridCategory)) { route ->
        val list = "grid:${route.categoryName}"
        LibraryPage(list = list, tile = LibraryCardKey("library", "category:${route.categoryName}")) {
            SearchScreen(
                searchViewModel = hiltViewModel<SearchViewModel, SearchViewModel.Factory>(
                    creationCallback = { it.create(route.categoryName) }
                ),
                initialCategory = route.categoryName,
                onSubstanceTap = { manager.navigate(SubstanceRoute(it.name, list)) },
                onCustomSubstanceTap = { manager.navigate(EditCustomSubstanceRoute(it, list)) },
                navigateToAddCustomSubstanceScreen = { manager.navigate(AddCustomSubstanceRoute) },
                onLeaveCategory = { manager.pop() }
            )
        }
    }
    entry<SubstanceRoute>(metadata = libraryMotion(LibraryRole.Reader)) { route ->
        LibraryPage(tile = route.libraryList?.let { LibraryCardKey(it, "substance:${route.substanceName}") }) {
            SubstanceScreen(
                navigateToDosageExplanationScreen = { manager.navigate(DosageExplanationOnSubstancesTabRoute) },
                navigateToSaferHallucinogensScreen = { manager.navigate(SaferHallucinogensOnSubstancesTabRoute) },
                navigateToSaferStimulantsScreen = { manager.navigate(SaferStimulantsOnSubstancesTabRoute) },
                navigateToExplainTimeline = { manager.navigate(ExplainTimelineOnSubstancesTabRoute) },
                navigateToCategoryScreen = { manager.navigate(CategoryRoute(it)) },
                navigateToVolumetricDosingScreen = { manager.navigate(VolumetricDosingOnSubstancesTabRoute) },
                navigateToArticle = rememberOpenLink(),
                navigateToSubstanceScreen = { manager.navigate(SubstanceRoute(it)) },
                reminderContent = { name, modifier ->
                    SubstanceReminderCard(substanceReminderKey(name), modifier)
                },
                viewModel = hiltViewModel<SubstanceViewModel, SubstanceViewModel.Factory>(
                    creationCallback = { it.create(route) }
                )
            )
        }
    }
    entry<SubstancesTabUrlRoute> { route -> UrlScreen(route.url) { manager.pop() } }
    entry<CategoryRoute>(metadata = libraryMotion(LibraryRole.RelatedCategory)) { route ->
        val list = "related:${route.categoryName}"
        LibraryPage(list = list) {
            CategoryScreen(
                navigateToURL = rememberOpenLink(),
                onSubstanceTap = { manager.navigate(SubstanceRoute(it.name, list)) },
                viewModel = hiltViewModel<CategoryViewModel, CategoryViewModel.Factory>(
                    creationCallback = { it.create(route) }
                )
            )
        }
    }
    entry<EditCustomSubstanceRoute>(metadata = libraryMotion(LibraryRole.Reader)) { route ->
        LibraryPage(tile = route.libraryList?.let { LibraryCardKey(it, "custom:${route.customSubstanceId}") }) {
            EditCustomSubstance(
                navigateBack = { manager.pop() },
                viewModel = hiltViewModel<EditCustomSubstanceViewModel, EditCustomSubstanceViewModel.Factory>(
                    creationCallback = { it.create(route) }
                )
            )
        }
    }
    entry<AddCustomSubstanceRoute>(metadata = substanceMotionMetadata) {
        AddCustomSubstance(navigateBack = { manager.pop() })
    }
    entry<VolumetricDosingOnSubstancesTabRoute> {
        VolumetricDosingScreen { manager.navigate(SubstancesTabUrlRoute(VOLUMETRIC_DOSE_ARTICLE_URL)) }
    }
    entry<ExplainTimelineOnSubstancesTabRoute> { ExplainTimelineScreen() }
    entry<DosageExplanationOnSubstancesTabRoute> { DoseExplanationScreen() }
    entry<SaferHallucinogensOnSubstancesTabRoute> { SaferHallucinogensScreen() }
    entry<SaferStimulantsOnSubstancesTabRoute> { SaferStimulantsScreen() }

    entry<HrtTrackerRoute> {
        HrtTrackerScreen(
            openIntake = { manager.navigateWithinTab(IngestionRoute(it)) },
            openReminders = { manager.navigate(EnhancedMedicationRoute) },
            openData = { manager.switchToTab(com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations.Settings) },
        )
    }

    entry<SaferRoute> {
        SaferUseScreen(
            navigateToDrugTestingScreen = { manager.navigate(DrugTestingRoute) },
            navigateToSaferHallucinogensScreen = { manager.navigate(SaferHallucinogensRoute) },
            navigateToVolumetricDosingScreen = { manager.navigate(VolumetricDosingOnSaferTabRoute) },
            navigateToDosageGuideScreen = { manager.navigate(DosageGuideRoute) },
            navigateToDosageClassificationScreen = { manager.navigate(DosageExplanationOnSaferTabRoute) },
            navigateToRouteExplanationScreen = { manager.navigate(AdministrationRouteExplanationRoute) },
            navigateToURL = { manager.navigate(SaferTabUrlRoute(it)) },
            navigateToReagentTestingScreen = { manager.navigate(ReagentTestingRoute) }
        )
    }
    entry<SaferHallucinogensRoute> { SaferHallucinogensScreen() }
    entry<SaferStimulantsRoute> { SaferStimulantsScreen() }
    entry<DosageExplanationOnSaferTabRoute> { DoseExplanationScreen() }
    entry<AdministrationRouteExplanationRoute> {
        RouteExplanationScreen { manager.navigate(SaferTabUrlRoute(it)) }
    }
    entry<SaferTabUrlRoute> { route -> UrlScreen(route.url) { manager.pop() } }
    entry<DrugTestingRoute> { DrugTestingScreen() }
    entry<DosageGuideRoute> {
        DoseGuideScreen(
            navigateToDoseClassification = { manager.navigate(DosageExplanationOnSaferTabRoute) },
            navigateToVolumetricDosing = { manager.navigate(VolumetricDosingOnSaferTabRoute) },
            navigateToPWDosageArticle = { manager.navigate(SaferTabUrlRoute("https://psychonautwiki.org/wiki/Dosage")) }
        )
    }
    entry<VolumetricDosingOnSaferTabRoute> {
        VolumetricDosingScreen { manager.navigate(SaferTabUrlRoute(VOLUMETRIC_DOSE_ARTICLE_URL)) }
    }
    entry<ReagentTestingRoute> {
        ReagentTestingScreen {
            manager.navigate(SaferTabUrlRoute("https://psychonautwiki.org/wiki/Reagent_testing_kits"))
        }
    }

    entry<EnhancedMedicationRoute> {
        org.localjournal.mobile.EnhancedDestination("enh_medication_title", { manager.pop() }) { repo ->
            org.localjournal.mobile.MedicationScreen(repo,
                onBrowseSubstances = {
                    manager.pop()
                    manager.switchToTab(com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations.Substances)
                },
                onBackup = { manager.navigate(EnhancedMedicationBackupRoute) },
                onHrt = {
                    manager.pop()
                    manager.navigate(HrtTrackerRoute)
                })
        }
    }
    // Existing saved navigation stacks may still contain these retired destinations.
    entry<EnhancedHrtRoute> {
        LaunchedEffect(Unit) {
            if (manager.currentBackStack.lastOrNull() == EnhancedHrtRoute) manager.pop()
        }
    }
    entry<EnhancedHrtSubstanceRoute> { route ->
        LaunchedEffect(route) {
            if (manager.currentBackStack.lastOrNull() == route) manager.pop()
        }
    }
    entry<EnhancedMedicationBackupRoute> {
        org.localjournal.mobile.EnhancedDestination("enh_backup_title", { manager.pop() }) { repo ->
            org.localjournal.mobile.BackupScreen(repo)
        }
    }
    entry<SettingsRoute> {
        SettingsScreen(
            navigateToFAQ = { manager.navigate(FAQRoute) },
            navigateToFeedback = { manager.navigate(FeedbackRoute) },
            navigateToComboSettings = { manager.navigate(CombinationSettingsRoute) },
            navigateToSubstanceColors = { manager.navigate(SubstanceColorsRoute) },
            navigateToCustomUnits = { manager.navigate(CustomUnitsRoute) },
            navigateToDonate = { manager.navigate(DonateRoute) },
            navigateToExtensionPack = { manager.navigate(ExtensionPackRoute) },
            navigateToIconPicker = { manager.navigate(IconPickerRoute) },
            navigateToPreferences = { manager.navigate(PreferencesRoute) },
            navigateToMedication = { manager.navigate(EnhancedMedicationRoute) }
        )
    }
    entry<FAQRoute> { FAQScreen() }
    entry<FeedbackRoute> { FeedbackScreen(onBack = { manager.pop() }) }
    entry<DonateRoute> { DonateScreen() }
    entry<PreferencesRoute> {
        PreferencesScreen(
            navigateBack = { manager.pop() },
            navigateToIconPicker = { manager.navigate(IconPickerRoute) }
        )
    }
    entry<IconPickerRoute> { IconPickerScreen() }
    entry<AddCustomUnitsRoute> {
        ChooseSubstanceScreen(
            navigateToChooseRoute = { manager.navigate(ChooseRouteOfAddCustomUnitRoute(it)) }
        )
    }
    entry<ExtensionPackRoute> { ExtensionPackScreen() }
    entry<CombinationSettingsRoute> { CombinationSettingsScreen() }
    entry<SubstanceColorsRoute> { SubstanceColorsScreen() }
    entry<CustomUnitArchiveRoute> {
        CustomUnitArchiveScreen(navigateToEditCustomUnit = { manager.navigate(EditCustomUnitRoute(it)) })
    }
    entry<CustomUnitsRoute> {
        CustomUnitsScreen(
            navigateToAddCustomUnit = { manager.navigate(AddCustomUnitsRoute) },
            navigateToEditCustomUnit = { manager.navigate(EditCustomUnitRoute(it)) },
            navigateToCustomUnitArchive = { manager.navigate(CustomUnitArchiveRoute) }
        )
    }
    entry<EditCustomUnitRoute> { route ->
        EditCustomUnitScreen(
            navigateBack = { manager.pop() },
            viewModel = hiltViewModel<EditCustomUnitViewModel, EditCustomUnitViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
    entry<ChooseRouteOfAddCustomUnitRoute> { route ->
        ChooseRouteDuringAddCustomUnitScreen(
            onRouteChosen = { manager.navigate(FinishAddCustomUnitRoute(route.substanceName, it)) },
            viewModel = hiltViewModel<ChooseRouteViewModel, ChooseRouteViewModel.Factory>(
                creationCallback = { it.create(route.substanceName) }
            )
        )
    }
    entry<FinishAddCustomUnitRoute> { route ->
        FinishAddCustomUnitScreen(
            dismissAddCustomUnit = { manager.dismissFlow(AddCustomUnitsRoute) },
            viewModel = hiltViewModel<FinishAddCustomUnitViewModel, FinishAddCustomUnitViewModel.Factory>(
                creationCallback = { it.create(route) }
            )
        )
    }
}

@Composable
private fun LibraryPage(list: String? = null, tile: LibraryCardKey? = null, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLibraryList provides list) {
        if (tile == null) content() else {
            Box(Modifier.fillMaxSize().revealBounds(tile, isReader = true)) { content() }
        }
    }
}
