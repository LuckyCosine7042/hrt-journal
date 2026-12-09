package org.localjournal.mobile

import com.isaakhanimann.journal.data.room.experiences.entities.Ingestion
import com.isaakhanimann.journal.data.room.experiences.relations.IngestionWithCompanionAndCustomUnit
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.ui.main.navigation.routes.TopLevelDestinations
import com.isaakhanimann.journal.ui.main.navigation.routes.HrtTrackerRoute
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test
import org.localjournal.mobile.hrt.*

class HrtTrackingTest {
    @Test fun latestMeasuredLevelIgnoresFutureSamplesAndOtherHormones() {
        val first = HrtLab("old", HrtChannel.Estradiol, 110.0, "pg/mL", 100L)
        val latest = HrtLab("latest", HrtChannel.Estradiol, 550.65, "pmol/L", 200L)
        val future = latest.copy(id = "future", time = 500L)
        val testosterone = HrtLab("testosterone", HrtChannel.Testosterone, 22.0, "ng/dL", 220L)
        val samples = listOf(future, first, testosterone, latest, latest.copy(amount = -1.0, time = 225L))
        assertEquals(latest, latestHrtMeasurement(samples, HrtChannel.Estradiol, 230L))
        assertEquals(550.65 * 0.27238, latestHrtMeasurement(samples, HrtChannel.Estradiol, 230L)!!.concentration()!!, 0.001)
        assertEquals(testosterone, latestHrtMeasurement(samples, HrtChannel.Testosterone, 230L))
        assertNull(latestHrtMeasurement(samples, HrtChannel.Estradiol, 50L))
    }

    @Test fun chartAxisCoversBothModelAndLabPeaksAtReadableIntervals() {
        assertEquals(listOf(0.0, 50.0, 100.0, 150.0, 200.0), hrtConcentrationTicks(152.0))
        for (peak in listOf(0.004, 4.6, 734.0, 3500.0, Double.MAX_VALUE)) {
            val marks = hrtConcentrationTicks(peak)
            assertEquals(0.0, marks.first(), 0.0)
            assertTrue(marks.last() >= peak)
            assertTrue(marks.zipWithNext().all { (a, b) -> a < b && b.isFinite() })
        }
    }
    private val time = Instant.parse("2026-11-01T08:00:00Z").toEpochMilli()
    private val e2 = HrtDose("Estradiol valerate", AdministrationRoute.INTRAMUSCULAR, 1.0, "mg", time)

    @Test fun modelSuperposesDosesAndKeepsHormoneChannelsSeparate() {
        val later = time + 3 * HRT_DAY_MS
        val one = HrtModel(listOf(e2), 70.0, HrtParameters())
        val two = HrtModel(listOf(e2, e2), 70.0, HrtParameters())
        assertNull(one.concentration(time - 1, HrtChannel.Estradiol))
        assertNull(one.concentration(later, HrtChannel.Testosterone))
        val level = requireNotNull(one.concentration(later, HrtChannel.Estradiol))
        assertTrue(level > 0.0)
        assertEquals(level * 2.0, two.concentration(later, HrtChannel.Estradiol)!!, 1e-8)
        val listedOnly = e2.copy(name = "Spironolactone", route = AdministrationRoute.ORAL)
        assertEquals(0, HrtModel(listOf(listedOnly), 70.0, HrtParameters()).modeledCount)
    }

    @Test fun ambiguousInjectionsDoNotProduceSerumValues() {
        val generic = e2.copy(name = "Estradiol", amount = 12.5)
        for (dose in listOf(generic, e2.copy(route = AdministrationRoute.SUBCUTANEOUS), e2.copy(units = "mL"))) {
            assertTrue(dose.isValid)
            val model = HrtModel(listOf(dose), 70.0, HrtParameters())
            assertNull(model.concentration(time + HRT_DAY_MS, HrtChannel.Estradiol))
        }
    }

