package org.localjournal.mobile

import com.isaakhanimann.journal.data.achievement.AchievementCondition
import com.isaakhanimann.journal.data.achievement.AchievementDefinition
import com.isaakhanimann.journal.data.achievement.AchievementEvaluator
import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.data.room.experiences.entities.CustomUnit
import com.isaakhanimann.journal.data.room.experiences.entities.Ingestion
import com.isaakhanimann.journal.data.room.experiences.relations.IngestionWithCompanionAndCustomUnit
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.classes.roa.DoseClass
import com.isaakhanimann.journal.data.substances.classes.roa.PersonalDoseScale
import com.isaakhanimann.journal.ui.tabs.stats.ColorCount
import com.isaakhanimann.journal.ui.tabs.stats.buildStatsColorBuckets
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicationStatsAndAchievementTest {
    private val condition = AchievementDefinition(
        "winter_bird_home", "winter_bird_home.jpg",
        AchievementCondition.SingleDoseAbove("Diphenhydramine", 20.0)
    )

    private fun ingestion(amount: Double?, unit: String? = "mg") = Ingestion(
        substanceName = "Diphenhydramine", time = Instant.EPOCH, administrationRoute = AdministrationRoute.ORAL,
        dose = amount, units = unit, isDoseAnEstimate = false, estimatedDoseStandardDeviation = null,
        experienceId = 1, notes = null, stomachFullness = null, consumerName = null, customUnitId = null
    )

    @Test fun winterBirdIsOneStrictlyAboveThresholdWithKnownMass() {
        val ignored = listOf(
            ingestion(20.0), ingestion(11.0), ingestion(11.0), ingestion(null), ingestion(50.0, "mL"),
            ingestion(0.02, "g"), ingestion(80.0).copy(substanceName = "Sertraline")
        )
        assertFalse(AchievementEvaluator.evaluate(condition, ignored, null))
        assertTrue(AchievementEvaluator.evaluate(condition, listOf(ingestion(20.01)), null))
        assertTrue(AchievementEvaluator.evaluate(condition, listOf(ingestion(20_100.0, "μg")), null))
    }

    @Test fun customUnitUsesActualMassForAchievement() {
        val unit = CustomUnit(
            substanceName = "Diphenhydramine", name = "Test unit", administrationRoute = AdministrationRoute.ORAL,
            unit = "units", originalUnit = "mg", dose = 10.5, isEstimate = false,
            estimatedDoseStandardDeviation = null, note = "", isArchived = false
        )
        val record = ingestion(2.0, "units").copy(customUnitId = 3)
        assertTrue(AchievementEvaluator.evaluateRecorded(
            condition, listOf(IngestionWithCompanionAndCustomUnit(record, null, unit)), null
        ))
        assertFalse(AchievementEvaluator.evaluateRecorded(
            condition, listOf(IngestionWithCompanionAndCustomUnit(record, null, null)), null
        ))
    }

    @Test fun unscaledMedicationStillHasItsOwnColorInTheSharedChart() {
        val red = AdaptiveColor.RED
        val blue = AdaptiveColor.BLUE
        val chart = buildStatsColorBuckets(listOf(
            listOf(red to 3.5),
            listOf(blue to null, blue to null, red to 0.75)
        ))
        assertFalse(chart.usesRelativeDose)
        assertEquals(listOf(ColorCount(red, 1.0)), chart.values.first())
        assertEquals(listOf(ColorCount(blue, 2.0), ColorCount(red, 1.0)), chart.values.last())
        val scaled = buildStatsColorBuckets(listOf(listOf(red to 1.5, blue to 0.75)))
        assertTrue(scaled.usesRelativeDose)
        assertEquals(listOf(ColorCount(red, 1.5), ColorCount(blue, 0.75)), scaled.values.single())
        assertEquals(blue, AdaptiveColor.forSubstance("Sertraline", blue))
        assertTrue(AdaptiveColor.forSubstance("Sertraline", null).isPreferred)
    }

    @Test fun personalScalePersistsAndFeedsOriginalClassAndDots() {
        val scale = PersonalDoseScale("Example", AdministrationRoute.ORAL, "mg", 1.0, 2.0, 3.0, 4.0)
        assertEquals(listOf(scale), PersonalDoseScale.decode(PersonalDoseScale.encode(listOf(scale))))
        assertFalse(scale.copy(common = scale.light).isValid)
        assertFalse(scale.copy(heavy = Double.POSITIVE_INFINITY).isValid)
        assertEquals(DoseClass.LIGHT, scale.asRoaDose().getDoseClass(1.0))
        assertEquals(DoseClass.COMMON, scale.asRoaDose().getDoseClass(2.0))
        assertEquals(DoseClass.STRONG, scale.asRoaDose().getDoseClass(3.0))
        assertEquals(DoseClass.HEAVY, scale.asRoaDose().getDoseClass(4.0))
        assertEquals(4, scale.asRoaDose().getNumDots(4.0))
        assertFalse(scale.asRoaDose().shouldUseVolumetricDosing)
    }
}
