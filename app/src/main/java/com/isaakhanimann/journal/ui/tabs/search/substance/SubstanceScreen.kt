/*
 * Copyright (c) 2022-2023. Isaak Hanimann.
 * This file is part of PsychonautWiki Journal.
 *
 * PsychonautWiki Journal is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at
 * your option) any later version.
 *
 * PsychonautWiki Journal is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with PsychonautWiki Journal.  If not, see https://www.gnu.org/licenses/gpl-3.0.en.html.
 */

package com.isaakhanimann.journal.ui.tabs.search.substance

import com.isaakhanimann.journal.ui.theme.JournalTopBar
import com.isaakhanimann.journal.ui.theme.JournalCard
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.data.room.experiences.entities.CustomUnit
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.ReleaseForm
import com.isaakhanimann.journal.data.substances.classes.Category
import com.isaakhanimann.journal.data.substances.classes.roa.Roa
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.dose.PersonalDoseScaleEditor
import com.isaakhanimann.journal.data.substances.classes.SubstanceWithCategories
import com.isaakhanimann.journal.data.substances.repositories.SubstanceRepository
import com.isaakhanimann.journal.localization.I18n
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.localization.i18nOrDefault
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.ChasingTheDragonText
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.OptionalDosageUnitDisclaimer
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.dose.customunit.CustomUnitRoaDoseView
import com.isaakhanimann.journal.ui.tabs.journal.addingestion.time.TimePickerButton
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.DataForOneEffectLine
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.TimeDisplayOption
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.InteractiveTimeline
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.AllTimelinesModel
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.ToleranceSection
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.dose.RoaDoseView
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.dose.RoaDoseLabels
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.duration.RoaDurationView
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.duration.RoaKineticsView
import com.isaakhanimann.journal.ui.tabs.search.substance.roa.toReadableString
import com.isaakhanimann.journal.ui.theme.horizontalPadding
import com.isaakhanimann.journal.ui.theme.verticalPaddingCards
import com.isaakhanimann.journal.ui.utils.administrationRouteKey
import com.isaakhanimann.journal.ui.utils.getInstant
import com.isaakhanimann.journal.ui.utils.getTimeText
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue

