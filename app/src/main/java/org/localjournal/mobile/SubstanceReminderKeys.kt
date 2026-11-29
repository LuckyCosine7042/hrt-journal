package org.localjournal.mobile

// Keep the keys used by existing plans and their encrypted backups.
private val legacyNames = mapOf(
    "sertraline" to "Sertraline", "escitalopram" to "Escitalopram", "fluoxetine" to "Fluoxetine",
    "duloxetine" to "Duloxetine", "venlafaxine" to "Venlafaxine", "bupropion" to "Bupropion",
    "mirtazapine" to "Mirtazapine", "ev" to "Estradiol valerate", "prog" to "Progesterone",
    "tc" to "Testosterone cypionate", "spiro" to "Spironolactone",
)
private val legacyKeys = legacyNames.entries.associate { (key, name) -> name to key }

internal fun substanceReminderKey(name: String): String = legacyKeys[name] ?: "substance:$name"
internal fun customReminderKey(id: Int, name: String): String = "custom:$id:$name"
internal fun reminderIsCustom(key: String): Boolean = key.startsWith("custom:")
internal fun reminderDisplayName(key: String): String = when {
    reminderIsCustom(key) -> key.split(':', limit = 3).getOrNull(2) ?: key
    key.startsWith("substance:") -> key.removePrefix("substance:")
    else -> legacyNames[key] ?: key
}
