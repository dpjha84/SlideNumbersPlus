package com.dpjha.slidingnumbersplus.services

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.dpjha.slidingnumbersplus.MainActivity
import com.dpjha.slidingnumbersplus.R
import com.dpjha.slidingnumbersplus.data.GameStore
import com.dpjha.slidingnumbersplus.game.ReminderPlan
import com.dpjha.slidingnumbersplus.ui.today
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** One notification an evening about an unsolved daily puzzle, only for players who asked for it. */
object Reminder {
    const val EXTRA_DAILY = "open_daily"
    private const val FILE = "reminder"
    private const val ON = "on"
    private const val ASKED = "asked"
    private const val IGNORED = "ignored"
    private const val WORK = "daily_reminder"
    private const val CHANNEL = "daily"
    private const val ID = 1

    /** True while the game is on screen; nobody needs reminding then. */
    @Volatile
    var appOpen = false

    // kept apart from the save: it belongs to this phone and must not travel through cloud sync
    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun on(context: Context): Boolean = prefs(context).getBoolean(ON, false) && allowed(context)

    fun asked(context: Context): Boolean = prefs(context).getBoolean(ASKED, false)

    fun set(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(ASKED, true).putBoolean(ON, on).putInt(IGNORED, 0).apply()
        if (on) schedule(context, ExistingWorkPolicy.REPLACE) else WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    /** The game came to the front: the count of ignored reminders starts over. */
    fun gameOpened(context: Context) {
        appOpen = true
        if (!on(context)) return
        prefs(context).edit().putInt(IGNORED, 0).apply()
        NotificationManagerCompat.from(context).cancel(ID)
        schedule(context, ExistingWorkPolicy.REPLACE)
    }

    private fun schedule(context: Context, policy: ExistingWorkPolicy) {
        val now = System.currentTimeMillis()
        val wait = ReminderPlan.nextAt(now, TimeZone.getDefault()) - now
        val work = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(wait, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, work)
    }

    /** Called by the worker each evening. */
    fun evening(context: Context) {
        if (!on(context)) return
        val ignored = prefs(context).getInt(IGNORED, 0)
        if (ignored >= ReminderPlan.MAX_IGNORED) return
        if (!appOpen && ReminderPlan.onTime(System.currentTimeMillis(), TimeZone.getDefault())) {
            ReminderPlan.words(GameStore(context).load(), today())?.let { (title, text) ->
                show(context, title, text)
                prefs(context).edit().putInt(IGNORED, ignored + 1).apply()
                Telemetry.reminderSent(ignored + 1)
            }
        }
        // not REPLACE: that would cancel the very worker that is running this
        schedule(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    @SuppressLint("MissingPermission") // on() has just checked that notifications are allowed
    private fun show(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "Daily puzzle", NotificationManager.IMPORTANCE_DEFAULT)
            channel.description = "One reminder an evening while the daily puzzle is unsolved"
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val open = Intent(context, MainActivity::class.java).putExtra(EXTRA_DAILY, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF3A1C66.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID, note)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        Reminder.evening(applicationContext)
        return Result.success()
    }
}
