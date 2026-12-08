/*
 * Copyright (c) 2023. Isaak Hanimann.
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

import com.isaakhanimann.journal.ui.main.GuideStep
import com.isaakhanimann.journal.ui.main.guideTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import com.isaakhanimann.journal.ui.main.MainTabTopAppBar
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.localization.i18nOrDefault
import com.isaakhanimann.journal.ui.main.bottomBarNestedScroll
import com.isaakhanimann.journal.ui.main.bottomBarOverlayDp
import com.isaakhanimann.journal.ui.main.bottomBarOverlayPadding
import com.isaakhanimann.journal.ui.tabs.search.substancerow.SubstanceRow
import com.isaakhanimann.journal.ui.theme.libraryCard
import com.isaakhanimann.journal.ui.theme.JournalTopBar
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.fillMaxSize
import com.isaakhanimann.journal.ui.theme.JournalTheme
import com.isaakhanimann.journal.ui.theme.horizontalPadding
import com.isaakhanimann.journal.ui.utils.categoryNameKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    searchViewModel: SearchViewModel,
    onSubstanceTap: (substanceModel: SubstanceModel) -> Unit,
    onCustomSubstanceTap: (customSubstanceId: Int) -> Unit,
    navigateToAddCustomSubstanceScreen: () -> Unit,
    initialCategory: String? = null,
    onCategoryTap: (String) -> Unit = {},
    onLeaveCategory: (() -> Unit)? = null
) {
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val totalCount by searchViewModel.totalCount.collectAsState()
    val chipCategories by searchViewModel.chipCategoriesFlow.collectAsState()

    // Attach the collapsing scroll connection only when its app bar is present.
    val toolbar = if (initialCategory == null) TopAppBarDefaults.exitUntilCollapsedScrollBehavior() else null
    val toolbarScroll = if (toolbar != null) {
        Modifier.bottomBarNestedScroll().nestedScroll(toolbar.nestedScrollConnection)
    } else {
        Modifier
    }
    Scaffold(
        containerColor = org.localjournal.mobile.appearance.wallpaperScaffoldColor(),
        modifier = Modifier.fillMaxSize().then(toolbarScroll),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (toolbar != null) {
                MainTabTopAppBar(title = i18n("substances"), scrollBehavior = toolbar)
            } else {
                JournalTopBar(
                    title = {
                        initialCategory?.let { name ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(libraryCategoryLabel(name))
                                chipCategories.firstOrNull { it.rawName == name }?.let {
                                    CategoryCountText(it.count)
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { onLeaveCategory?.invoke() }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = i18n("common_back"))
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!isFocused) {
                FloatingActionButton(
                    modifier = Modifier.padding(bottom = bottomBarOverlayDp()),
                    onClick = { focusRequester.requestFocus() }
                ) {
                    Icon(Icons.Default.Keyboard, contentDescription = i18n("search_keyboard"))
                }
            }
        },
    ) { padding ->
        val searchText by searchViewModel.searchTextFlow.collectAsState()
        val activeFilters = remember(chipCategories) { chipCategories.filter { it.isActive } }
        val onFilterTapped: (String) -> Unit = { category ->
            if (onLeaveCategory != null && !showAll && searchText.isBlank() &&
                activeFilters.singleOrNull()?.rawName == category
            ) {
                focusManager.clearFocus()
                onLeaveCategory()
            } else {
                searchViewModel.onFilterTapped(category)
            }
        }
        val customColor = searchViewModel.customColor

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SearchField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .guideTarget(GuideStep.Search)
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState -> isFocused = focusState.isFocused },
                searchText = searchText,
                onChange = { searchViewModel.filterSubstances(searchText = it) },
                categories = chipCategories,
                onFilterTapped = onFilterTapped,
                isShowingFilter = true
            )


            val showingCategories = initialCategory == null && !showAll && searchText.isBlank() && activeFilters.isEmpty()
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(modifier = Modifier.guideTarget(GuideStep.Categories), selected = showingCategories, onClick = {
                    focusManager.clearFocus()
                    if (onLeaveCategory != null) onLeaveCategory()
                    else {
                        showAll = false
                        searchViewModel.clearSearchAndFilters()
                    }
                }, label = { Text(i18n("search_browse_categories")) })
                FilterChip(selected = !showingCategories && showAll && activeFilters.isEmpty() && searchText.isBlank(), onClick = {
                    focusManager.clearFocus()
                    searchViewModel.clearSearchAndFilters()
                    showAll = true
                }, label = {
                    val count = totalCount
                    Text(if (count == null) i18n("search_show_all") else
                        i18n("search_show_all_count", mapOf("count" to count.toString())))
                })
            }

            if (activeFilters.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    item { Spacer(modifier = Modifier.width(4.dp)) }
                    items(activeFilters.size) { index ->
                        val categoryChipModel = activeFilters[index]
                        CategoryChipDelete(categoryChipModel = categoryChipModel) {
                            onFilterTapped(categoryChipModel.rawName)
                        }
                    }
                    item { Spacer(modifier = Modifier.width(4.dp)) }
                }
            }

            if (showingCategories) {
                if (chipCategories.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LazyVerticalGrid(columns = GridCells.Adaptive(148.dp),
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    contentPadding = bottomBarOverlayPadding()) {
                    items(chipCategories, key = { it.rawName }) { category ->
                        LibraryCategoryRow(category, onClick = {
                            focusManager.clearFocus()
                            onCategoryTap(category.rawName)
                        })
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { AddCustomSubstanceButton(navigateToAddCustomSubstanceScreen) }
                }
            } else {
                val builtins by searchViewModel.filteredSubstancesFlow.collectAsState()
                val filteredCustomSubstances by searchViewModel.filteredCustomSubstancesFlow.collectAsState()
                val filteredSubstances = builtins.orEmpty()
                if (builtins == null && filteredCustomSubstances.isEmpty()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (filteredSubstances.isEmpty() && filteredCustomSubstances.isEmpty()) {
                    EmptySearchState(
                        activeFilters = activeFilters,
                        navigateToAddCustomSubstanceScreen = navigateToAddCustomSubstanceScreen
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = bottomBarOverlayPadding()) {
                        items(filteredCustomSubstances, key = { "custom_${it.id}" }) { customSubstance ->
                            SubstanceRow(
                                substanceModel = SubstanceModel(
                                    name = customSubstance.name,
                                    displayName = customSubstance.name,
                                    commonNames = emptyList(),
                                    categories = listOf(
                                        CategoryModel(rawName = "custom", color = customColor)
                                    ),
                                    hasSaferUse = false,
                                    hasInteractions = false
                                ),
                                cardItem = "custom:${customSubstance.id}",
                                onTap = { onCustomSubstanceTap(customSubstance.id) }
                            )
                        }

                        items(filteredSubstances, key = { it.name }) { substance ->
                            SubstanceRow(substanceModel = substance, onTap = {
                                onSubstanceTap(substance)
                            })
                        }

                        item { AddCustomSubstanceButton(navigateToAddCustomSubstanceScreen) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCategoryRow(category: CategoryChipModel, onClick: () -> Unit) {
    val name = libraryCategoryLabel(category.rawName)
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(4.dp).libraryCard("category:${category.rawName}")
    ) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(
            lerp(scheme.surfaceContainerLow, category.color, .18f), scheme.surfaceContainerLow)))
            .clickable(onClick = onClick).heightIn(min = 104.dp).padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(15.dp).background(category.color, CircleShape))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
            }
            Column {
                Text(name, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                CategoryCountText(category.count)
            }
        }
    }
}

@Composable
internal fun CategoryCountText(count: Int) {
    Text(
        text = i18n(
            if (count == 1) "search_category_count_one" else "search_category_count_many",
            mapOf("count" to count.toString())
        ),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun libraryCategoryLabel(rawName: String): String =
    if (rawName == "custom") i18n("search_custom")
    else i18nOrDefault(categoryNameKey(rawName), rawName)

@Preview
@Composable
private fun SearchScreenPreview() {
    val categories = listOf(
        CategoryChipModel("stimulants", androidx.compose.ui.graphics.Color(0xFF6750A4), true),
        CategoryChipModel("custom", androidx.compose.ui.graphics.Color.Cyan, false)
    )

    JournalTheme {
        Column {
            SearchField(
                modifier = Modifier.fillMaxWidth(),
                searchText = "",
                onChange = {},
                categories = categories,
                onFilterTapped = {},
                isShowingFilter = true
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                items(categories.filter { it.isActive }) { category ->
                    CategoryChipDelete(categoryChipModel = category, onClick = {})
                }
            }
            EmptySearchState(activeFilters = categories.filter { it.isActive }) {}
        }
    }
}

@Composable
private fun EmptySearchState(
    activeFilters: List<CategoryChipModel>,
    navigateToAddCustomSubstanceScreen: () -> Unit
) {
    Column {
        val activeCategoryNames = activeFilters.filter { it.isActive }.map { chip ->
            if (chip.rawName == "custom") {
                i18n("search_custom")
            } else {
                i18nOrDefault(categoryNameKey(chip.rawName), chip.rawName)
            }
        }
        when (activeCategoryNames.size) {
            0 -> Text(i18n("search_no_match"), modifier = Modifier.padding(10.dp))
            1 -> Text(
                i18n(
                    key = "search_no_match_single_tag",
                    replacements = mapOf("tag" to activeCategoryNames[0])
                ),
                modifier = Modifier.padding(10.dp)
            )

            else -> {
                val names = activeCategoryNames.joinToString(separator = "', '")
                Text(
                    i18n(
                        key = "search_no_match_multiple_tags",
                        replacements = mapOf("tags" to names)
                    ),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        AddCustomSubstanceButton(navigateToAddCustomSubstanceScreen)
    }
}

@Composable
private fun AddCustomSubstanceButton(navigateToAddCustomSubstanceScreen: () -> Unit) {
    TextButton(
        onClick = navigateToAddCustomSubstanceScreen,
        modifier = Modifier.padding(horizontal = horizontalPadding)
    ) {
        Icon(
            Icons.Outlined.Add,
            contentDescription = i18n("common_add")
        )
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(text = i18n("search_add_custom_substance"))
    }
}
