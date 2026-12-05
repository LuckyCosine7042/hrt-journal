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

package com.isaakhanimann.journal.ui.tabs.journal.components

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import com.isaakhanimann.journal.ui.theme.journalAction
import com.isaakhanimann.journal.ui.theme.journalDateBounds
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.isaakhanimann.journal.data.room.experiences.relations.ExperienceWithIngestionsCompanionsAndRatings
import com.isaakhanimann.journal.data.room.experiences.relations.IngestionWithCompanionAndCustomUnit
import com.isaakhanimann.journal.data.substances.repositories.SubstanceRepository
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.journal.experience.ShareableExperienceCard
import com.isaakhanimann.journal.ui.tabs.journal.experience.prepareShareableExperienceCardData
import com.isaakhanimann.journal.ui.theme.JournalTheme
import com.isaakhanimann.journal.ui.utils.getDateWithWeekdayText
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import java.time.Instant
import com.isaakhanimann.journal.ui.utils.renderComposeViewToBitmap
import com.isaakhanimann.journal.ui.utils.shareBitmap
import kotlinx.coroutines.launch

@Preview(showBackground = true)
@Composable
fun ExperienceRow(
    @PreviewParameter(
        ExperienceWithIngestionsCompanionsAndRatingsPreviewProvider::class
    ) experienceWithIngestionsCompanionsAndRatings: ExperienceWithIngestionsCompanionsAndRatings,
    rowViewModel: ExperienceRowViewModel = hiltViewModel(),
    navigateToExperienceScreen: () -> Unit = {},
    isTimeRelativeToNow: Boolean = true,
    substanceRepository: SubstanceRepository,
    ownerUserName: String = i18n("you")
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .journalAction(navigateToExperienceScreen)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val context = LocalContext.current
        val currentView = LocalView.current
        val coroutineScope = rememberCoroutineScope()
        val experience = experienceWithIngestionsCompanionsAndRatings.experience
        val ingestions = remember(experienceWithIngestionsCompanionsAndRatings) {
            experienceWithIngestionsCompanionsAndRatings.ingestionsWithCompanions.sortedBy { it.ingestion.time }
        }
        val substanceRepo = rowViewModel.substanceRepo
        val interactionChecker = rowViewModel.interactionChecker
        val getSubstanceDisplayName = rowViewModel.substanceRepo::getDisplayName
        val achievements = rowViewModel.achievementsFlow.collectAsState().value

        ExperienceDateTile(
            experienceWithIngestionsCompanionsAndRatings.sortInstant, ingestions,
            Modifier.journalDateBounds(experience.id)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = experience.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (experience.isFavorite) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = i18n("journal_is_favorite")
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                val substanceNames = remember(ingestions) {
                    ingestions.map {
                        substanceRepository.getDisplayName(it.ingestion.substanceName)
                    }.distinct()
                        .joinToString(separator = ", ")
                }
                if (substanceNames.isNotEmpty()) {
                    Text(text = substanceNames, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                } else {
                    Text(
                        text = i18n("no_substance_yet"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val rating = experienceWithIngestionsCompanionsAndRatings.rating?.sign
                if (rating != null) {
                    Text(text = rating, style = MaterialTheme.typography.bodyMedium)
                }
            }
            val consumerNames = remember(ingestions, ownerUserName) {
                ingestions.map {
                    (
                        it.ingestion.consumerName?.ifBlank { ownerUserName }
                            ?: ownerUserName
                        )
                }.distinct()
                    .joinToString(separator = ", ")
            }

            if (consumerNames.isNotEmpty()) {
                Text(text = consumerNames, style = MaterialTheme.typography.labelSmall)
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                val timeStyle = MaterialTheme.typography.labelSmall
                if (isTimeRelativeToNow) {
                    RelativeDateTextNew(
                        dateTime = experienceWithIngestionsCompanionsAndRatings.sortInstant,
                        style = timeStyle
                    )
                } else {
                    Text(
                        text = experienceWithIngestionsCompanionsAndRatings.sortInstant.getDateWithWeekdayText(),
                        style = timeStyle
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                val location = experience.location
                if (location != null) {
                    Text(
                        text = location.name,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
        IconButton(onClick = {
            coroutineScope.launch {
                try {
                    val activity = context as? androidx.activity.ComponentActivity
                    if (activity != null) {
                        val timedNotes = rowViewModel.experienceRepo.getTimedNotes(experience.id)
                        val cardData = prepareShareableExperienceCardData(
                            substanceRepo = substanceRepo,
                            interactionChecker = interactionChecker,
                            ownerUserName = ownerUserName,
                            getSubstanceDisplayName = getSubstanceDisplayName,
                            timedNotes = timedNotes,
                            achievements = achievements,
                            experienceWithIngestionsCompanionsAndRatings = experienceWithIngestionsCompanionsAndRatings
                        )
                        val bitmap = renderComposeViewToBitmap(
                            context = context,
                            widthPx = 1080,
                            lifecycleView = currentView,
                            content = {
                                JournalTheme {
                                    ShareableExperienceCard(cardData = cardData)
                                }
                            },
                            postLayoutDelayMs = 300L
                        )
                        shareBitmap(context, bitmap)
                    }
                } catch (e: Exception) {
                    Log.e("ExperienceRow", "error", e)
                    Toast.makeText(context, "${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }) {
            Icon(
                Icons.Outlined.Share,
                contentDescription = i18n("common_share"),
                modifier = Modifier.size(ButtonDefaults.IconSize)
            )
        }
    }
}

@Composable
private fun ExperienceDateTile(
    instant: Instant,
    ingestions: List<IngestionWithCompanionAndCustomUnit>,
    modifier: Modifier,
) {
    val dark = isSystemInDarkTheme()
    val primary = MaterialTheme.colorScheme.primary
    val colors = remember(ingestions, dark, primary) {
        ingestions.mapNotNull { it.substanceCompanion?.color?.getComposeColor(dark) }.distinct().take(4)
            .ifEmpty { listOf(primary) }
    }
    val day = remember(instant) { instant.getStringOfPattern("dd") }
    val month = instant.getStringOfPattern("MMM")
    Column(
        modifier.width(60.dp).heightIn(min = 62.dp).clip(RoundedCornerShape(16.dp))
             .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(
                lerp(Color(0xFF161224), colors.first(), .22f),
                lerp(Color(0xFF312437), colors.last(), .47f)))).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(day, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(month, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 5.dp)) {
            colors.forEach { color ->
                Box(Modifier.size(width = 8.dp, height = 3.dp).background(lerp(color, Color.White, 0.25f), RoundedCornerShape(2.dp)))
            }
        }
    }
}
