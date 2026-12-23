package com.dpjha.slidingnumbersplus.services

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.dpjha.slidingnumbersplus.BuildConfig
import com.dpjha.slidingnumbersplus.game.Player
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Firebase Analytics events and Crashlytics context. Does nothing when the build had no
 * google-services.json (Firebase never starts), so every call here is safe to make.
 * Events carry game facts only: no names, no ids of our own.
 */
object Telemetry {
    private var analytics: FirebaseAnalytics? = null
    private var crashlytics: FirebaseCrashlytics? = null

    fun start(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        analytics = runCatching { FirebaseAnalytics.getInstance(context) }.getOrNull()
        crashlytics = runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()
        applyTestDevice(context)
    }

    /** The manifest starts analytics switched off, so a test device never sends even its first open. */
    fun applyTestDevice(context: Context) {
        analytics?.setAnalyticsCollectionEnabled(TestDevice.reason(context) == null)
    }

    private fun log(name: String, params: Bundle.() -> Unit = {}) {
        val bundle = Bundle().apply(params)
        // test devices send nothing, so debug builds print each event instead: adb logcat -s Telemetry
        if (BuildConfig.DEBUG) Log.d("Telemetry", "$name $bundle")
        analytics?.logEvent(name, bundle)
    }

    /** A failure worth knowing about that did not crash the app; shows in Crashlytics as non-fatal. */
    fun problem(what: String, error: Throwable) {
        crashlytics?.log(what)
        crashlytics?.recordException(error)
    }

    /** Crash reports then say which board the player was on. */
    fun onBoard(level: Int, daily: Boolean) {
        crashlytics?.setCustomKey("level", level)
        crashlytics?.setCustomKey("daily", daily)
    }

    /** The whole app is one activity, so each page of it is reported by hand. */
    fun screen(name: String) = log(FirebaseAnalytics.Event.SCREEN_VIEW) {
        putString(FirebaseAnalytics.Param.SCREEN_NAME, name)
        putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
    }

    /** How far this player has come, to split any report by progress. */
    fun progress(player: Player, streak: Int) {
        analytics?.setUserProperty("level_reached", player.reached.toString())
        analytics?.setUserProperty("daily_streak", streak.toString())
        analytics?.setUserProperty("daily_wins", player.stats.dailyWins.toString())
    }

    /** [resumed] marks a half-played board that was picked up again. */
    fun levelStart(level: Int, city: String, resumed: Boolean) = log(FirebaseAnalytics.Event.LEVEL_START) {
        putString(FirebaseAnalytics.Param.LEVEL_NAME, "level_$level")
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
        putString("city", city)
        putLong("resumed", if (resumed) 1 else 0)
    }

    /** [first] is false when the level had been cleared before. */
    fun levelEnd(level: Int, stars: Int, moves: Int, assisted: Boolean, first: Boolean) = log(FirebaseAnalytics.Event.LEVEL_END) {
        putString(FirebaseAnalytics.Param.LEVEL_NAME, "level_$level")
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
        putString(FirebaseAnalytics.Param.SUCCESS, "true")
        putLong("stars", stars.toLong())
        putLong("moves", moves.toLong())
        putLong("assisted", if (assisted) 1 else 0)
        putLong("first_clear", if (first) 1 else 0)
    }

    /** Level 1 with the guide pointing at each tile. */
    fun guideStart() = log(FirebaseAnalytics.Event.TUTORIAL_BEGIN)

    fun guideEnd() = log(FirebaseAnalytics.Event.TUTORIAL_COMPLETE)

    /**
     * An unfinished board was left. [how] is home, restart or left_app; level 0 is the daily puzzle.
     * [placed] is how many tiles were already in their final place.
     */
    fun levelQuit(level: Int, how: String, moves: Int, placed: Int) = log("level_quit") {
        putString(FirebaseAnalytics.Param.LEVEL_NAME, if (level == 0) "daily" else "level_$level")
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
        putString("how", how)
        putLong("moves", moves.toLong())
        putLong("placed", placed.toLong())
    }

    fun dailyStart() = log("daily_start")

    /** [first] is false when today's puzzle was already solved and this was a replay. */
    fun dailyEnd(stars: Int, moves: Int, streak: Int, first: Boolean) = log("daily_complete") {
        putLong("stars", stars.toLong())
        putLong("moves", moves.toLong())
        putLong("streak", streak.toLong())
        putLong("first_clear", if (first) 1 else 0)
    }

    /** A chest opened by reaching a [streak] of 3, 7, 14 or 30 days. */
    fun streakChest(streak: Int) = log("streak_chest") { putLong("streak", streak.toLong()) }

    /** A hint, undo or free-move pack spent on a board. */
    fun boosterUsed(kind: String, level: Int) = log("booster_used") {
        putString("booster", kind)
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
    }

    /** The player asked for a booster and had none left. */
    fun boosterEmpty(kind: String) = log("booster_empty") { putString("booster", kind) }

    /** An empty booster was filled up; [source] is ad, or free while ads are paused. */
    fun boosterRefill(kind: String, source: String) = log("booster_refill") {
        putString("booster", kind)
        putString("source", source)
    }

    fun purchase(item: String, amount: Int, currency: String = "coins") = log(FirebaseAnalytics.Event.SPEND_VIRTUAL_CURRENCY) {
        putString(FirebaseAnalytics.Param.ITEM_NAME, item)
        putString(FirebaseAnalytics.Param.VIRTUAL_CURRENCY_NAME, currency)
        putLong(FirebaseAnalytics.Param.VALUE, amount.toLong())
    }

    fun rewardClaimed(id: String) = log("reward_claimed") { putString(FirebaseAnalytics.Param.ACHIEVEMENT_ID, id) }

    fun themeSelected(id: String) = log("theme_selected") { putString("theme", id) }

    /** [answer] is yes, no or blocked (Android refused); [source] is offer or settings. */
    fun reminderChoice(answer: String, source: String) = log("reminder_choice") {
        putString("answer", answer)
        putString("source", source)
    }

    /** [inRow] counts reminders since the game was last opened. */
    fun reminderSent(inRow: Int) = log("reminder_sent") { putLong("in_row", inRow.toLong()) }

    fun reminderOpened() = log("reminder_opened")

    /** A tap on share, rate or follow; what happens outside the app is not known. */
    fun tapped(what: String) = log("promo_tap") { putString("target", what) }
}