@Composable
fun SubstanceScreen(
    navigateToDosageExplanationScreen: () -> Unit,
    navigateToSaferHallucinogensScreen: () -> Unit,
    navigateToSaferStimulantsScreen: () -> Unit,
    navigateToVolumetricDosingScreen: () -> Unit,
    navigateToExplainTimeline: () -> Unit,
    navigateToArticle: (url: String) -> Unit,
    navigateToCategoryScreen: (categoryName: String) -> Unit,
    navigateToSubstanceScreen: (substanceName: String) -> Unit,
    viewModel: SubstanceViewModel,
    reminderContent: (@Composable (String, Modifier) -> Unit)? = null
) {
    val scales = viewModel.substanceRepo.personalDoseScales.collectAsState().value
    SubstanceScreen(
        navigateToDosageExplanationScreen = navigateToDosageExplanationScreen,
        navigateToSaferHallucinogensScreen = navigateToSaferHallucinogensScreen,
        navigateToSaferStimulantsScreen = navigateToSaferStimulantsScreen,
        navigateToVolumetricDosingScreen = navigateToVolumetricDosingScreen,
        navigateToCategoryScreen = navigateToCategoryScreen,
        navigateToExplainTimeline = navigateToExplainTimeline,
        navigateToURL = navigateToArticle,
        navigateToSubstanceScreen = navigateToSubstanceScreen,
        substanceWithCategories = viewModel.substanceWithCategories,
        interactionNameLookup = viewModel.interactionNameLookup,
        customUnits = viewModel.customUnitsFlow.collectAsState().value,
        substanceRepo = viewModel.substanceRepo,
        reminderContent = reminderContent,
        personalDoseScaleContent = { roa ->
            PersonalDoseScaleEditor(
                saved = scales.firstOrNull {
                    it.substanceName == viewModel.substanceName && it.route == roa.route
                },
                substanceName = viewModel.substanceName,
                route = roa.route,
                units = roa.roaDose?.units ?: "mg",
                save = { viewModel.savePersonalDoseScale(it) },
                reset = { viewModel.removePersonalDoseScale(roa.route) }
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubstanceScreen(
    navigateToDosageExplanationScreen: () -> Unit,
    navigateToSaferHallucinogensScreen: () -> Unit,
    navigateToSaferStimulantsScreen: () -> Unit,
    navigateToVolumetricDosingScreen: () -> Unit,
    navigateToExplainTimeline: () -> Unit,
    navigateToURL: (url: String) -> Unit,
    navigateToCategoryScreen: (categoryName: String) -> Unit,
    navigateToSubstanceScreen: (substanceName: String) -> Unit,
    substanceWithCategories: SubstanceWithCategories,
    interactionNameLookup: Map<String, String>,
    customUnits: List<CustomUnit>,
    substanceRepo: SubstanceRepository,
    reminderContent: (@Composable (String, Modifier) -> Unit)? = null,
    personalDoseScaleContent: (@Composable (Roa) -> Unit)? = null
) {
    val substance = substanceWithCategories.substance
    val profile = substance.profile
    val wikiUrl = substance.psychonautWikiUrl
    val originalUrl = substance.url.takeIf { it.startsWith("https://") }
    val mainArticle = wikiUrl ?: originalUrl
    val currentLang = I18n.getPreferredLanguageKey() ?: I18n.getCurrentLanguageKey()
    val isNonEnUs = !currentLang.equals("en_us", ignoreCase = true)
    val showBilingual = isNonEnUs && (substance.displayName != substance.name)
    Scaffold(
        topBar = {
            JournalTopBar(
                title = {
                    if (showBilingual) {
                        Column {
                            Text(
                                text = substance.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = substance.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = substance.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            mainArticle?.let { url ->
                ExtendedFloatingActionButton(
                    onClick = { navigateToURL(url) },
                    icon = {
                        Icon(
                            Icons.Outlined.Newspaper,
                            contentDescription = i18n("substance_open_article")
                        )
                    },
                    text = { Text(i18n("substance_more_info")) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .clipToBounds()
                .verticalScroll(rememberScrollState())
        ) {
            reminderContent?.invoke(
                substance.name,
                Modifier.padding(horizontal = horizontalPadding, vertical = verticalPaddingCards)
            )
            if (!substance.isApproved) {
                JournalCard(
                    modifier = Modifier
                        .padding(
                            horizontal = horizontalPadding,
                            vertical = verticalPaddingCards
                        )
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(
                            vertical = 5.dp,
                            horizontal = horizontalPadding
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.GppBad,
                            contentDescription = i18n("verified")
                        )
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(text = i18n("substance_info_not_approved"))
                    }
                }
            }
            val categories = substanceWithCategories.categories
            val existingSummary = substance.summary?.takeIf(String::isNotBlank)
            val existingEffects = substance.effectsSummary?.takeIf(String::isNotBlank)
            val identity = substance.catalogIdentity?.takeIf { profile == null && existingSummary == null }
            SectionWithTitle(title = i18n("substance_intro_title")) {
                Column(
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile?.summary
                            ?: existingSummary
                            ?: identity?.description
                            ?: i18n("substance_intro_unavailable")
                    )
                    if (identity != null) {
                        TextButton(onClick = { navigateToURL(identity.source) }) {
                            Text(i18n("substance_wikidata_source"))
                        }
                    }
                    if (profile != null && existingSummary != null) {
                        Text(i18n("substance_existing_description"), style = MaterialTheme.typography.titleSmall)
                        Text(existingSummary)
                    }
                    if (categories.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            categories.forEach { category ->
                                CategoryChipFromSubstanceScreen(category, navigateToCategoryScreen)
                            }
                        }
                    }
                    if (substance.commonNames.isNotEmpty()) {
                        Text(
                            i18n("substance_aliases", mapOf("aliases" to substance.commonNames.joinToString(" · "))),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (wikiUrl != null) {
                        TextButton(onClick = { navigateToURL(wikiUrl) }) {
                            Text(i18n("substance_wiki_source"))
                        }
                    }
                    if (originalUrl != null && originalUrl != wikiUrl) {
                        TextButton(onClick = { navigateToURL(originalUrl) }) {
                            Text(i18n("substance_original_source"))
                        }
                    }
                    substance.supplementalCatalogUrl?.let { url ->
                        TextButton(onClick = { navigateToURL(url) }) {
                            Text(i18n("substance_oyama_source"))
                        }
                    }
                }
            }
            SubstanceReferenceSection(substance.name, substance.supplementalReferences, navigateToURL)
            SectionWithTitle(title = i18n("substance_experience_title")) {
                Column(
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (profile != null) {
                        Text(i18n("substance_clinical_experience"), style = MaterialTheme.typography.titleSmall)
                        Text(profile.felt)
                        Text(i18n("substance_risks_title"), style = MaterialTheme.typography.titleSmall)
                        Text(profile.safety)
                        TextButton(onClick = { navigateToURL(profile.source) }) {
                            Text(i18n("substance_clinical_source"))
                        }
                    }
                    if (existingEffects != null) {
                        Text(i18n("substance_existing_effects"), style = MaterialTheme.typography.titleSmall)
                        Text(existingEffects)
                    }
                    val community = profile?.community
                    if (community != null) {
                        Text(i18n("substance_community_experience"), style = MaterialTheme.typography.titleSmall)
                        Text(community.text)
                        Text(
                            i18n("substance_community_limit"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { navigateToURL(community.source) }) {
                            Text(i18n("substance_community_source"))
                        }
                    } else if (existingEffects == null) {
                        Text(
                            i18n("substance_experience_unavailable"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            substance.metabolism?.let { metabolism ->
                SectionWithTitle(title = i18n("substance_metabolism_title")) {
                    Column(Modifier.padding(horizontal = horizontalPadding)) {
                        Text(text = metabolism)
                        substance.metabolismSources.forEachIndexed { index, url ->
                            TextButton(onClick = { navigateToURL(url) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Newspaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize)
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(
                                    i18n(
                                        "substance_metabolism_source",
                                        mapOf("number" to (index + 1).toString())
                                    )
                                )
                            }
                        }
                        VerticalSpace()
                    }
                }
            }
            val roasWithDosesDefined = substance.roas.filter { roa ->
                val roaDose = roa.roaDose
                val isEveryDoseNull =
                    roaDose?.lightMin == null &&
                        roaDose?.commonMin == null &&
                        roaDose?.strongMin == null &&
                        roaDose?.heavyMin == null
                return@filter !isEveryDoseNull
            }
            val roasWithDoseLabels = substance.roas.filter { it.doseLabels.isNotEmpty() }
            if (roasWithDoseLabels.isNotEmpty() && personalDoseScaleContent != null) {
                SectionWithTitle(title = i18n("personal_dose_scale_title")) {
                    Column(Modifier.padding(horizontal = horizontalPadding)) {
                        roasWithDoseLabels.forEach { roa ->
                            Text(
                                i18nOrDefault(administrationRouteKey(roa.route), roa.route.displayText),
                                style = MaterialTheme.typography.titleSmall
                            )
                            personalDoseScaleContent(roa)
                        }
                        VerticalSpace()
                    }
                }
            }
            if (roasWithDoseLabels.isNotEmpty()) {
                SectionWithTitle(title = i18n("dose_label_title")) {
                    Column(
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        roasWithDoseLabels.forEach { roa ->
                            Text(
                                i18nOrDefault(administrationRouteKey(roa.route), roa.route.displayText),
                                style = MaterialTheme.typography.titleMedium
                            )
                            RoaDoseLabels(roa.doseLabels, navigateToURL)
                        }
                        Text(i18n("dose_label_caveat"), style = MaterialTheme.typography.bodySmall)
                        VerticalSpace()
                    }
                }
            }
            if (substance.dosageRemark != null || roasWithDosesDefined.isNotEmpty()) {
                SectionWithTitle(title = i18n("substance_dosage_title")) {
                    Column(Modifier.padding(horizontal = horizontalPadding)) {
                        if (substance.dosageRemark != null) {
                            Text(text = substance.dosageRemark)
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                        }
                        roasWithDosesDefined.forEach { roa ->
                            Column(
                                modifier = Modifier.padding(vertical = 5.dp)
                            ) {
                                Text(
                                    text = i18nOrDefault(
                                        administrationRouteKey(roa.route),
                                        roa.route.displayText
                                    ),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (roa.roaDose == null) {
                                    Text(text = i18n("substance_no_dosage_info"))
                                } else {
                                    RoaDoseView(roaDose = roa.roaDose)
                                }
                                roa.roaDose?.let { roaDose ->
                                    val customUnitsForRoute =
                                        customUnits.filter { it.administrationRoute == roa.route }
                                    customUnitsForRoute.forEach { customUnit ->
                                        Text(
                                            text = customUnit.name,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        CustomUnitRoaDoseView(
                                            roaDose = roaDose,
                                            customUnit = customUnit
                                        )
                                    }
                                }
                                val bio = roa.bioavailability
                                if (bio != null) {
                                    val minText = bio.min?.toReadableString() ?: ".."
                                    val maxText = bio.max?.toReadableString() ?: ".."
                                    Text(
                                        text = i18n(
                                            "substance_bioavailability",
                                            mapOf("min" to minText, "max" to maxText)
                                        )
                                    )
                                }
                                if (roa.route == AdministrationRoute.SMOKED &&
                                    substance.name != "Cannabis"
                                ) {
                                    Spacer(modifier = Modifier.height(5.dp))
                                    ChasingTheDragonText(
                                        titleStyle = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                        VerticalSpace()
                        OptionalDosageUnitDisclaimer(substance.name)
                        Text(text = i18n("dose_disclaimer"))
                        VerticalSpace()
                        if (substance.roas.any { it.roaDose?.shouldUseVolumetricDosing == true }) {
                            HorizontalDivider()
                            TextButton(onClick = navigateToVolumetricDosingScreen) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = i18n("substance_info"),
                                    modifier = Modifier.size(ButtonDefaults.IconSize)
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(i18n("substance_volumetric_dosing"))
                            }
                        }
                        HorizontalDivider()
                        TextButton(onClick = navigateToDosageExplanationScreen) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = i18n("substance_info"),
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                            Text(i18n("substance_dosage_classification"))
                        }
                    }
                }
            }
            if (substance.tolerance != null || substance.crossTolerances.isNotEmpty()) {
                SectionWithTitle(title = i18n("substance_tolerance_title")) {
                    Column {
                        val context = androidx.compose.ui.platform.LocalContext.current

                        VerticalSpace()
                        ToleranceSection(

                            tolerance = substance.tolerance,

                            crossTolerances = substance.crossTolerances,

                            modifier = Modifier.padding(horizontal = horizontalPadding),

                            isSubstance = substanceRepo::isSubstance,
                            isCategory = substanceRepo::isCategory,

                            getSubstanceDisplayName = substanceRepo::getSubstanceDisplayName,
                            getCategoryDisplayName = { name ->
                                substanceRepo.getCategory(name)?.getLocalizedName(context) ?: name
                            },
                            navToCategory = navigateToCategoryScreen,
                            navToSubstance = navigateToSubstanceScreen
                        )
                        VerticalSpace()
                    }
                }
            }
            if (substance.toxicities.isNotEmpty()) {
                SectionWithTitle(title = i18n("substance_toxicity_title")) {
                    Column {
                        VerticalSpace()
                        if (substance.toxicities.size == 1) {
                            Text(
                                substance.toxicities.firstOrNull() ?: "",
                                modifier = Modifier.padding(horizontal = horizontalPadding)
                            )
                        } else {
                            BulletPoints(
                                points = substance.toxicities,
                                modifier = Modifier.padding(horizontal = horizontalPadding)
                            )
                        }
                        VerticalSpace()
                    }
                }
            }
            val roasWithTimingInfo = substance.roas.filter { it.roaDuration != null || it.kinetics.isNotEmpty() }
            if (roasWithTimingInfo.isEmpty() && substance.supplementalCatalogUrl != null) {
                SectionWithTitle(title = i18n("substance_duration_title")) {
                    Text(
                        i18n("substance_no_verified_curve"),
                        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp)
                    )
                }
            }
            if (roasWithTimingInfo.isNotEmpty()) {
                SectionWithTitle(title = i18n("substance_duration_title")) {
                    Column(Modifier.padding(horizontal = horizontalPadding)) {
                        val releaseForms = remember(substance) {
                            substance.oralReleaseForms.filter { form ->
                                roasWithTimingInfo.any { roa -> roa.kinetics.any { it.releaseForm == form } }
                            }
                        }
                        var releaseForm by remember(substance) { mutableStateOf(releaseForms.firstOrNull()) }
                        if (releaseForms.size > 1) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                releaseForms.forEach { form ->
                                    FilterChip(
                                        selected = releaseForm == form,
                                        onClick = { releaseForm = form },
                                        label = {
                                            Text(i18n(if (form == ReleaseForm.IMMEDIATE_RELEASE) {
                                                "pk_form_immediate"
                                            } else {
                                                "pk_form_extended"
                                            }))
                                        }
                                    )
                                }
                            }
                        }
                        var ingestionTime by remember { mutableStateOf(LocalDateTime.now()) }
                        val dataForLines = remember(substance, releaseForm, ingestionTime) {
                            roasWithTimingInfo.mapNotNull { roa ->
                                val form = releaseForm.takeIf { roa.route == AdministrationRoute.ORAL }
                                val duration = substance.getRoa(roa.route, form)?.roaDuration
                                val curve = substance.getKineticReference(roa.route, form)?.curve
                                if (duration == null && curve == null) return@mapNotNull null
                                DataForOneEffectLine(
                                    substanceName = substance.name,
                                    route = roa.route,
                                    roaDuration = duration,
                                    height = 1f,
                                    horizontalWeight = 0.5f,
                                    color = roa.route.color,
                                    startTime = ingestionTime.getInstant(),
                                    endTime = null,
                                    kineticCurve = curve
                                )
                            }
                        }
                        if (dataForLines.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(i18n("substance_duration_start"))
                                Spacer(modifier = Modifier.width(5.dp))
                                TimePickerButton(
                                    localDateTime = ingestionTime,
                                    onChange = { ingestionTime = it },
                                    timeString = ingestionTime.getTimeText(),
                                    hasOutline = false
                                )
                                val isTimeALotDifferentToNow = ChronoUnit.MINUTES.between(
                                    ingestionTime,
                                    LocalDateTime.now()
                                ).absoluteValue > 5
                                Spacer(modifier = Modifier.width(5.dp))
                                AnimatedVisibility(visible = isTimeALotDifferentToNow) {
                                    IconButton(onClick = { ingestionTime = LocalDateTime.now() }) {
                                        Icon(
                                            imageVector = Icons.Default.Update,
                                            contentDescription = i18n("substance_duration_reset")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(onClick = navigateToExplainTimeline) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = i18n("substance_duration_disclaimer")
                                    )
                                }
                            }
                            VerticalSpace()
                            val timelineModel = remember(dataForLines) {
                                AllTimelinesModel(dataForLines, emptyList(), emptyList())
                            }
                            InteractiveTimeline(
                                model = timelineModel,
                                isShowingCurrentTime = false,
                                timeDisplayOption = TimeDisplayOption.REGULAR,
                                prioritizePageScroll = true,
                                chartModifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                            )
                            if (timelineModel.referenceTimelines.isNotEmpty()) {
                                Text(i18n("pk_curve_note"), style = MaterialTheme.typography.bodySmall)
                            }
                            if (roasWithTimingInfo.any { it.durationSource != null }) {
                                Text(i18n("substance_sourced_curve_note"), style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                        }
                        roasWithTimingInfo.forEachIndexed { index, roa ->
                            Column(
                                modifier = Modifier.padding(
                                    vertical = 5.dp
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RouteColorCircle(roa.route)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = i18nOrDefault(
                                            administrationRouteKey(roa.route),
                                            roa.route.displayText
                                        ),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                val form = releaseForm.takeIf { roa.route == AdministrationRoute.ORAL }
                                val roaDuration = substance.getRoa(roa.route, form)?.roaDuration
                                if (roaDuration != null) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    RoaDurationView(roaDuration = roaDuration)
                                    roa.durationSource?.let { url ->
                                        TextButton(onClick = { navigateToURL(url) }) {
                                            Text(i18n("substance_duration_source"))
                                        }
                                    }
                                    if (roa.route == AdministrationRoute.ORAL) {
                                        Text(
                                            text = i18n("FULL_STOMACH_DISCLAIMER"),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                if (roa.kinetics.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    RoaKineticsView(roa.kinetics, navigateToURL)
                                }
                            }
                            if (index < roasWithTimingInfo.size - 1) {
                                HorizontalDivider()
                            }
                        }
                        VerticalSpace()
                    }
                }
            }
            val interactions = substance.interactions
            if (interactions != null) {
                if (interactions.dangerous.isNotEmpty() ||
                    interactions.unsafe.isNotEmpty() ||
                    interactions.uncertain.isNotEmpty()
                ) {
                    SectionWithTitle(title = i18n("substance_interactions_title")) {
                        InteractionsView(
                            interactions = substance.interactions,
                            substanceURL = substance.url,
                            navigateToURL = navigateToURL,
                            displayNameForSubstance = { name ->
                                interactionNameLookup[name] ?: name
                            },
                            navigateToSubstance = navigateToSubstanceScreen,
                            isSubstance = substanceRepo::isSubstance
                        )
                    }
                }
            }
            if (substance.generalRisks != null) {
                SectionWithTitle(title = i18n("substance_risks_title")) {
                    Column {
                        Text(
                            text = substance.generalRisks,
                            modifier = Modifier.padding(horizontal = horizontalPadding)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
            if (substance.longtermRisks != null) {
                SectionWithTitle(title = i18n("substance_long_term_title")) {
                    Column {
                        Text(
                            text = substance.longtermRisks,
                            modifier = Modifier.padding(horizontal = horizontalPadding)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
            if (substance.saferUse.isNotEmpty()) {
                SectionWithTitle(title = i18n("substance_safer_use_title")) {
                    Column {
                        BulletPoints(
                            points = substance.saferUse,
                            modifier = Modifier.padding(horizontal = horizontalPadding)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
            if (substance.addictionPotential != null) {
                SectionWithTitle(title = i18n("substance_addiction_potential_title")) {
                    Column {
                        Text(
                            substance.addictionPotential,
                            modifier = Modifier.padding(horizontal = horizontalPadding)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
            val firstRoa = substance.roas.firstOrNull()
            val useVolumetric = firstRoa?.roaDose?.shouldUseVolumetricDosing == true
            if (substance.isHallucinogen || substance.isStimulant || useVolumetric) {
                SectionWithTitle(title = i18n("substance_see_also_title")) {
                    Column {
                        if (substance.isHallucinogen) {
                            TextButton(onClick = navigateToSaferHallucinogensScreen) {
                                Text(
                                    text = i18n("substance_safer_hallucinogen_use"),
                                    modifier = Modifier.padding(horizontal = horizontalPadding)
                                )
                            }
                            HorizontalDivider()
                        }
                        if (substance.isStimulant) {
                            TextButton(onClick = navigateToSaferStimulantsScreen) {
                                Text(
                                    text = i18n("substance_safer_stimulant_use"),
                                    modifier = Modifier.padding(horizontal = horizontalPadding)
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(70.dp))
        }
    }
}

@Composable
fun RouteColorCircle(administrationRoute: AdministrationRoute) {
    val isDarkTheme = isSystemInDarkTheme()
    Surface(
        shape = CircleShape,
        color = administrationRoute.color.getComposeColor(isDarkTheme),
        modifier = Modifier
            .size(20.dp)
    ) {}
}

@Composable
fun BulletPoints(points: List<String>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        points.forEach {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(7.dp)
                ) {}
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = it)
            }
        }
    }
}

@Composable
fun VerticalSpace() {
    Spacer(modifier = Modifier.height(5.dp))
}

@Composable
fun CategoryChipFromSubstanceScreen(
    category: Category,
    navigateToCategoryScreen: (categoryName: String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val displayName = category.getLocalizedName(context)
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape = CircleShape)
            .clickable {
                navigateToCategoryScreen(category.name)
            }
            .background(color = category.color.copy(alpha = 0.2f))
            .height(48.dp)
            .padding(horizontal = 12.dp)
    ) {
        Text(text = displayName, maxLines = 1, softWrap = false)
        Spacer(modifier = Modifier.width(3.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = i18n("go_to"),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Preview
@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
private fun SubstanceScreenPreview(
    @PreviewParameter(SubstanceWithCategoriesPreviewProvider::class)
    substanceWithCategories: SubstanceWithCategories
) {
    val substance = substanceWithCategories.substance
    Scaffold(
        topBar = { JournalTopBar(title = { Text(substance.displayName) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            substance.summary?.let { summary ->
                JournalCard(
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding, vertical = verticalPaddingCards)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = summary,
                        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 10.dp)
                    )
                }
            }
            Text(
                text = substance.url,
                modifier = Modifier.padding(horizontal = horizontalPadding)
            )
        }
    }
}
