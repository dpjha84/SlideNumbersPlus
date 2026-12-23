package com.dpjha.slidingnumbersplus.game

import java.util.Calendar
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReminderPlanTest {
    private val india = TimeZone.getTimeZone("Asia/Kolkata")

    private fun at(zone: TimeZone, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month, day, hour, minute) }.timeInMillis

    @Test
    fun `comes this evening, or tomorrow once the hour has passed`() {
        val evening = at(india, Calendar.DECEMBER, 24, 19)
        assertEquals(evening, ReminderPlan.nextAt(at(india, Calendar.DECEMBER, 24, 9), india))
        assertEquals(at(india, Calendar.DECEMBER, 25, 19), ReminderPlan.nextAt(evening, india))
        assertEquals(at(india, Calendar.DECEMBER, 25, 19), ReminderPlan.nextAt(at(india, Calendar.DECEMBER, 24, 23), india))
    }

    @Test
    fun `stays at the same local hour when the clocks change`() {
        val york = TimeZone.getTimeZone("America/New_York")
        assertEquals(at(york, Calendar.MARCH, 8, 19), ReminderPlan.nextAt(at(york, Calendar.MARCH, 7, 20), york))
    }

    @Test
    fun `never goes out at night`() {
        assertTrue(ReminderPlan.onTime(at(india, Calendar.DECEMBER, 24, 19), india))
        assertTrue(ReminderPlan.onTime(at(india, Calendar.DECEMBER, 24, 21, 59), india))
        assertFalse(ReminderPlan.onTime(at(india, Calendar.DECEMBER, 24, 22), india))
        assertFalse(ReminderPlan.onTime(at(india, Calendar.DECEMBER, 25, 2), india))
    }

    @Test
    fun `is silent once today's puzzle is solved`() {
        assertNull(ReminderPlan.words(Player(lastDaily = 20_000, streak = 1), 20_000))
        assertNotNull(ReminderPlan.words(Player(lastDaily = 19_999, streak = 1), 20_000))
    }

    @Test
    fun `mentions a streak only while it is alive`() {
        assertEquals("Keep your 4 day streak going", ReminderPlan.words(Player(lastDaily = 19_999, streak = 4), 20_000)!!.first)
        assertEquals("The daily puzzle is ready", ReminderPlan.words(Player(lastDaily = 19_990, streak = 4), 20_000)!!.first)
        assertEquals("The daily puzzle is ready", ReminderPlan.words(Player(), 20_000)!!.first)
    }

    @Test
    fun `offers once, after level 3 or a daily puzzle`() {
        assertFalse(ReminderPlan.offers(asked = false, level = 2, daily = false))
        assertTrue(ReminderPlan.offers(asked = false, level = 3, daily = false))
        assertTrue(ReminderPlan.offers(asked = false, level = 1, daily = true))
        assertFalse(ReminderPlan.offers(asked = true, level = 9, daily = true))
    }
}
