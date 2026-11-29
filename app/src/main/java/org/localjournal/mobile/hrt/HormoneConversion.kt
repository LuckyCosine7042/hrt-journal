package org.localjournal.mobile.hrt

internal data class HormoneUnit(val label: String, val scale: Double)

internal enum class LabHormone(val label: String, val molarMass: Double? = null) {
    Estradiol("E2", 272.38), Testosterone("T", 288.42), Prolactin("PRL"),
    Progesterone("P4", 314.46), Fsh("FSH"), Lh("LH");

    // Scales normalize to ng/L, or mIU/L for hormones reported by activity.
    val units: List<HormoneUnit>
        get() = when (this) {
            Prolactin -> listOf(HormoneUnit("ng/mL", 1_000.0), HormoneUnit("mIU/L", 1_000.0 / 21.2),
                HormoneUnit("µg/L", 1_000.0), HormoneUnit("IU/L", 1_000_000.0 / 21.2),
                HormoneUnit("µIU/mL", 1_000.0 / 21.2))
            Fsh, Lh -> listOf(HormoneUnit("IU/L", 1_000.0), HormoneUnit("mIU/mL", 1_000.0),
                HormoneUnit("mIU/L", 1.0), HormoneUnit("µIU/mL", 1.0))
            else -> {
                val mass = requireNotNull(molarMass)
                val massUnits = listOf(HormoneUnit("pg/mL", 1.0), HormoneUnit("ng/dL", 10.0),
                    HormoneUnit("ng/mL", 1_000.0), HormoneUnit("µg/L", 1_000.0),
                    HormoneUnit("ng/L", 1.0), HormoneUnit("pg/dL", 0.01))
                val molarUnits = listOf(HormoneUnit("pmol/L", mass / 1_000), HormoneUnit("nmol/L", mass),
                    HormoneUnit("pmol/mL", mass), HormoneUnit("nmol/dL", 10 * mass))
                val preferred = when (this) {
                    Testosterone -> listOf("ng/dL", "nmol/L")
                    Progesterone -> listOf("ng/mL", "nmol/L")
                    else -> listOf("pg/mL", "pmol/L")
                }
                val all = massUnits + molarUnits
                preferred.map { label -> all.first { it.label == label } } + all.filterNot { it.label in preferred }
            }
        }
}

internal fun convertHormone(value: Double, from: HormoneUnit, to: HormoneUnit): Double? {
    if (!value.isFinite() || value < 0) return null
    return (value * (from.scale / to.scale)).takeIf { it.isFinite() }
}