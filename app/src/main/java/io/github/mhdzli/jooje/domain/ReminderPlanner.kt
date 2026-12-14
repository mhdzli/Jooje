package io.github.mhdzli.jooje.domain

object ReminderPlanner {
    /** Choices offered in settings, in minutes (2 h to 4 h). */
    val INTERVALS = listOf(120, 150, 180, 210, 240)
    const val DEFAULT_INTERVAL = 180

    /**
     * When the next feeding reminder should fire: the last feed's start plus
     * the interval. Returns null when there is no feed yet or the time has
     * already passed (a reminder for a feed long ago would only be noise).
     */
    fun nextReminder(lastFeedStart: Long?, intervalMinutes: Int, now: Long): Long? {
        if (lastFeedStart == null) return null
        val at = lastFeedStart + intervalMinutes * 60_000L
        return at.takeIf { it > now }
    }
}
