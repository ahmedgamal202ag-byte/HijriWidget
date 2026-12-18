package com.sanabel.hijriwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import kotlin.concurrent.thread

class HijriWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.sanabel.hijriwidget.REFRESH"
        const val ACTION_TICK = "com.sanabel.hijriwidget.TICK"

        /** Draws every placed widget from what is saved, then sets the next redraw. */
        fun renderAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HijriWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(context, System.currentTimeMillis())
            ids.forEach { manager.updateAppWidget(it, views) }
            scheduleNext(context)
        }

        /** Gets what is missing or old from the web, then redraws. Runs off the main thread. */
        fun fetch(context: Context, force: Boolean) {
            val store = Store(context)
            val now = System.currentTimeMillis()
            val today = todayIn(now)
            try {
                val known = store.days
                if (force || known.none { it.epochDay == today.toEpochDay() + 1 }) {
                    val next = today.plusMonths(1)
                    val days = (Net.month(today.year, today.monthValue) + Net.month(next.year, next.monthValue))
                        .filter { it.epochDay >= today.toEpochDay() - 1 }.distinctBy { it.epochDay }.sortedBy { it.epochDay }
                    if (days.isNotEmpty()) store.days = days
                }
            } catch (e: Exception) { /* keep what we have */ }
            try {
                val cur = store.days.firstOrNull { it.epochDay == today.toEpochDay() }?.hijri ?: hijriOffline(today)
                val hy = if (cur[1] > 9) cur[2] + 1 else cur[2]
                if (cur[1] != 9 && (store.ramadanYear != hy || store.ramadanDay <= today.toEpochDay())) {
                    store.ramadanDay = Net.ramadanStart(hy)
                    store.ramadanYear = hy
                }
            } catch (e: Exception) { /* the phone's own calendar stands in */ }
            try {
                val w = store.weather
                if (force || w == null || now - w.at > 50 * 60 * 1000) store.weather = Net.weather()
            } catch (e: Exception) { /* keep the last weather */ }
            renderAll(context)
        }

        private fun pending(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(context, action.hashCode(), Intent(context, HijriWidget::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        /** Wakes the widget at the next prayer, at midnight, or within an hour, whichever comes first. */
        private fun scheduleNext(context: Context) {
            val now = System.currentTimeMillis()
            val today = todayIn(now)
            val store = Store(context)
            val prayers = store.days.filter { it.epochDay in today.toEpochDay()..today.toEpochDay() + 1 }
                .flatMap { d -> d.times.map { momentOf(d.epochDay, it) } }.filter { it > now }
            val midnight = today.plusDays(1).atStartOfDay(Place.ZONE).toInstant().toEpochMilli() + 1000
            val at = (prayers + midnight + (now + 60 * 60 * 1000)).min()
            val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarms.setAndAllowWhileIdle(AlarmManager.RTC, at, pending(context, ACTION_TICK))
        }

        private fun build(context: Context, now: Long): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_hijri)
            val store = Store(context)
            val today = todayIn(now)
            val t = today.toEpochDay()
            val days = store.days
            val cur = days.firstOrNull { it.epochDay == t }
            val hijri = cur?.hijri ?: hijriOffline(today)

            v.setTextViewText(R.id.weekday, WEEKDAYS[today.dayOfWeek.value - 1])
            v.setTextViewText(R.id.greg, ar(today.dayOfMonth) + " " + GREG_MONTHS[today.monthValue - 1] + " " + ar(today.year))
            v.setTextViewText(R.id.hijri, ar(hijri[0]) + " " + HIJRI_MONTHS[hijri[1] - 1] + " " + ar(hijri[2]) + " هـ")

            // The weather, if it is not older than 3 hours.
            val w = store.weather
            if (w != null && now - w.at < 3 * 60 * 60 * 1000) {
                v.setTextViewText(R.id.weather, skyIcon(w.code, w.isDay) + "  " + ar(Math.round(w.c)) + "°" + (w.code?.let { "  " + skyOf(it) } ?: ""))
            } else v.setTextViewText(R.id.weather, "")

            // The next prayer: its name, the time left, and the line from the last prayer.
            val times = days.filter { it.epochDay in t - 1..t + 1 }
                .flatMap { d -> d.times.mapIndexed { i, hm -> Pair(i, momentOf(d.epochDay, hm)) } }.sortedBy { it.second }
            val next = times.firstOrNull { it.second > now }
            val prev = times.lastOrNull { it.second <= now }
            if (next != null) {
                v.setViewVisibility(R.id.pill, View.VISIBLE)
                v.setTextViewText(R.id.prayer, PRAYER_NAMES[next.first] + " بعد")
                v.setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + (next.second - now), null, true)
                v.setChronometerCountDown(R.id.countdown, true)
                val share = if (prev != null) ((now - prev.second) * 1000 / (next.second - prev.second)).toInt().coerceIn(0, 1000) else 0
                v.setProgressBar(R.id.line, 1000, share, false)
            } else v.setViewVisibility(R.id.pill, View.GONE)

            // Ramadan: the days left in the gold ring.
            if (hijri[1] == 9) {
                v.setTextViewText(R.id.ramDays, ar(hijri[0]))
                v.setTextViewText(R.id.ramText, "رمضان كريم · يوم " + ar(hijri[0]))
                v.setProgressBar(R.id.ring, 1000, hijri[0] * 1000 / 30, false)
            } else {
                var first = store.ramadanDay
                if (first <= t) first = ramadanOffline(today)
                if (first > t) {
                    val left = (first - t).toInt()
                    v.setTextViewText(R.id.ramDays, ar(left))
                    v.setTextViewText(R.id.ramText, "باقي " + daysWord(left) + " على رمضان")
                    v.setProgressBar(R.id.ring, 1000, (1000 - left * 1000 / 354).coerceIn(40, 1000), false)
                } else {
                    v.setTextViewText(R.id.ramDays, "")
                    v.setTextViewText(R.id.ramText, "")
                    v.setProgressBar(R.id.ring, 1000, 0, false)
                }
            }

            v.setOnClickPendingIntent(R.id.refresh, pending(context, ACTION_REFRESH))
            return v
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        renderAll(context)
        val done = goAsync()
        thread { try { fetch(context, false) } finally { done.finish() } }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> { val done = goAsync(); thread { try { fetch(context, true) } finally { done.finish() } } }
            ACTION_TICK, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED -> {
                renderAll(context)
                val done = goAsync(); thread { try { fetch(context, false) } finally { done.finish() } }
            }
        }
    }

    override fun onEnabled(context: Context) {
        val done = goAsync()
        thread { try { fetch(context, true) } finally { done.finish() } }
    }
}
