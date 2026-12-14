package io.github.mhdzli.jooje.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderPlannerTest {
    private val hour = 3_600_000L

    @Test
    fun remindsIntervalAfterFeedStart() {
        assertEquals(10 * hour + 3 * hour, ReminderPlanner.nextReminder(10 * hour, 180, now = 11 * hour))
        assertEquals(10 * hour + 150 * 60_000L, ReminderPlanner.nextReminder(10 * hour, 150, now = 10 * hour))
    }

    @Test
    fun noReminderWithoutFeedOrWhenOverdue() {
        assertNull(ReminderPlanner.nextReminder(null, 180, now = 0))
        assertNull(ReminderPlanner.nextReminder(10 * hour, 120, now = 12 * hour))
        assertNull(ReminderPlanner.nextReminder(10 * hour, 120, now = 13 * hour))
    }

    @Test
    fun intervalsAreTwoToFourHours() {
        assertEquals(120, ReminderPlanner.INTERVALS.first())
        assertEquals(240, ReminderPlanner.INTERVALS.last())
    }
}
