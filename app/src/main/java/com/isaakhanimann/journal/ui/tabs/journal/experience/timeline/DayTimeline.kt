package com.isaakhanimann.journal.ui.tabs.journal.experience.timeline

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.TimeDisplayOption
import com.isaakhanimann.journal.ui.utils.TimeFormat
import com.isaakhanimann.journal.ui.utils.getStringOfPattern
import java.time.Duration
import java.time.Instant

internal const val TIMELINE_DAY_SECONDS = 86_400L

internal data class TimelineDay(
    val start: Instant,
    val end: Instant,
    val page: Long,
    val lastPage: Long,
)

internal fun AllTimelinesModel.dayAt(requestedPage: Long): TimelineDay {
    val lastPage = Duration.between(startTime, lastRecordedTime).seconds / TIMELINE_DAY_SECONDS
    val page = requestedPage.coerceIn(0L, lastPage)
    val start = startTime.plusSeconds(page * TIMELINE_DAY_SECONDS)
    return TimelineDay(start, start.plusSeconds(TIMELINE_DAY_SECONDS), page, lastPage)
}

@Composable
fun DayTimeline(
    model: AllTimelinesModel,
    isShowingCurrentTime: Boolean,
    timeDisplayOption: TimeDisplayOption,
    chartModifier: Modifier = Modifier,
    horizontallyScrollable: Boolean = false,
) {
    var requestedPage by rememberSaveable(model.startTime.epochSecond) { mutableLongStateOf(0L) }
    val day = model.dayAt(requestedPage)
    val endpointPattern = "MMM d, ${TimeFormat.timePattern}"
    val interval = i18n(
        "timeline_day_range",
        mapOf("from" to day.start.getStringOfPattern(endpointPattern), "to" to day.end.getStringOfPattern(endpointPattern))
    )
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (day.lastPage > 0) {
                IconButton(onClick = { requestedPage = day.page - 1 }, enabled = day.page > 0) {
                    Icon(Icons.AutoMirrored.Filled.NavigateBefore, i18n("timeline_previous_day"))
                }
            }
            Text(
                text = interval,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (day.lastPage > 0) {
                IconButton(onClick = { requestedPage = day.page + 1 }, enabled = day.page < day.lastPage) {
                    Icon(Icons.AutoMirrored.Filled.NavigateNext, i18n("timeline_next_day"))
                }
            }
        }
        Box(modifier = if (horizontallyScrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier) {
            AllTimelines(
                model = model,
                isShowingCurrentTime = isShowingCurrentTime,
                timeDisplayOption = timeDisplayOption,
                modifier = chartModifier,
                dayStart = day.start
            )
        }
    }
}