    @Test fun onlyConfirmedRecentEstradiolInjectionsOpenTheProjectionByDefault() {
        val legacy = e2.copy(name = "Estradiol")
        assertTrue(canIdentifyHrtInjection(legacy.name, legacy.route))
        assertFalse(canIdentifyHrtInjection(legacy.name, AdministrationRoute.SUBCUTANEOUS))
        assertFalse(legacy.isRecentEstradiolInjection(time))
        assertTrue(e2.isRecentEstradiolInjection(time))
        assertTrue(e2.copy(units = "µg").isRecentEstradiolInjection(time))
        assertFalse(e2.copy(units = "mL").isRecentEstradiolInjection(time))
        assertFalse(e2.isRecentEstradiolInjection(time - 1))
        assertFalse(e2.isRecentEstradiolInjection(time + HRT_DAY_MS + 1))
    }

    @Test fun namedEstersMatchAnIndependentEvaluationOfThePublishedEquations() {
        val examples = listOf(Triple("Estradiol valerate", 54, 341.3665437),
            Triple("Estradiol cypionate", 92, 230.9111626), Triple("Estradiol benzoate", 25, 1316.8424174))
        for ((name, hour, expected) in examples) {
            for ((value, unit) in listOf(5.0 to "mg", 5000.0 to "µg", 0.005 to "g")) {
                val model = HrtModel(listOf(e2.copy(name = name, amount = value, units = unit)), 70.0, HrtParameters())
                assertEquals(expected, model.concentration(time + hour * 3_600_000L, HrtChannel.Estradiol)!!, 0.0001)
            }
        }
    }

    @Test fun routeAndChannelUnitsMatchIndependentCalculationsAt24Hours() {
        fun level(name: String, route: AdministrationRoute, channel: HrtChannel): Double =
            HrtModel(listOf(e2.copy(name = name, route = route)), 70.0, HrtParameters())
                .concentration(time + HRT_DAY_MS, channel)!!
        assertEquals(5.730803036, level("Testosterone cypionate", AdministrationRoute.INTRAMUSCULAR, HrtChannel.Testosterone), 1e-7)
        assertEquals(3.166260026, level("Testosterone cypionate", AdministrationRoute.SUBCUTANEOUS, HrtChannel.Testosterone), 1e-7)
        assertEquals(0.479988728, level("Cyproterone acetate", AdministrationRoute.ORAL, HrtChannel.Cyproterone), 1e-7)
        assertEquals(11.100790104, level("Estradiol", AdministrationRoute.TRANSDERMAL, HrtChannel.Estradiol), 1e-7)
        assertEquals(4.780762979, level("Testosterone", AdministrationRoute.TRANSDERMAL, HrtChannel.Testosterone), 1e-7)
        assertEquals(28.842, HrtLab("t", HrtChannel.Testosterone, 1.0, "nmol/L", time).concentration()!!, 1e-8)
    }

    @Test fun volumeRequiresPositiveFiniteInputsAndConvertsToMassOnlyOnce() {
        assertEquals(5.0, injectionMassMg(.25, 20.0)!!, 1e-12)
        for (invalid in listOf(null, 0.0, -1.0, Double.POSITIVE_INFINITY, Double.NaN)) {
            assertNull(injectionMassMg(.25, invalid))
            assertNull(injectionMassMg(invalid, 20.0))
        }
        assertNull(injectionMassMg(Double.MAX_VALUE, Double.MAX_VALUE))
    }

    @Test fun patchReleaseStopsAtRemoval() {
        val patch = HrtDose("Estradiol", AdministrationRoute.TRANSDERMAL, 50.0, "µg/day", time, time + HRT_DAY_MS)
        val model = HrtModel(listOf(patch), 70.0, HrtParameters())
        val peak = model.concentration(time + HRT_DAY_MS, HrtChannel.Estradiol)!!
        assertEquals(36.293072107, peak, 1e-7)
        assertTrue(model.concentration(time + 2 * HRT_DAY_MS, HrtChannel.Estradiol)!! < peak)
        assertEquals(0, HrtModel(listOf(patch.copy(end = null)), 70.0, HrtParameters()).modeledCount)
    }

    @Test fun labsAndCalibrationAreSeparateFromModeledConcentration() {
        val unitTest = HrtLab("a", HrtChannel.Estradiol, 367.1, "pmol/L", time)
        assertEquals(367.1 * 0.27238, unitTest.concentration()!!, 1e-8)
        val model = HrtModel(listOf(e2), 70.0, HrtParameters())
        val testTimes = listOf(time + HRT_DAY_MS, time + 3 * HRT_DAY_MS)
        val labs = testTimes.mapIndexed { i, t ->
            HrtLab("test-$i", HrtChannel.Estradiol, model.concentration(t, HrtChannel.Estradiol)!! * 1.5, "pg/mL", t)
        }
        assertNull(hrtCalibration(model, labs.take(1)))
        assertNull(hrtCalibration(model, listOf(labs[0], labs[0].copy(id = "copy"))))
        assertEquals(1.5, hrtCalibration(model, labs)!!, 1e-8)
    }

