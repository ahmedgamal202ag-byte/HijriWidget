package com.sanabel.hijriwidget

import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast

/**
 * Opens the app behind a tap on the widget: the alarms, the calendar or the weather.
 * It looks for the app at the moment of the tap, then closes, so it works with the phone's own apps.
 */
class TapActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ok = when (intent.getStringExtra("what")) {
            "alarm" -> open(Intent(AlarmClock.ACTION_SHOW_ALARMS)) ||
                launch("com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock")
            "calendar" -> open(Intent(Intent.ACTION_VIEW, ContentUris.appendId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time"), System.currentTimeMillis()).build())) ||
                launch("com.samsung.android.calendar", "com.google.android.calendar", "com.android.calendar") ||
                open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))
            "weather" -> launch("com.sec.android.daemonapp", "com.google.android.apps.weather", "com.miui.weather2", "com.huawei.android.totemweather", "com.oppo.weather", "com.coloros.weather2") ||
                open(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode("الطقس " + Cfg(this).cityObj.name))))
            "remind" -> open(Intent(this, MainActivity::class.java).putExtra("tab", "remind"))
            else -> open(Intent(this, MainActivity::class.java))
        }
        if (!ok) Toast.makeText(this, "مش لاقي برنامج يفتح ده", Toast.LENGTH_SHORT).show()
        finish()
        overridePendingTransition(0, 0)
    }

    private fun open(i: Intent): Boolean = try {
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) { false }

    private fun launch(vararg packages: String): Boolean {
        for (p in packages) {
            val i = packageManager.getLaunchIntentForPackage(p) ?: continue
            if (open(i)) return true
        }
        return false
    }
}
