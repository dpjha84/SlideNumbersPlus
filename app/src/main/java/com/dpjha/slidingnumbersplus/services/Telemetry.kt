package com.dpjha.slidingnumbersplus.services

import android.content.Context
import android.os.Bundle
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
        analytics?.logEvent(name, Bundle().apply(params))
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

    fun levelStart(level: Int, city: String) = log(FirebaseAnalytics.Event.LEVEL_START) {
        putString(FirebaseAnalytics.Param.LEVEL_NAME, "level_$level")
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
        putString("city", city)
    }

    fun levelEnd(level: Int, stars: Int, moves: Int, assisted: Boolean) = log(FirebaseAnalytics.Event.LEVEL_END) {
        putString(FirebaseAnalytics.Param.LEVEL_NAME, "level_$level")
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
        putString(FirebaseAnalytics.Param.SUCCESS, "true")
        putLong("stars", stars.toLong())
        putLong("moves", moves.toLong())
        putLong("assisted", if (assisted) 1 else 0)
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

    fun dailyEnd(stars: Int, moves: Int, streak: Int) = log("daily_complete") {
        putLong("stars", stars.toLong())
        putLong("moves", moves.toLong())
        putLong("streak", streak.toLong())
    }

    /** A hint, undo or free-move pack spent on a board. */
    fun boosterUsed(kind: String, level: Int) = log("booster_used") {
        putString("booster", kind)
        putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
    }

    fun purchase(item: String, coins: Int) = log(FirebaseAnalytics.Event.SPEND_VIRTUAL_CURRENCY) {
        putString(FirebaseAnalytics.Param.ITEM_NAME, item)
        putString(FirebaseAnalytics.Param.VIRTUAL_CURRENCY_NAME, "coins")
        putLong(FirebaseAnalytics.Param.VALUE, coins.toLong())
    }
}