    @Test fun recurringPlanUsesLocalClockAndActualRecords() {
        val zone = ZoneId.of("America/New_York")
        val day = LocalDate.of(2026, 10, 31)
        val plan = HrtPlan("synthetic", e2.name, e2.route, e2.amount, day.toEpochDay(), 2, listOf(510, 1230))
        val first = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val slots = plan.occurrences(first, first + 4 * HRT_DAY_MS, zone)
        assertEquals(listOf("08:30", "20:30", "08:30", "20:30"), slots.map {
            Instant.ofEpochMilli(it).atZone(zone).toLocalTime().toString()
        })
        assertTrue(hasHrtPlanDose(plan, slots[0], listOf(plan.dose(slots[0]))))
        assertFalse(hasHrtPlanDose(plan, slots[0], listOf(plan.dose(slots[0]).copy(amount = 2.0))))
        assertTrue(hasHrtPlanDose(plan, slots[0], listOf(plan.dose(slots[0]).copy(amount = 1000.0, units = "µg"))))
        assertFalse(hasHrtPlanDose(plan, slots[1], listOf(plan.dose(slots[0]))))
        assertEquals(listOf(480, 1200), parseHrtSlots("20:00, 08:00, 08:00"))
    }

    @Test fun localStateAndStockRoundTrip() {
        val stock = HrtStock("stock", e2.name, 10.0, time, 1.0)
        val state = HrtState(weightKg = 68.0, stock = listOf(stock))
        assertEquals(state, HrtState.read(HrtState.write(state)))
        assertEquals(8.0, remainingHrtStock(stock,
            listOf(e2.copy(amount = 2.0), e2.copy(time = time - 1), e2.copy(time = time + 60_000)), time), 1e-8)
    }

    @Test fun websiteImportPairsPatchEventsAndReadsBothModes() {
        val data = readHrtWebsiteImport("""
          {"weight":70,"modes":{"transfem":{"events":[
             {"route":"injection","ester":"EV","timeH":490000,"doseMG":1.0},
             {"route":"patchApply","ester":"E2","timeH":490000,"doseMG":0,"extras":{"releaseRateUGPerDay":50}},
             {"route":"patchRemove","ester":"E2","timeH":490048,"doseMG":0},
             {"route":"nasal","ester":"EV","timeH":490000,"doseMG":0.1}
          ],"labResults":[{"timeH":490010,"unit":"pmol/l","concValue":100}]},
          "transmasc":{"events":[{"route":"injection","ester":"TC","timeH":490000,"doseMG":1.0}]}}}
        """.trimIndent(), setOf(e2.name, "Estradiol", "Testosterone cypionate"))
        assertEquals(3, data.doses.size)
        assertEquals(1, data.labs.size)
        assertEquals(1, data.skipped)
        val patch = data.doses.first { it.patchRate }
        assertEquals(2 * HRT_DAY_MS, patch.end!! - patch.time)
    }

    @Test fun hrtUsesExistingJournalOwnerEntriesAndHasItsOwnBottomTab() {
        val record = Ingestion(substanceName = e2.name, time = Instant.ofEpochMilli(time), administrationRoute = e2.route,
            dose = e2.amount, units = "mg", isDoseAnEstimate = false, estimatedDoseStandardDeviation = null,
            experienceId = 1, notes = null, stomachFullness = null, consumerName = null, customUnitId = null)
        val native = listOf(record, record.copy(consumerName = "other"), record.copy(substanceName = "unrelated"))
        val linked = hrtJournalEntries(native.map { IngestionWithCompanionAndCustomUnit(it, null, null) }, setOf(e2.name))
        assertEquals(listOf(e2), linked.map { it.dose })
        assertEquals(6, TopLevelDestinations.all.size)
        assertEquals(HrtTrackerRoute, TopLevelDestinations.forLabelKey("hrt_tab").startRoute)
    }
}
