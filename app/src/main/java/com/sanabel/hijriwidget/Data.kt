package com.sanabel.hijriwidget

import android.content.Context
import android.icu.util.Calendar as IcuCalendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone as IcuTimeZone
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Fayoum, Egypt: the city of the prayer times and of the weather. */
object Place {
    const val CITY = "Fayoum"
    const val COUNTRY = "Egypt"
    const val LAT = 29.31
    const val LON = 30.84
    val ZONE: ZoneId = ZoneId.of("Africa/Cairo")
}

val PRAYER_KEYS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
val PRAYER_NAMES = listOf("الفجر", "الضهر", "العصر", "المغرب", "العشاء")
val HIJRI_MONTHS = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
val GREG_MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
// java.time: Monday is 1 … Sunday is 7.
val WEEKDAYS = listOf("الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

/** Western digits to Arabic-Indic digits. */
fun ar(s: Any): String = s.toString().map { if (it in '0'..'9') "٠١٢٣٤٥٦٧٨٩"[it - '0'] else it }.joinToString("")

fun daysWord(n: Int): String = when {
    n == 1 -> "يوم واحد"
    n == 2 -> "يومين"
    n in 3..10 -> ar(n) + " أيام"
    else -> ar(n) + " يوم"
}

/** One day of the calendar: its prayer times ("HH:mm") and its hijri date [day, month 1-12, year]. */
data class Day(val epochDay: Long, val times: List<String>, val hijri: List<Int>)

data class Weather(val c: Double, val code: Int?, val isDay: Boolean, val at: Long)

/** What is saved on the phone between updates. */
class Store(context: Context) {
    private val p = context.getSharedPreferences("hijri_widget", Context.MODE_PRIVATE)

    var days: List<Day>
        get() = try {
            val a = JSONArray(p.getString("days", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val t = o.getJSONArray("t"); val h = o.getJSONArray("h")
                Day(o.getLong("d"), (0 until t.length()).map { t.getString(it) }, (0 until h.length()).map { h.getInt(it) })
            }
        } catch (e: Exception) { emptyList() }
        set(value) {
            val a = JSONArray()
            value.forEach { d -> a.put(JSONObject().put("d", d.epochDay).put("t", JSONArray(d.times)).put("h", JSONArray(d.hijri))) }
            p.edit().putString("days", a.toString()).apply()
        }

    /** The epoch day of 1 Ramadan, and the hijri year it belongs to. */
    var ramadanDay: Long
        get() = p.getLong("ram_d", -1)
        set(v) { p.edit().putLong("ram_d", v).apply() }
    var ramadanYear: Int
        get() = p.getInt("ram_hy", -1)
        set(v) { p.edit().putInt("ram_hy", v).apply() }

    var weather: Weather?
        get() = if (!p.contains("w_c")) null else Weather(
            p.getFloat("w_c", 0f).toDouble(), p.getInt("w_code", -1).takeIf { it >= 0 }, p.getBoolean("w_day", true), p.getLong("w_at", 0))
        set(w) {
            if (w == null) return
            p.edit().putFloat("w_c", w.c.toFloat()).putInt("w_code", w.code ?: -1).putBoolean("w_day", w.isDay).putLong("w_at", w.at).apply()
        }
}

object Net {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "HijriWidget/1.0 (Android)")
        try {
            if (c.responseCode !in 200..299) throw RuntimeException("status " + c.responseCode)
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** Prayer times and hijri dates of one month, by the Egyptian method. */
    fun month(year: Int, month: Int): List<Day> {
        val data = JSONObject(get("https://api.aladhan.com/v1/calendarByCity/$year/$month?city=${Place.CITY}&country=${Place.COUNTRY}&method=5")).getJSONArray("data")
        return (0 until data.length()).mapNotNull { i ->
            val o = data.getJSONObject(i)
            val timings = o.getJSONObject("timings"); val date = o.getJSONObject("date")
            val g = date.getJSONObject("gregorian").getString("date").split("-") // DD-MM-YYYY
            val h = date.getJSONObject("hijri")
            val times = PRAYER_KEYS.map { timings.getString(it).take(5) }
            if (times.any { !Regex("\\d\\d:\\d\\d").matches(it) }) null
            else Day(LocalDate.of(g[2].toInt(), g[1].toInt(), g[0].toInt()).toEpochDay(), times,
                listOf(h.getString("day").toInt(), h.getJSONObject("month").getInt("number"), h.getString("year").toInt()))
        }
    }

    /** The gregorian day of 1 Ramadan of a hijri year. */
    fun ramadanStart(hijriYear: Int): Long {
        val g = JSONObject(get("https://api.aladhan.com/v1/hToG/01-09-$hijriYear")).getJSONObject("data").getJSONObject("gregorian").getString("date").split("-")
        return LocalDate.of(g[2].toInt(), g[1].toInt(), g[0].toInt()).toEpochDay()
    }

    fun weather(): Weather {
        val cur = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=${Place.LAT}&longitude=${Place.LON}&current=temperature_2m,weather_code,is_day&timezone=Africa%2FCairo")).getJSONObject("current")
        return Weather(cur.getDouble("temperature_2m"), if (cur.has("weather_code")) cur.getInt("weather_code") else null, cur.optInt("is_day", 1) == 1, System.currentTimeMillis())
    }
}

/** The hijri date by the Umm al-Qura calendar on the phone itself, for when no data has come yet. */
fun hijriOffline(date: LocalDate): List<Int> {
    val cal = IslamicCalendar(IcuTimeZone.getTimeZone("Africa/Cairo"))
    cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    cal.timeInMillis = date.atTime(12, 0).atZone(Place.ZONE).toInstant().toEpochMilli()
    return listOf(cal.get(IcuCalendar.DAY_OF_MONTH), cal.get(IcuCalendar.MONTH) + 1, cal.get(IcuCalendar.YEAR))
}

/** 1 Ramadan from today on, by the phone's own calendar. */
fun ramadanOffline(from: LocalDate): Long {
    var d = from
    repeat(400) {
        val h = hijriOffline(d)
        if (h[1] == 9 && h[0] == 1) return d.toEpochDay()
        d = d.plusDays(1)
    }
    return -1
}

/** A prayer time of a day as a moment. */
fun momentOf(epochDay: Long, hhmm: String): Long {
    val (h, m) = hhmm.split(":").map { it.toInt() }
    return ZonedDateTime.of(LocalDate.ofEpochDay(epochDay), LocalTime.of(h, m), Place.ZONE).toInstant().toEpochMilli()
}

fun todayIn(now: Long): LocalDate = Instant.ofEpochMilli(now).atZone(Place.ZONE).toLocalDate()

fun skyOf(code: Int): String = when {
    code == 0 -> "صافي"
    code <= 2 -> "غيم خفيف"
    code == 3 -> "غيوم"
    code <= 48 -> "شبورة"
    code <= 57 -> "رذاذ"
    code <= 67 -> "مطر"
    code <= 77 -> "تلج"
    code <= 82 -> "مطر"
    code <= 86 -> "تلج"
    else -> "رعد"
}

fun skyIcon(code: Int?, isDay: Boolean): String = when {
    code == null || code <= 1 -> if (isDay) "☀" else "☾"
    code in 51..82 || code >= 95 -> "☂"
    else -> "☁"
}
