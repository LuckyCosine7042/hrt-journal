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

package com.isaakhanimann.journal.ui.tabs.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.isaakhanimann.journal.data.room.experiences.ExperienceRepository
import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.data.room.experiences.entities.Ingestion
import com.isaakhanimann.journal.data.room.experiences.entities.SubstanceCompanion
import com.isaakhanimann.journal.data.room.experiences.relations.ExperienceWithIngestionsAndCompanions
import com.isaakhanimann.journal.data.room.experiences.relations.IngestionWithCompanionAndCustomUnit
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.repositories.SubstanceRepository
import com.isaakhanimann.journal.ui.tabs.settings.combinations.UserPreferences
import com.isaakhanimann.journal.ui.utils.getDateWithWeekdayText
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalTime
import java.time.Period
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class StatsViewModel @Inject constructor(
    experienceRepo: ExperienceRepository,
    val substanceRepo: SubstanceRepository,
    private val userPreferences: UserPreferences
) : ViewModel() {

    private val _optionFlow = MutableStateFlow(TimePickerOption.WEEKS_26)
    private val optionFlow = _optionFlow.asStateFlow()

    private val consumerFlow = MutableStateFlow<String?>(null)

    fun onTapOption(timePickerOption: TimePickerOption) {
        viewModelScope.launch {
            _optionFlow.emit(timePickerOption)
        }
    }

    fun onChangeConsumer(consumerName: String?) {
        viewModelScope.launch {
            consumerFlow.emit(consumerName)
        }
    }

    private val allExperiencesSortedFlow = experienceRepo.getSortedExperiencesWithIngestionsAndCustomUnitsFlow()
    private val companionFlow = experienceRepo.getAllSubstanceCompanionsFlow()
    private val isStatsByIngestionTimeFlow = userPreferences.isStatsByIngestionTimeFlow

    private fun buildStatsModel(
        experiences: List<ExperienceWithIngestionsAndCompanions>,
        option: TimePickerOption,
        consumerName: String?,
        companions: List<SubstanceCompanion>,
        byIngestionTime: Boolean
    ): StatsModel {
        val nowEndOfDay = Instant.now().getEndOfDay()
        val startDate = nowEndOfDay.minus(option.allBucketSizes)
        val companionBySubstance = companions.associateBy { it.substanceName }
        val buckets: List<List<IngestionWithCompanionAndCustomUnit>>
        val relevantIngestions: List<IngestionWithCompanionAndCustomUnit>
        fun ingestionsForConsumer(experience: ExperienceWithIngestionsAndCompanions) =
            experience.ingestionsWithCompanionAndCustomUnit.filter { it.ingestion.consumerName == consumerName }

        if (byIngestionTime) {
            val newestFirst = experiences.flatMap(::ingestionsForConsumer).sortedByDescending { it.ingestion.time }
            relevantIngestions = takeItemsInStatsWindow(newestFirst, { it.ingestion.time }, nowEndOfDay, startDate)
            buckets = bucketNewestFirst(relevantIngestions, { it.ingestion.time }, option, nowEndOfDay)
        } else {
            val inWindow = takeItemsInStatsWindow(experiences, { it.sortInstant }, nowEndOfDay, startDate)
            relevantIngestions = inWindow.flatMap(::ingestionsForConsumer)
            buckets = bucketNewestFirst(inWindow, { it.sortInstant }, option, nowEndOfDay)
                .map { bucket -> bucket.flatMap(::ingestionsForConsumer) }
        }
        val chart = buildStatsColorBuckets(buckets.map { bucket ->
            bucket.map { entry ->
                val name = entry.ingestion.substanceName
                val color = AdaptiveColor.forSubstance(name, companionBySubstance[name]?.color ?: entry.substanceCompanion?.color)
                color to relativeDoseOfIngestion(substanceRepo, entry)
            }
        })
        return StatsModel(
            selectedOption = option,
            areThereAnyIngestions = experiences.any { experience ->
                experience.ingestionsWithCompanionAndCustomUnit.any { it.ingestion.consumerName == consumerName }
            },
            startDateText = startDate.getDateWithWeekdayText(),
            statItems = buildStatItems(relevantIngestions, companionBySubstance, byIngestionTime),
            chartBuckets = chart.values,
            consumerName = consumerName,
            isByIngestionTime = byIngestionTime,
            chartUsesRelativeDose = chart.usesRelativeDose
        )
    }

    private fun buildStatItems(
        relevantIngestions: List<IngestionWithCompanionAndCustomUnit>,
        companionBySubstance: Map<String, SubstanceCompanion>,
        byIngestionTime: Boolean
    ): List<StatItem> {
        val experienceCountsBySubstance = if (byIngestionTime) {
            relevantIngestions.groupBy { it.ingestion.substanceName }
                .mapValues { (_, list) -> list.map { it.ingestion.experienceId }.distinct().size }
        } else {
            relevantIngestions
                .groupBy { it.ingestion.experienceId }
                .values
                .flatMap { ingestionsInExperience ->
                    ingestionsInExperience.map { it.ingestion.substanceName }.toSet()
                }
                .groupingBy { it }
                .eachCount()
        }
        return relevantIngestions.groupBy { it.ingestion.substanceName }.values.mapNotNull { groupedIngestions ->
            val name =
                groupedIngestions.firstOrNull()?.ingestion?.substanceName ?: return@mapNotNull null
            val color = AdaptiveColor.forSubstance(name, companionBySubstance[name]?.color)
            val relativeValues = groupedIngestions.mapNotNull {
                relativeDoseOfIngestion(substanceRepo, it)
            }
            StatItem(
                substanceName = name,
                substanceRepo = substanceRepo,
                color = color,
                experienceCount = experienceCountsBySubstance[name] ?: 0,
                ingestionCount = groupedIngestions.size,
                routeCounts = getRouteCounts(groupedIngestions.map { it.ingestion }),
                totalDose = getTotalDose(groupedIngestions),
                relativeTotalDose = relativeValues.sum().takeIf { relativeValues.isNotEmpty() }
            )
        }.sortedByDescending { it.experienceCount }
    }

    private fun getRouteCounts(groupedIngestions: List<Ingestion>): List<RouteCount> {
        val routeMap = groupedIngestions.groupBy { it.administrationRoute }
        return routeMap.values.mapNotNull {
            val route = it.firstOrNull()?.administrationRoute ?: return@mapNotNull null
            RouteCount(administrationRoute = route, count = it.size)
        }
    }

    private fun getTotalDose(
        groupedIngestions: List<IngestionWithCompanionAndCustomUnit>
    ): TotalDose? {
        val units = groupedIngestions.firstOrNull()?.originalUnit ?: return null
        if (groupedIngestions.any { it.originalUnit != units || it.pureDose == null }) return null
        val sumDose = groupedIngestions.sumOf { it.pureDose ?: 0.0 }
        val sumStandardDeviations = groupedIngestions.sumOf { it.pureDoseStandardDeviation ?: 0.0 }
        val isEstimate = groupedIngestions.any { it.isEstimate }
        return TotalDose(
            dose = sumDose,
            units = units,
            isEstimate = isEstimate,
            estimatedDoseStandardDeviation = sumStandardDeviations.takeIf { it > 0 }
        )
    }

    val statsModelFlow: StateFlow<StatsModel> =
        combine(
            allExperiencesSortedFlow,
            optionFlow,
            combine(consumerFlow, companionFlow, isStatsByIngestionTimeFlow) { consumerName, companions, byIngestionTime ->
                Triple(consumerName, companions, byIngestionTime)
            },
            substanceRepo.personalDoseScales
        ) { experiences, option, filters, _ ->
            val (consumerName, companions, byIngestionTime) = filters
            buildStatsModel(experiences, option, consumerName, companions, byIngestionTime)
        }.flowOn(Dispatchers.Default).stateIn(
            initialValue = StatsModel(
                selectedOption = TimePickerOption.WEEKS_26,
                areThereAnyIngestions = false,
                startDateText = "",
                statItems = emptyList(),
                chartBuckets = emptyList(),
                consumerName = null,
                isByIngestionTime = false
            ),
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000)
        )

    val sortedConsumerNamesFlow =
        experienceRepo.getSortedIngestions(limit = 200).map { ingestions ->
            return@map ingestions.mapNotNull { it.consumerName }.distinct()
        }.stateIn(
            initialValue = emptyList(),
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000)
        )

    val ownerUserNameFlow = userPreferences.ownerUserNameFlow.stateIn(
        initialValue = "You",
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000)
    )
}

