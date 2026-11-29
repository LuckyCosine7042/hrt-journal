package org.localjournal.mobile

import org.junit.Assert.*
import org.junit.Test

class SubstanceReminderKeysTest {
    @Test fun reminderKeysPreserveOldPlansAndSeparateCustomItems() {
        assertEquals("sertraline", substanceReminderKey("Sertraline"))
        assertEquals("ev", substanceReminderKey("Estradiol valerate"))
        assertEquals("Estradiol valerate", reminderDisplayName("ev"))
        assertEquals("Caffeine", reminderDisplayName(substanceReminderKey("Caffeine")))
        assertNotEquals(substanceReminderKey("Caffeine"), customReminderKey(14, "Caffeine"))
        assertEquals("Mix: home", reminderDisplayName(customReminderKey(14, "Mix: home")))
    }
}
