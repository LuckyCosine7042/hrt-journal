package org.localjournal.mobile.hrt

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.isaakhanimann.journal.data.room.experiences.ExperienceRepository
import com.isaakhanimann.journal.data.room.experiences.entities.Ingestion
import com.isaakhanimann.journal.data.room.experiences.relations.IngestionWithCompanionAndCustomUnit
import com.isaakhanimann.journal.data.substances.classes.Substance
import com.isaakhanimann.journal.data.substances.repositories.SubstanceRepository
import com.isaakhanimann.journal.localization.I18n
import com.isaakhanimann.journal.ui.tabs.settings.combinations.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import org.localjournal.mobile.Reminders
import org.localjournal.mobile.storage.MedicationRepository

internal data class HrtJournalEntry(
    val record: Ingestion,
    val dose: HrtDose?,
)

internal fun isHrtSubstance(substance: Substance): Boolean = "hrt" in substance.categories

internal fun Ingestion.toHrtDose(amount: Double? = dose, unit: String? = units): HrtDose? =
    if (amount == null || unit == null) null
    else HrtDose(substanceName, administrationRoute, amount, unit, time.toEpochMilli(), endTime?.toEpochMilli())
        .takeIf { it.isValid }

private fun HrtDose.toJournalIntake(note: String?): Ingestion = Ingestion(
    substanceName = name,
    time = Instant.ofEpochMilli(time),
    endTime = end?.let(Instant::ofEpochMilli),
    administrationRoute = route,
    dose = amount,
    units = units,
    experienceId = 0,
    isDoseAnEstimate = false,
    estimatedDoseStandardDeviation = null,
    notes = note,
    consumerName = null,
    stomachFullness = null,
    customUnitId = null
)

internal fun hrtJournalEntries(
    ingestions: List<IngestionWithCompanionAndCustomUnit>, names: Set<String>
): List<HrtJournalEntry> = ingestions.mapNotNull { row ->
    val record = row.ingestion
    if (record.consumerName != null || record.substanceName !in names) null
    else HrtJournalEntry(record, if (record.customUnitId != null && row.customUnit?.dose == null) null
        else record.toHrtDose(row.pureDose, row.originalUnit))
}

@HiltViewModel
internal class HrtViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ExperienceRepository,
    private val userPreferences: UserPreferences,
    val substances: SubstanceRepository,
) : ViewModel() {
    val catalog = substances.getAllSubstances().filter(::isHrtSubstance)
    private val names = catalog.map { it.name }.toSet()

    val journal = repository.getAllIngestionsWithCustomUnitsFlow().map { hrtJournalEntries(it, names) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val state = userPreferences.hrtStateFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HrtState())

    suspend fun identifyEstradiolInjection(id: Int, esterName: String) = withContext(Dispatchers.IO) {
        require(esterName in names && esterName in modeledEstradiolEsters)
        check(repository.identifyEstradiolInjection(id, esterName))
    }

    suspend fun updateState(update: (HrtState) -> HrtState) {
        withContext(Dispatchers.IO) { userPreferences.updateHrtState(update) }
    }

    suspend fun persistPlans(plans: List<HrtPlan>) {
        updateState { it.copy(plans = plans) }
        refreshReminders()
    }

    suspend fun addDoses(doses: List<HrtDose>, note: String? = null): Int = withContext(Dispatchers.IO) {
        require(doses.all { it.name in names && it.isValid })
        val inserted = repository.insertLinkedHealthIntakes(doses.map { it.toJournalIntake(note) }, I18n.translate(context, "hrt_entry"))
        Reminders.refresh(context, MedicationRepository.open(context))
        inserted
    }

    private suspend fun refreshReminders() = withContext(Dispatchers.IO) {
        Reminders.refresh(context, MedicationRepository.open(context))
    }
}
