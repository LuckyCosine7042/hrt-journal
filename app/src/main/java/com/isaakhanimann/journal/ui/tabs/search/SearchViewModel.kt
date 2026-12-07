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

package com.isaakhanimann.journal.ui.tabs.search

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.isaakhanimann.journal.data.room.experiences.ExperienceRepository
import com.isaakhanimann.journal.data.substances.repositories.SearchRepository
import com.isaakhanimann.journal.data.substances.repositories.SubstanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*

@HiltViewModel(assistedFactory = SearchViewModel.Factory::class)
class SearchViewModel @AssistedInject constructor(
    experienceRepo: ExperienceRepository,
    substanceRepo: SubstanceRepository,
    searchRepository: SearchRepository,
    @Assisted initialCategory: String?
) : ViewModel() {

    private val _searchTextFlow = MutableStateFlow("")
    val searchTextFlow = _searchTextFlow.asStateFlow()

    private val filtersFlow = MutableStateFlow(listOfNotNull(initialCategory))

    private val customChipName = "custom"

    fun onFilterTapped(filterName: String) {
        filtersFlow.update { filters -> if (filterName in filters) filters - filterName else filters + filterName }
    }

    fun clearSearchAndFilters() {
        _searchTextFlow.value = ""
        filtersFlow.value = emptyList()
    }

    private val customSubstancesFlow = experienceRepo.getCustomSubstancesFlow()

    val totalCount = customSubstancesFlow.map { custom ->
        substanceRepo.getCatalogSize() + custom.size
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val chipCategoriesFlow = combine(filtersFlow, customSubstancesFlow) { filters, customSubstances ->
        val counts = substanceRepo.getCategoryCounts()
        listOf(CategoryChipModel(customChipName, customColor, customChipName in filters, customSubstances.size)) +
            substanceRepo.getAllCategories().map { category ->
                CategoryChipModel(category.name, category.color, category.name in filters, counts[category.name] ?: 0)
            }
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val customColor = Color.Cyan

    val filteredSubstancesFlow = combine(
        searchTextFlow,
        filtersFlow,
        experienceRepo.getSortedLastUsedSubstanceNamesFlow(limit = 200)
    ) {
            searchText,
            filters,
            recents
        ->
        return@combine searchRepository.getMatchingSubstances(
            searchText = searchText,
            filterCategories = filters,
            recentlyUsedSubstanceNamesSorted = recents
        ).map { it.toSubstanceModel() }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            initialValue = null,
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000)
        )

    fun filterSubstances(searchText: String) {
        _searchTextFlow.value = searchText
    }

    val filteredCustomSubstancesFlow =
        combine(customSubstancesFlow, searchTextFlow, filtersFlow) { customSubstances, searchText, filters ->
            if (filters.isNotEmpty() && customChipName !in filters) emptyList()
            else customSubstances.filter { it.name.contains(searchText, ignoreCase = true) }
        }.flowOn(Dispatchers.Default).stateIn(
            initialValue = emptyList(),
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000)
        )

    @AssistedFactory
    interface Factory {
        fun create(initialCategory: String?): SearchViewModel
    }
}

data class CategoryChipModel(val rawName: String, val color: Color, val isActive: Boolean, val count: Int = 0)

data class CategoryModel(val rawName: String, val color: Color)

/** Upstream-compatible marker color for custom substances. */
val customColor = Color.Cyan
