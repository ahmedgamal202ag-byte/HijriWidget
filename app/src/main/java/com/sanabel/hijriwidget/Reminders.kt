package com.sanabel.hijriwidget

import android.app.Activity
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/** A task to be reminded of: when first, how it repeats, and whether it rings like an alarm. */
data class Reminder(val id: Long, val title: String, val at: Long, val repeat: String, val alarm: Boolean, val on: Boolean = true)

val REPEATS = listOf(Opt("none", "مرة واحدة"), Opt("daily", "كل يوم"), Opt("weekly", "كل أسبوع"), Opt("monthly", "كل شهر"))

object Reminders {
    const val ACTION_FIRE = "com.sanabel.hijriwidget.REMIND"
    const val ACTION_DONE = "com.sanabel.hijriwidget.REMIND_DONE"
    const val ACTION_SNOOZE = "com.sanabel.hijriwidget.REMIND_SNOOZE"
    private const val CH_ALARM = "alarm2"
    private const val CH_NOTE = "remind"

    private fun prefs(c: Context) = c.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun all(c: Context): List<Reminder> = try {
        val a = JSONArray(prefs(c).getString("list", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Reminder(o.getLong("id"), o.getString("title"), o.getLong("at"), o.optString("repeat", "none"), o.optBoolean("alarm", false), o.optBoolean("on", true))
        }
    } catch (e: Exception) { emptyList() }

    private fun save(c: Context, list: List<Reminder>) {
        val a = JSONArray()
        list.forEach { r -> a.put(JSONObject().put("id", r.id).put("title", r.title).put("at", r.at).put("repeat", r.repeat).put("alarm", r.alarm).put("on", r.on)) }
        prefs(c).edit().putString("list", a.toString()).apply()
    }

    fun put(c: Context, r: Reminder) {
        save(c, all(c).filter { it.id != r.id } + r)
        scheduleAll(c)
    }

    fun remove(c: Context, id: Long) {
        cancel(c, id)
        save(c, all(c).filter { it.id != id })
        scheduleAll(c)
    }

    /** The next time a reminder rings after a moment, or null if it never will. */
    fun nextTime(r: Reminder, now: Long): Long? {
        if (!r.on) return null
        if (r.repeat == "none") return r.at.takeIf { it > now }
        var z = Instant.ofEpochMilli(r.at).atZone(ZoneId.systemDefault())
        val first = z
        var n = 0L
        while (z.toInstant().toEpochMilli() <= now && n < 5000) {
            n++
            z = when (r.repeat) { "daily" -> first.plusDays(n); "weekly" -> first.plusWeeks(n); else -> first.plusMonths(n) }
        }
        return z.toInstant().toEpochMilli()
    }

    fun next(c: Context, now: Long): Pair<Reminder, Long>? =
        all(c).mapNotNull { r -> nextTime(r, now)?.let { Pair(r, it) } }.minByOrNull { it.second }

    private fun pending(c: Context, id: Long, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(c, code, Intent(c, ReminderReceiver::class.java).setAction(action).putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun code(id: Long) = (id % 1000000).toInt()

    private fun cancel(c: Context, id: Long) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(c, id, ACTION_FIRE, code(id)))
    }

    fun canExact(c: Context): Boolean {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun setAt(c: Context, at: Long, pi: PendingIntent, alarm: Boolean) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            when {
                !canExact(c) -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                alarm -> am.setAlarmClock(AlarmManager.AlarmClockInfo(at, PendingIntent.getActivity(c, 7, Intent(c, MainActivity::class.java).putExtra("tab", "remind"),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)), pi)
                else -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Sets the phone to wake for each reminder's next time. */
    fun scheduleAll(c: Context) {
        val now = System.currentTimeMillis()
        all(c).forEach { r ->
            val at = nextTime(r, now)
            if (at == null) cancel(c, r.id) else setAt(c, at, pending(c, r.id, ACTION_FIRE, code(r.id)), r.alarm)
        }
    }

    fun snooze(c: Context, id: Long, minutes: Int) {
        val r = all(c).firstOrNull { it.id == id } ?: return
        setAt(c, System.currentTimeMillis() + minutes * 60000L, pending(c, id, ACTION_FIRE, code(id) + 1000000), r.alarm)
    }

    fun channels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        nm.createNotificationChannel(NotificationChannel(CH_ALARM, "المنبهات", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(sound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
        })
        nm.createNotificationChannel(NotificationChannel(CH_NOTE, "التذكيرات", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) })
    }

    /** Shows a reminder: a notification, and for an alarm the full screen that rings. */
    fun show(c: Context, r: Reminder) {
        channels(c)
        val open = Intent(c, AlarmActivity::class.java).putExtra("id", r.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        val openPi = PendingIntent.getActivity(c, code(r.id), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = android.app.Notification.Builder(c, if (r.alarm) CH_ALARM else CH_NOTE)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(r.title)
            .setContentText(if (r.alarm) "منبه" else "تذكير")
            .setCategory(if (r.alarm) android.app.Notification.CATEGORY_ALARM else android.app.Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(android.app.Notification.Action.Builder(null as android.graphics.drawable.Icon?, "تم", pending(c, r.id, ACTION_DONE, code(r.id) + 2000000)).build())
            .addAction(android.app.Notification.Action.Builder(null as android.graphics.drawable.Icon?, "غفوة ١٠ دقايق", pending(c, r.id, ACTION_SNOOZE, code(r.id) + 3000000)).build())
        if (r.alarm) b.setFullScreenIntent(openPi, true).setOngoing(true)
        val nm = c.getSystemService(NotificationManager::class.java)
        try { nm.notify(code(r.id), b.build()) } catch (e: SecurityException) { /* notifications are off */ }
    }

    fun dismiss(c: Context, id: Long) {
        c.getSystemService(NotificationManager::class.java).cancel(code(id))
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1)
        when (intent.action) {
            Reminders.ACTION_FIRE -> {
                Reminders.all(context).firstOrNull { it.id == id }?.let { Reminders.show(context, it) }
                Reminders.scheduleAll(context)
            }
            Reminders.ACTION_DONE -> { Reminders.dismiss(context, id); AlarmActivity.stopAll() }
            Reminders.ACTION_SNOOZE -> { Reminders.dismiss(context, id); AlarmActivity.stopAll(); Reminders.snooze(context, id, 10) }
        }
        HijriWidget.renderAll(context)
    }
}

/** The screen of an alarm: the task in large type, the sound, and Stop or Snooze. */
class AlarmActivity : Activity() {
    companion object {
        private var current: AlarmActivity? = null
        fun stopAll() { current?.let { it.runOnUiThread { it.finish() } } }
    }

    private var player: MediaPlayer? = null
    private val stopper = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val id = intent.getLongExtra("id", -1)
        val r = Reminders.all(this).firstOrNull { it.id == id }
        val cfg = Cfg(this)
        val t = cfg.themeObj
        val face = typefaceOf(this, textFontOf(cfg.textFont))
        Digits.arabic = cfg.digits == "ar"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(if (t.top == 0) 0xFF1A1A1A.toInt() else t.top, if (t.bottom == 0) Color.BLACK else t.bottom))
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        val now = Instant.now().atZone(ZoneId.systemDefault())
        root.addView(TextView(this).apply {
            text = clockText("%02d:%02d".format(now.hour, now.minute), cfg.hourMode == "24")
            textSize = 64f; typeface = typefaceOf(this@AlarmActivity, clockFontOf(cfg.clockFont)); setTextColor(t.ink); gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply { text = "⏰"; textSize = 44f; gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4)) })
        root.addView(TextView(this).apply {
            text = r?.title ?: "تذكير"; textSize = 30f; typeface = face; setTextColor(t.accent); gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(40))
        })
        fun btn(label: String, primary: Boolean, onClick: () -> Unit) = TextView(this).apply {
            text = label; textSize = 20f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (primary) t.pillInk else t.ink)
            background = GradientDrawable().apply { cornerRadius = dp(32).toFloat(); setColor(if (primary) t.accent else 0x33FFFFFF) }
            setOnClickListener { onClick() }
        }
        root.addView(btn("إيقاف", true) { Reminders.dismiss(this, id); finish() }, LinearLayout.LayoutParams(-1, dp(64)).apply { bottomMargin = dp(14) })
        root.addView(btn("غفوة ١٠ دقايق", false) { Reminders.dismiss(this, id); Reminders.snooze(this, id, 10); finish() }, LinearLayout.LayoutParams(-1, dp(64)))
        setContentView(root)

        if (r?.alarm == true) ring()
        stopper.postDelayed({ finish() }, 3 * 60 * 1000L)
    }

    private fun ring() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) { /* no sound: the notification still rang */ }
        try {
            @Suppress("DEPRECATION")
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0))
        } catch (e: Exception) { }
    }

    override fun onDestroy() {
        player?.let { try { it.stop(); it.release() } catch (e: Exception) { } }
        player = null
        try {
            @Suppress("DEPRECATION")
            (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel()
        } catch (e: Exception) { }
        stopper.removeCallbacksAndMessages(null)
        if (current === this) current = null
        super.onDestroy()
    }
}
