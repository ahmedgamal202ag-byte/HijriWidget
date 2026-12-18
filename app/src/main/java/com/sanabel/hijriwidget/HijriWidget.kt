package com.sanabel.hijriwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.time.Instant
import java.time.ZoneId
import kotlin.concurrent.thread

class HijriWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.sanabel.hijriwidget.REFRESH"
        const val ACTION_TICK = "com.sanabel.hijriwidget.TICK"

        /** The size of a placed widget in dp: its width and height when the phone stands upright. */
        fun sizeOf(manager: AppWidgetManager, id: Int): Pair<Int, Int> {
            val o: Bundle = manager.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 250
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: 200
            return Pair(w, h)
        }

        fun renderOne(context: Context, manager: AppWidgetManager, id: Int) {
            val (w, h) = sizeOf(manager, id)
            try {
                manager.updateAppWidget(id, Render(context, w, h).build(System.currentTimeMillis()))
            } catch (e: Exception) {
                android.util.Log.e("HijriWidget", "render", e)
            }
        }

        /** Draws every placed widget from what is saved, then sets the next redraw. */
        fun renderAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HijriWidget::class.java))
            ids.forEach { renderOne(context, manager, it) }
            if (ids.isNotEmpty()) scheduleNext(context)
        }

        /** Gets what is missing or old from the web, then redraws. Runs off the main thread. */
        fun fetch(context: Context, force: Boolean) {
            val cfg = Cfg(context)
            val store = Store(context)
            val city = cfg.cityObj
            val now = System.currentTimeMillis()
            val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
            val key = cfg.city + "/" + cfg.method
            try {
                val known = if (store.daysKey == key) store.days else emptyList()
                if (force || known.none { it.epochDay == today.toEpochDay() + 1 }) {
                    val next = today.plusMonths(1)
                    val days = (Net.month(city, cfg.method, today.year, today.monthValue) + Net.month(city, cfg.method, next.year, next.monthValue))
                        .filter { it.epochDay >= today.toEpochDay() - 1 }.distinctBy { it.epochDay }.sortedBy { it.epochDay }
                    if (days.isNotEmpty()) {
                        store.days = days
                        store.daysKey = key
                        // How the phone's own calendar differs from the service's.
                        days.firstOrNull { it.epochDay == today.toEpochDay() }?.let { d ->
                            (-2..2).firstOrNull { k -> hijriIcu(today.plusDays(k.toLong())) == d.hijri }?.let { store.shift = it }
                        }
                    }
                }
            } catch (e: Exception) { /* keep what we have */ }
            try {
                val wkey = cfg.city + "/" + cfg.units
                if (force || store.weatherJson.isEmpty() || store.weatherKey != wkey || now - store.weatherAt > 50 * 60 * 1000) {
                    store.weatherJson = Net.weather(city, cfg.units == "f")
                    store.weatherAt = now
                    store.weatherKey = wkey
                }
            } catch (e: Exception) { /* keep the last weather */ }
            renderAll(context)
        }

        fun fetchAsync(context: Context, force: Boolean) {
            thread { fetch(context.applicationContext, force) }
        }

        private fun pending(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(context, action.hashCode(), Intent(context, HijriWidget::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        /** Wakes the widget at the next prayer, at midnight, or within half an hour, whichever comes first. */
        private fun scheduleNext(context: Context) {
            val cfg = Cfg(context)
            val now = System.currentTimeMillis()
            val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
            val store = Store(context)
            val prayers = store.days.filter { it.epochDay in today.toEpochDay()..today.toEpochDay() + 1 }
                .flatMap { d -> d.times.map { momentOf(d.epochDay, it, cfg.zone) } }.filter { it > now }
            val midnight = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000
            val at = (prayers + midnight + (now + 30 * 60 * 1000)).min()
            val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarms.setAndAllowWhileIdle(AlarmManager.RTC, at, pending(context, ACTION_TICK))
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        renderAll(context)
        val done = goAsync()
        thread { try { fetch(context, false) } finally { done.finish() } }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        renderOne(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> { val done = goAsync(); thread { try { fetch(context, true) } finally { done.finish() } } }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                Reminders.scheduleAll(context)
                renderAll(context)
                val done = goAsync(); thread { try { fetch(context, false) } finally { done.finish() } }
            }
            ACTION_TICK, Intent.ACTION_DATE_CHANGED -> {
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
