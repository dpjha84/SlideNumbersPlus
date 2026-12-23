package com.dpjha.slidingnumbersplus.services

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * Phones used for testing must not count as players, so they send no analytics.
 * Most are recognised on their own; tapping the version line in Settings seven times marks any other.
 */
object TestDevice {
    private const val FILE = "device"
    private const val MARKED = "test_device"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun marked(context: Context): Boolean = prefs(context).getBoolean(MARKED, false)

    fun mark(context: Context, on: Boolean) = prefs(context).edit().putBoolean(MARKED, on).apply()

    /** Why this device is left out of the data, or null for a player's phone. */
    fun reason(context: Context): String? = when {
        marked(context) -> "marked by hand"
        emulator() -> "emulator"
        global(context, "firebase.test.lab", system = true) == "true" -> "test lab"
        global(context, Settings.Global.ADB_ENABLED) == "1" -> "USB debugging is on"
        installer(context) != "com.android.vending" -> "not installed from Google Play"
        else -> null
    }

    private fun global(context: Context, name: String, system: Boolean = false): String? = runCatching {
        if (system) Settings.System.getString(context.contentResolver, name) else Settings.Global.getString(context.contentResolver, name)
    }.getOrNull()

    private fun emulator(): Boolean =
        Build.HARDWARE in setOf("goldfish", "ranchu") || Build.FINGERPRINT.startsWith("generic") || Build.PRODUCT.startsWith("sdk_")

    @Suppress("DEPRECATION")
    private fun installer(context: Context): String? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(context.packageName).installingPackageName
        else pm.getInstallerPackageName(context.packageName)
    }.getOrNull()
}
