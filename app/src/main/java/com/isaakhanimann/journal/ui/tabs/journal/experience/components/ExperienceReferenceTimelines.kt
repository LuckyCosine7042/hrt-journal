package com.isaakhanimann.journal.ui.tabs.journal.experience.components

import com.isaakhanimann.journal.ui.tabs.journal.experience.models.IngestionElement

internal fun IngestionElement.referenceCurveForTimeline() =
    kineticReference?.curve?.takeIf {
        val ingestion = ingestionWithCompanionAndCustomUnit.ingestion
        val dose = ingestion.dose
        roaDuration == null && ingestion.endTime == null && (dose == null || dose > 0.0)
    }
