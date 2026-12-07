package org.localjournal.mobile

import com.isaakhanimann.journal.data.room.experiences.entities.AdaptiveColor
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.ReleaseForm
import com.isaakhanimann.journal.data.substances.classes.roa.RoaKineticCurve
import com.isaakhanimann.journal.data.substances.parse.SubstanceParser
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.AllTimelinesModel
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.DataForOneTimedNote
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.TimelineWindow
import com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.fitWindow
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

    @Test fun widerAxisLabelsUseFewerTicksWithEvenSpacing() {
        val seconds = 16 * 3600f
        val axis = com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.AxisDrawable(
            Instant.parse("2026-12-07T10:30:00Z"), seconds
        )
        val width = 900f
        val narrow = axis.getFullHours(width / seconds, width, minLabelSpacingPixels = 90f)
        val wide = axis.getFullHours(width / seconds, width, minLabelSpacingPixels = 155f)
        assertTrue(wide.size in 3 until narrow.size)
        val gaps = wide.zipWithNext { previous, next -> next.distanceFromStart - previous.distanceFromStart }
        assertTrue(gaps.all { kotlin.math.abs(it - gaps.first()) < .01f })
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
    @Test fun mixedDurationsFitIndependentlyAndNotesRemainReachable() {
        val start = Instant.parse("2026-11-29T14:24:00Z")
        val note = DataForOneTimedNote(start.plusSeconds(172800), AdaptiveColor.PURPLE)
        fun model(halfHours: Double) = AllTimelinesModel(listOf(DataForOneEffectLine(
            "Sample", AdministrationRoute.ORAL, null, 1f, .5f, AdaptiveColor.BLUE, start, null,
            RoaKineticCurve.fromTiming(halfHours / 5, halfHours, 0.0)
        )), emptyList(), listOf(note))
        val (extent, short) = model(.05).fitWindow(start)
        val (_, long) = model(70.0).fitWindow(start)
        assertTrue(short.seconds in 1200f..1400f)
        assertTrue(long.seconds > 7 * 86400)
        assertTrue(extent > 172800)
        val zoom = short.transform(extent, 2f, 0f, .25f)
        assertEquals(short.seconds * .25f, zoom.offset + zoom.seconds * .25f, .01f)
        assertEquals(extent, zoom.transform(extent, 1f, -100000f).let { it.offset + it.seconds }, .01f)
        assertEquals(0f, zoom.transform(extent, 1f, 100000f).offset, 0f)
    }

    @Test fun customTimingIsOptionalAndRoundTripsWithOldBackups() {
        val old = """{"name":"Sample","units":"mg","description":""}"""
        val json = kotlinx.serialization.json.Json
        val profile = json.decodeFromString<com.isaakhanimann.journal.data.room.experiences.entities.CustomSubstance>(old)
        assertNull(profile.peakHours)
        val revised = profile.copy(halfLifeHours = 4.0, peakHours = .75)
        assertEquals(revised, json.decodeFromString<com.isaakhanimann.journal.data.room.experiences.entities.CustomSubstance>(
            json.encodeToString(revised)))
        assertNull(RoaKineticCurve.fromTiming(-1.0, 4.0, 0.0))
        assertNull(RoaKineticCurve.fromTiming(1.0, Double.NaN, 0.0))
        val points = requireNotNull(RoaKineticCurve.fromTiming(.75, 4.0, 0.0)).points
        assertEquals(.75, points.maxBy { it.fractionOfPeak }.seconds / 3600.0, .03)
        val ticks = com.isaakhanimann.journal.ui.tabs.journal.experience.timeline.drawables.AxisDrawable(
            Instant.EPOCH, 300f).getFullHours(1f, 300f)
        assertTrue(ticks.size >= 3)
    }

    @Test fun labelStartingRangeIsSeparateFromTheLabeledUpperLimit() {
        val dose = substance("Duloxetine").roas.single().doseLabels.single()
        assertEquals(40.0, dose.adultMddInitialMgPerDay!!, 0.0)
        assertEquals(60.0, dose.adultMddInitialUpperMgPerDay!!, 0.0)
        assertEquals(120.0, dose.adultMddUpperMgPerDay!!, 0.0)
    }
}
