package com.antos.netswitch.lite

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService

class Shortcut : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = "com.android.settings"
        val phone = "com.android.phone"
        val screens = listOf(
            Intent().setClassName(phone, "com.android.phone.settings.RadioInfo"),
            Intent().setClassName(settings, "com.android.settings.RadioInfo"),
            Intent("android.settings.TESTING_SETTINGS").setPackage(settings),
            Intent().setClassName(settings, "com.android.settings.Settings\$TestingSettingsActivity"),
            Intent().setClassName(settings, "com.android.settings.TestingSettings")
        )
        if (screens.any(::launchSystemScreen)) {
            finish()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Phone information is unavailable")
            .setMessage("Open the Phone app and type *#*#4636#*#*. Choose Phone information → Phone 0 → Set preferred network type. Choose NR only for 5G or NR/LTE for both 4G and 5G.")
            .setPositiveButton("Mobile settings") { _, _ ->
                launchSystemScreen(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).setPackage(settings))
            }
            .setNegativeButton("Close", null)
            .setOnDismissListener { finish() }
            .show()
    }

    private fun launchSystemScreen(intent: Intent): Boolean {
        val info = intent.resolveActivityInfo(packageManager, 0) ?: return false
        if (!info.exported || info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0) return false
        return try {
            startActivity(intent)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: android.content.ActivityNotFoundException) {
            false
        }
    }
}

class NetworkTile : TileService() {
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val shortcut = Intent(this, Shortcut::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, shortcut, PendingIntent.FLAG_IMMUTABLE))
            } else {
                startActivityAndCollapse(shortcut)
            }
        }
    }
}
