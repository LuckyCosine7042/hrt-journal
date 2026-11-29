package org.localjournal.mobile

import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.ReleaseForm
import com.isaakhanimann.journal.data.substances.classes.roa.RoaKineticCurve
import com.isaakhanimann.journal.data.substances.parse.SubstanceParser
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.AllTimelinesModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.DataForOneTimedNote
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.TIMELINE_DAY_SECONDS
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.dayAt
import com.isaakhanimann.journal.ui.tabs.journal.experience.components.DataForOneEffectLine
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.FullHour
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.fitAxisLabels
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoaReferenceCurveTest {
    private val parser = SubstanceParser()
    private fun substance(name: String) =
        requireNotNull(parser.parseSubstance(File("src/main/assets/substances/root/$name.json").readText()))

    @Test fun everyRequestedRouteHasAValidCurve() {
        val names = listOf(
            "Sertraline", "Escitalopram", "Fluoxetine", "Duloxetine", "Venlafaxine", "Desvenlafaxine",
            "Bupropion", "Mirtazapine", "Estradiol", "Estradiol valerate", "Estradiol benzoate",
            "Estradiol cypionate", "Progesterone", "Testosterone cypionate", "Spironolactone",
            "Citalopram", "Fluvoxamine", "Vortioxetine", "Levomilnacipran", "Cyproterone acetate", "Finasteride",
        )
        val routes = names.flatMap { name -> substance(name).roas.filter { it.kinetics.isNotEmpty() } }
        assertEquals(23, routes.size)
        val profiles = routes.flatMap { it.kinetics }.mapNotNull { it.curve }
        assertEquals(25, profiles.size)
        routes.forEach { route ->
            assertTrue(route.kinetics.any { it.curve != null })
            assertTrue(route.doseLabels.isNotEmpty())
        }
        profiles.forEach { profile ->
            assertEquals(0f, profile.points.first().fractionOfPeak, 0f)
            assertEquals(1f, profile.points.maxOf { it.fractionOfPeak }, 0f)
            assertTrue(profile.points.all { it.fractionOfPeak in 0f..1f })
            assertTrue(profile.points.zipWithNext().all { (a, b) -> b.seconds > a.seconds })
            assertTrue(profile.points.last().fractionOfPeak < 0.2f)
        }
    }

    @Test fun timingFitReachesPublishedPeakAndPreservesDelay() {
        val delayed = requireNotNull(substance("Duloxetine").roas.single().kinetics.first().curve)
        assertEquals(6f, delayed.points.maxBy { it.fractionOfPeak }.seconds / 3600f, 0.3f)
        assertTrue(delayed.points.takeWhile { it.seconds <= 7200f }.all { it.fractionOfPeak == 0f })
        val spironolactone = requireNotNull(substance("Spironolactone").roas.single().kinetics.first().curve)
        assertEquals(2.6f, spironolactone.points.maxBy { it.fractionOfPeak }.seconds / 3600f, 0.1f)
        assertNull(RoaKineticCurve.fromTiming(2.0, 5.0, 3.0))
    }

    @Test fun venlafaxineReleaseFormsResolveDifferentCurvesAndNeverAddEffectData() {
        val venlafaxine = substance("Venlafaxine")
        val oral = AdministrationRoute.ORAL
        val instant = requireNotNull(venlafaxine.getKineticReference(oral, ReleaseForm.IMMEDIATE_RELEASE)).curve!!
        val extended = requireNotNull(venlafaxine.getKineticReference(oral, ReleaseForm.EXTENDED_RELEASE)).curve!!
        assertEquals(2f, instant.points.maxBy { it.fractionOfPeak }.seconds / 3600f, 0.2f)
        assertEquals(5.5f, extended.points.maxBy { it.fractionOfPeak }.seconds / 3600f, 0.25f)
        assertNull(venlafaxine.getRoa(oral)?.roaDuration)
        assertNull(venlafaxine.getKineticReference(AdministrationRoute.INTRAMUSCULAR, null))
        assertNull(substance("Oxycodone").getKineticReference(oral, null))
    }

    @Test fun eachIngestionUsesOneCurveInTheNativeTimeline() {
        val profile = requireNotNull(substance("Estradiol cypionate").roas.first { it.route == AdministrationRoute.INTRAMUSCULAR }.kinetics.first().curve)
        val first = Instant.parse("2026-11-27T10:00:00Z")
        val nativeDuration = requireNotNull(substance("Bupropion").getRoa(AdministrationRoute.ORAL)?.roaDuration)
        val effect = DataForOneEffectLine(
            "Bupropion", AdministrationRoute.ORAL, nativeDuration, 1f, 0.5f,
            AdaptiveColor.PURPLE, first, null, profile
        )
        val reference = effect.copy(
            substanceName = "Estradiol cypionate", route = AdministrationRoute.INTRAMUSCULAR,
            roaDuration = null, startTime = first.plusSeconds(48 * 3600)
        )
        val infusion = reference.copy(endTime = reference.startTime.plusSeconds(60))
        val model = AllTimelinesModel(listOf(effect, reference, infusion), emptyList(), emptyList())
        assertEquals(first, model.startTime)
        assertEquals(reference.startTime, model.referenceTimelines.single().startTime)
        assertTrue(model.widthInSeconds > model.referenceTimelines.single().endSecondsFrom(first))
        assertEquals(2, model.groupDrawables.size)
        assertTrue(model.axisDrawable.useDates)
    }

    @Test fun axisDropsOverlappingAndClippedLabels() {
        val ticks = listOf(
            FullHour(10f, "11/27 03:00"), FullHour(55f, "11/27 08:00"), FullHour(110f, "11/27 13:00"),
            FullHour(160f, "11/27 18:00"), FullHour(220f, "11/27 23:00")
        )
        val visible = fitAxisLabels(ticks, width = 230f, spacing = 8f) { 90f }
        assertEquals(listOf(55f, 160f), visible.map { it.distanceFromStart })
    }

    @Test fun prescribingLabelDoesNotCreateLightToHeavyClassifications() {
        val route = substance("Citalopram").roas.single()
        val label = route.doseLabels.single()
        assertEquals(listOf(10.0, 20.0, 40.0), label.strengths)
        assertEquals(20.0, label.adultMddInitialMgPerDay!!, 0.0)
        assertEquals(40.0, label.adultMddUpperMgPerDay!!, 0.0)
        assertNull(route.roaDose?.getDoseClass(40.0))
        assertTrue(substance("Oxycodone").roas.any { it.roaDose?.heavyMin != null })
    }
    @Test fun longModelTailDoesNotStretchTheFirstDayOrCreateEmptyPages() {
        val drug = substance("Estradiol cypionate")
        val profile = requireNotNull(drug.roas.first { it.route == AdministrationRoute.INTRAMUSCULAR }.kinetics.first().curve)
        val time = Instant.parse("2026-11-29T14:24:00Z")
        val entry = DataForOneEffectLine(
            drug.name, AdministrationRoute.INTRAMUSCULAR, null, 1f, 0.5f,
            AdaptiveColor.PURPLE, time, null, profile
        )
        val model = AllTimelinesModel(listOf(entry), emptyList(), emptyList())
        assertTrue(model.widthInSeconds > 7 * TIMELINE_DAY_SECONDS)
        val day = model.dayAt(0)
        assertEquals(time, day.start)
        assertEquals(time.plusSeconds(86_400), day.end)
        assertEquals(0L, day.lastPage)
        assertEquals(day, model.dayAt(1))
    }

    @Test fun nextDayUsesRecordedInstantsRatherThanTheCurveLength() {
        val time = Instant.parse("2026-11-29T14:24:00Z")
        val first = DataForOneEffectLine(
            "Example", AdministrationRoute.ORAL, null, 1f, 0.5f,
            AdaptiveColor.PURPLE, time, null
        )
        val later = DataForOneTimedNote(time.plusSeconds(2 * TIMELINE_DAY_SECONDS), AdaptiveColor.PURPLE)
        val model = AllTimelinesModel(listOf(first), emptyList(), listOf(later))
        assertEquals(2L, model.dayAt(0).lastPage)
        assertEquals(time.plusSeconds(TIMELINE_DAY_SECONDS), model.dayAt(1).start)
        assertEquals(later.time, model.dayAt(9).start)
        assertEquals(time, model.dayAt(-1).start)
    }

    @Test fun labelStartingRangeIsSeparateFromTheLabeledUpperLimit() {
        val dose = substance("Duloxetine").roas.single().doseLabels.single()
        assertEquals(40.0, dose.adultMddInitialMgPerDay!!, 0.0)
        assertEquals(60.0, dose.adultMddInitialUpperMgPerDay!!, 0.0)
        assertEquals(120.0, dose.adultMddUpperMgPerDay!!, 0.0)
    }
}
