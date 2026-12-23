package com.dpjha.slidingnumbersplus.game

import java.util.Calendar
import java.util.TimeZone

/** When to remind a player of the daily puzzle, and what to say. */
object ReminderPlan {
    /** Local hour of the reminder. */
    const val HOUR = 19

    /** A phone asleep may run us late; after this many hours the reminder waits for the next evening. */
    private const val LATE_HOURS = 3

    /** Reminders in a row without the game being opened, after which we stay quiet until it is. */
    const val MAX_IGNORED = 7

    /** The offer comes once, when the player has had some fun already. */
    fun offers(asked: Boolean, level: Int, daily: Boolean): Boolean = !asked && (daily || level >= 3)

    fun nextAt(now: Long, zone: TimeZone): Long {
        val at = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (at.timeInMillis <= now) at.add(Calendar.DAY_OF_MONTH, 1)
        return at.timeInMillis
    }

    fun onTime(now: Long, zone: TimeZone): Boolean {
        val hour = Calendar.getInstance(zone).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return hour in HOUR until HOUR + LATE_HOURS
    }

    /** Title and text, or null when today's puzzle is already solved. */
    fun words(player: Player, today: Long): Pair<String, String>? {
        if (Rules.dailyDone(player, today)) return null
        val spec = Levels.daily(today)
        val streak = Rules.liveStreak(player, today)
        val title = if (streak > 0) "Keep your $streak day streak going" else "The daily puzzle is ready"
        return title to "Today's puzzle is in ${spec.city}, on a ${spec.shape.cols} × ${spec.shape.rows} board. Solve it for ${Rules.dailyCoins(streak)} coins."
    }
}
