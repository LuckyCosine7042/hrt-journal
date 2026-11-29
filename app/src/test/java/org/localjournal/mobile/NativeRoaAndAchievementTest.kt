package org.localjournal.mobile

import com.isaakhanimann.journal.data.achievement.AchievementCondition
import com.isaakhanimann.journal.data.achievement.AchievementDefinition
import com.isaakhanimann.journal.data.achievement.AchievementEvaluator
import com.isaakhanimann.journal.data.room.experiences.entities.Ingestion
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.parse.SubstanceParser
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class NativeRoaAndAchievementTest {
    @Test fun pharmacokineticReferencesDoNotSetEffectDuration() {
        val result = SubstanceParser().parseSubstance("""
            {"name":"Example","url":"https://example.org","roas":[
                {"name":"intramuscular","dose":{"units":"mg"},"kinetics":[
                    {"source":"https://example.org/reference","timeToPeak":{"min":2,"max":2,"units":"days"}},
                    {"source":"https://example.org/invalid","halfLife":{"min":10,"max":5,"units":"hours"}},
                    {"source":"file:///invalid","halfLife":{"min":12,"max":12,"units":"hours"}}
                ]}
            ]}
        """.trimIndent())!!
        val route = result.roas.single()
        assertEquals(AdministrationRoute.INTRAMUSCULAR, route.route)
        assertEquals("mg", route.roaDose?.units)
        assertNull(route.roaDuration)
        assertEquals(2, route.kinetics.size)
        assertEquals(172800f, route.kinetics.first().timeToPeak!!.minInSec!!, 0f)
        assertNull(route.kinetics.last().halfLife)
    }

    @Test fun memorialAchievementRequiresAPositiveOxycodoneEntry() {
        val definition = AchievementDefinition("rip_luckycosine7042", "rip_luckycosine7042.jpg",
            AchievementCondition.SubstanceUsed("Oxycodone"))
        val entry = Ingestion(
            substanceName = "Oxycodone", time = Instant.EPOCH, administrationRoute = AdministrationRoute.ORAL,
            dose = 0.0, isDoseAnEstimate = false, estimatedDoseStandardDeviation = null,
            units = "mg", experienceId = 1, notes = null, stomachFullness = null, consumerName = null,
            customUnitId = null
        )
        assertFalse(AchievementEvaluator.evaluate(definition, listOf(entry, entry.copy(dose = null),
            entry.copy(dose = -1.0), entry.copy(substanceName = "Other", dose = 1.0)), null))
        assertTrue(AchievementEvaluator.evaluate(definition, listOf(entry.copy(dose = 1.0)), null))
    }

    @Test fun valerateAchievementUsesTheCatalogSubstanceAcrossRoutes() {
        val definition = AchievementDefinition(
            "valerate_trans_pride", "valerate_trans_pride.png",
            AchievementCondition.SubstanceUsed("Estradiol valerate")
        )
        val record = Ingestion(
            substanceName = "Estradiol valerate", time = Instant.EPOCH, administrationRoute = AdministrationRoute.ORAL,
            dose = 1.0, isDoseAnEstimate = false, estimatedDoseStandardDeviation = null,
            units = "mg", experienceId = 1, notes = null, stomachFullness = null, consumerName = null, customUnitId = null
        )
        assertTrue(AchievementEvaluator.evaluate(definition, listOf(record), null))
        assertTrue(AchievementEvaluator.evaluate(definition, listOf(record.copy(
            administrationRoute = AdministrationRoute.INTRAMUSCULAR
        )), null))
        assertFalse(AchievementEvaluator.evaluate(definition, listOf(
            record.copy(dose = null),
            record.copy(dose = 0.0),
            record.copy(substanceName = "Estradiol")
        ), null))
    }
}