data class StatsModel(
    val selectedOption: TimePickerOption,
    val areThereAnyIngestions: Boolean,
    val startDateText: String,
    val statItems: List<StatItem>,
    val chartBuckets: List<List<ColorCount>>,
    val consumerName: String?,
    val isByIngestionTime: Boolean = false,
    val chartUsesRelativeDose: Boolean = false
)

data class ColorCount(val color: AdaptiveColor, val count: Double)

data class StatItem(
    val substanceName: String,
    val substanceRepo: SubstanceRepository? = null,
    val color: AdaptiveColor,
    val experienceCount: Int,
    val ingestionCount: Int,
    val routeCounts: List<RouteCount>,
    val totalDose: TotalDose?,
    val relativeTotalDose: Double?
)

data class RouteCount(val administrationRoute: AdministrationRoute, val count: Int)

data class TotalDose(
    val dose: Double,
    val units: String,
    val isEstimate: Boolean,
    val estimatedDoseStandardDeviation: Double?
)

enum class TimePickerOption {
    DAYS_7 {
        override val displayText = "7D"
        override val longDisplayText = "Last week"
        override val tabIndex = 0
        override val bucketCount = 7
        override val oneBucketSize: Period = Period.ofDays(1)
        override val allBucketSizes: Period = Period.ofDays(7)
    },
    DAYS_30 {
        override val displayText = "30D"
        override val longDisplayText = "Last month"
        override val tabIndex = 1
        override val bucketCount = 30
        override val oneBucketSize: Period = Period.ofDays(1)
        override val allBucketSizes: Period = Period.ofDays(30)
    },
    WEEKS_26 {
        override val displayText = "26W"
        override val longDisplayText = "Half year"
        override val tabIndex = 2
        override val bucketCount = 26
        override val oneBucketSize: Period =
            Period.ofDays(7) // the max time unit that can be used for subtraction is days
        override val allBucketSizes: Period = Period.ofDays(7 * bucketCount)
    },
    MONTHS_12 {
        override val displayText = "12M"
        override val longDisplayText = "Last year"
        override val tabIndex = 3
        override val bucketCount = 12
        override val oneBucketSize: Period = Period.ofDays(30)
        override val allBucketSizes: Period = Period.ofDays(30 * bucketCount)
    },
    YEARS_10 {
        override val displayText = "10Y"
        override val longDisplayText = "10 years"
        override val tabIndex = 4
        override val bucketCount = 10
        override val oneBucketSize: Period = Period.ofDays(365)
        override val allBucketSizes: Period = Period.ofDays(365 * bucketCount)
    };

    abstract val displayText: String
    abstract val longDisplayText: String
    abstract val tabIndex: Int
    abstract val bucketCount: Int
    abstract val oneBucketSize: Period
    abstract val allBucketSizes: Period
}

fun Instant.getEndOfDay(): Instant = this.atOffset(ZoneOffset.UTC)
    .with(LocalTime.of(23, 59, 59, this.nano))
    .toInstant()
