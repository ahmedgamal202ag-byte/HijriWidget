package com.sanabel.hijriwidget

import android.content.Context
import android.icu.util.Calendar as IcuCalendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone as IcuTimeZone
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

val PRAYER_KEYS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
val PRAYER_NAMES = listOf("الفجر", "الضهر", "العصر", "المغرب", "العشاء")
val HIJRI_MONTHS = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
val GREG_MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
// java.time: Monday is 1 … Sunday is 7.
val WEEKDAYS = listOf("الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

/** Whether numbers are written in Arabic-Indic digits; set from the settings before each drawing. */
object Digits { @Volatile var arabic = true }

fun ar(s: Any): String = if (!Digits.arabic) s.toString() else s.toString().map { if (it in '0'..'9') "٠١٢٣٤٥٦٧٨٩"[it - '0'] else it }.joinToString("")

fun daysWord(n: Int): String = when {
    n == 1 -> "يوم واحد"
    n == 2 -> "يومين"
    n in 3..10 -> ar(n) + " أيام"
    else -> ar(n) + " يوم"
}

/** A time "HH:mm" as the person reads it: 12 or 24 hours. */
fun clockText(hhmm: String, h24: Boolean): String {
    val (h, m) = hhmm.split(":").map { it.toInt() }
    if (h24) return ar("%d:%02d".format(h, m))
    val h12 = if (h % 12 == 0) 12 else h % 12
    return ar("%d:%02d".format(h12, m)) + if (h < 12) " ص" else " م"
}

/** One day of the calendar: its prayer times ("HH:mm") and its hijri date [day, month 1-12, year]. */
data class Day(val epochDay: Long, val times: List<String>, val hijri: List<Int>)

data class Hour(val at: Long, val temp: Double, val code: Int, val isDay: Boolean)
data class DayW(val date: LocalDate, val max: Double, val min: Double, val code: Int)

/** The weather now, the next hours and the next days. */
data class Weather(val c: Double, val code: Int?, val isDay: Boolean, val at: Long,
                   val feels: Double? = null, val humidity: Int? = null, val wind: Double? = null,
                   val hours: List<Hour> = emptyList(), val days: List<DayW> = emptyList())

fun parseWeather(text: String, at: Long): Weather {
    val o = JSONObject(text)
    val cur = o.getJSONObject("current")
    val hours = mutableListOf<Hour>()
    o.optJSONObject("hourly")?.let { h ->
        val t = h.getJSONArray("time"); val tp = h.getJSONArray("temperature_2m"); val wc = h.getJSONArray("weather_code"); val dy = h.optJSONArray("is_day")
        for (i in 0 until t.length()) hours += Hour(t.getLong(i) * 1000, tp.getDouble(i), wc.optInt(i, 0), (dy?.optInt(i, 1) ?: 1) == 1)
    }
    val days = mutableListOf<DayW>()
    val offset = o.optLong("utc_offset_seconds", 0)
    o.optJSONObject("daily")?.let { d ->
        val t = d.getJSONArray("time"); val mx = d.getJSONArray("temperature_2m_max"); val mn = d.getJSONArray("temperature_2m_min"); val wc = d.getJSONArray("weather_code")
        for (i in 0 until t.length()) days += DayW(LocalDate.ofEpochDay(Math.floorDiv(t.getLong(i) + offset, 86400L)), mx.getDouble(i), mn.getDouble(i), wc.optInt(i, 0))
    }
    return Weather(cur.getDouble("temperature_2m"), if (cur.has("weather_code")) cur.getInt("weather_code") else null, cur.optInt("is_day", 1) == 1, at,
        if (cur.has("apparent_temperature")) cur.getDouble("apparent_temperature") else null,
        if (cur.has("relative_humidity_2m")) cur.getInt("relative_humidity_2m") else null,
        if (cur.has("wind_speed_10m")) cur.getDouble("wind_speed_10m") else null, hours, days)
}

/** What is saved on the phone between updates. */
class Store(context: Context) {
    private val p = context.getSharedPreferences("hijri_widget", Context.MODE_PRIVATE)

    /** The city and method that the saved days belong to. */
    var daysKey: String
        get() = p.getString("days_key", "") ?: ""
        set(v) { p.edit().putString("days_key", v).apply() }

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

    /** Days between the phone's own hijri calendar and the one of the prayer-time service. */
    var shift: Int
        get() = p.getInt("shift", 0)
        set(v) { p.edit().putInt("shift", v).apply() }

    var weatherKey: String
        get() = p.getString("w_key", "") ?: ""
        set(v) { p.edit().putString("w_key", v).apply() }

    /** The weather service's answer as it came, and when. */
    var weatherJson: String
        get() = p.getString("w_json", "") ?: ""
        set(v) { p.edit().putString("w_json", v).apply() }
    var weatherAt: Long
        get() = p.getLong("w_at2", 0)
        set(v) { p.edit().putLong("w_at2", v).apply() }

    val weather: Weather?
        get() = try { if (weatherJson.isEmpty()) null else parseWeather(weatherJson, weatherAt) } catch (e: Exception) { null }
}

object Net {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "HijriWidget/2.0 (Android)")
        try {
            if (c.responseCode !in 200..299) throw RuntimeException("status " + c.responseCode)
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** Prayer times and hijri dates of one month, for a place and a method. */
    fun month(city: City, method: String, year: Int, month: Int): List<Day> {
        val data = JSONObject(get("https://api.aladhan.com/v1/calendar/$year/$month?latitude=${city.lat}&longitude=${city.lon}&method=$method")).getJSONArray("data")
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

    /** The weather now, for 24 hours and for 7 days. Checked by parsing before it is kept. */
    fun weather(city: City, fahrenheit: Boolean): String {
        val text = get("https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code,is_day&forecast_hours=24" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=7" +
            "&timezone=auto&timeformat=unixtime" + (if (fahrenheit) "&temperature_unit=fahrenheit" else ""))
        parseWeather(text, 0)
        return text
    }
}

private fun icuCal(): IslamicCalendar {
    val cal = IslamicCalendar(IcuTimeZone.getTimeZone("UTC"))
    cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    return cal
}

/** The hijri date of a day by the Umm al-Qura calendar on the phone itself. */
fun hijriIcu(date: LocalDate): List<Int> {
    val cal = icuCal()
    cal.timeInMillis = date.toEpochDay() * 86400000L + 43200000L
    return listOf(cal.get(IcuCalendar.DAY_OF_MONTH), cal.get(IcuCalendar.MONTH) + 1, cal.get(IcuCalendar.YEAR))
}

/** The gregorian day of a hijri date by the phone's own calendar. */
fun gregIcu(year: Int, month: Int, day: Int): LocalDate {
    val cal = icuCal()
    cal.clear()
    cal.set(IcuCalendar.YEAR, year)
    cal.set(IcuCalendar.MONTH, month - 1)
    cal.set(IcuCalendar.DAY_OF_MONTH, day)
    cal.set(IcuCalendar.HOUR_OF_DAY, 12)
    return LocalDate.ofEpochDay(Math.floorDiv(cal.timeInMillis, 86400000L))
}

/** The hijri calendar as the widget shows it: the service's dates where known, the phone's elsewhere, and the person's correction. */
class Hijri(private val days: Map<Long, Day>, private val shift: Int, private val adjust: Int) {
    fun of(date: LocalDate): List<Int> {
        val d = date.plusDays(adjust.toLong())
        return days[d.toEpochDay()]?.hijri ?: hijriIcu(d.plusDays(shift.toLong()))
    }

    /** The gregorian day of a hijri date. */
    fun dayOf(year: Int, month: Int, day: Int): LocalDate = gregIcu(year, month, day).minusDays((shift + adjust).toLong())
}

/** The days of the year that the widget counts down to. */
data class Event(val month: Int, val day: Int, val name: String, val major: Boolean, val length: Int, val greeting: String)

val EVENTS = listOf(
    Event(1, 1, "رأس السنة الهجرية", false, 1, "سنة هجرية سعيدة"),
    Event(1, 10, "عاشوراء", false, 1, "يوم عاشوراء"),
    Event(3, 12, "المولد النبوي", false, 1, "مولد نبوي شريف"),
    Event(7, 27, "الإسراء والمعراج", false, 1, "ذكرى الإسراء والمعراج"),
    Event(8, 15, "النصف من شعبان", false, 1, "النصف من شعبان"),
    Event(9, 1, "رمضان", true, 30, "رمضان كريم"),
    Event(10, 1, "عيد الفطر", true, 3, "عيد فطر مبارك"),
    Event(12, 9, "يوم عرفة", true, 1, "يوم عرفة"),
    Event(12, 10, "عيد الأضحى", true, 4, "عيد أضحى مبارك"),
)

/** What the event card shows: a title, a line under it, the number in the ring, and how full the ring is (0 to 1). */
data class EventView(val title: String, val sub: String, val number: String, val fill: Float)

fun eventView(cfg: Cfg, cal: Hijri, today: LocalDate): EventView? {
    val list = when (cfg.eventMode) {
        "ramadan" -> EVENTS.filter { it.month == 9 }
        "major" -> EVENTS.filter { it.major }
        else -> EVENTS
    }
    val h = cal.of(today)
    // Now inside one: Ramadan, an Eid, or the day itself.
    for (e in list) {
        val start = cal.dayOf(h[2], e.month, e.day)
        val n = (today.toEpochDay() - start.toEpochDay()).toInt()
        val inside = if (e.month == 9) h[1] == 9 else n in 0 until e.length
        if (inside) {
            val dayNo = if (e.month == 9) h[0] else n + 1
            val len = if (e.month == 9) 30 else e.length
            val sub = if (len > 1) "اليوم " + ar(dayNo) + " من " + (if (e.month == 9) "رمضان" else e.name) else "النهارده"
            return EventView(e.greeting, sub, ar(dayNo), dayNo.toFloat() / len)
        }
    }
    // Else the next one to come.
    var best: Pair<Event, LocalDate>? = null
    for (e in list) for (y in h[2]..h[2] + 1) {
        val d = cal.dayOf(y, e.month, e.day)
        if (d.isAfter(today) && (best == null || d.isBefore(best.second))) best = Pair(e, d)
    }
    val (e, d) = best ?: return null
    val left = (d.toEpochDay() - today.toEpochDay()).toInt()
    val within = cfg.eventWithin.toIntOrNull() ?: 0
    if (within > 0 && left > within) return null
    val title = if (left == 1) e.name + " بكرة" else "باقي " + daysWord(left) + " على " + e.name
    val sub = WEEKDAYS[d.dayOfWeek.value - 1] + " " + ar(d.dayOfMonth) + " " + GREG_MONTHS[d.monthValue - 1]
    return EventView(title, sub, ar(left), (1f - left / 354f).coerceIn(0.04f, 1f))
}

/** A prayer time of a day as a moment. */
fun momentOf(epochDay: Long, hhmm: String, zone: ZoneId): Long {
    val (h, m) = hhmm.split(":").map { it.toInt() }
    return ZonedDateTime.of(LocalDate.ofEpochDay(epochDay), LocalTime.of(h, m), zone).toInstant().toEpochMilli()
}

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

/** Short verses of the Quran, one a day. */
val AYAT = listOf(
    Pair("أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", "الرعد ٢٨"),
    Pair("إِنَّ مَعَ الْعُسْرِ يُسْرًا", "الشرح ٦"),
    Pair("وَقُل رَّبِّ زِدْنِي عِلْمًا", "طه ١١٤"),
    Pair("فَاذْكُرُونِي أَذْكُرْكُمْ", "البقرة ١٥٢"),
    Pair("وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ", "الطلاق ٣"),
    Pair("إِنَّ اللَّهَ مَعَ الصَّابِرِينَ", "البقرة ١٥٣"),
    Pair("ادْعُونِي أَسْتَجِبْ لَكُمْ", "غافر ٦٠"),
    Pair("وَمَا تَوْفِيقِي إِلَّا بِاللَّهِ", "هود ٨٨"),
    Pair("لَا تَحْزَنْ إِنَّ اللَّهَ مَعَنَا", "التوبة ٤٠"),
    Pair("وَرَحْمَتِي وَسِعَتْ كُلَّ شَيْءٍ", "الأعراف ١٥٦"),
    Pair("لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ", "إبراهيم ٧"),
    Pair("وَاللَّهُ خَيْرُ الرَّازِقِينَ", "الجمعة ١١"),
    Pair("رَبِّ اشْرَحْ لِي صَدْرِي", "طه ٢٥"),
    Pair("حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ", "آل عمران ١٧٣"),
    Pair("وَهُوَ مَعَكُمْ أَيْنَ مَا كُنتُمْ", "الحديد ٤"),
    Pair("فَصَبْرٌ جَمِيلٌ", "يوسف ١٨"),
    Pair("إِنَّ اللَّهَ لَا يُضِيعُ أَجْرَ الْمُحْسِنِينَ", "التوبة ١٢٠"),
    Pair("وَلَسَوْفَ يُعْطِيكَ رَبُّكَ فَتَرْضَىٰ", "الضحى ٥"),
)

/** The moon: its age in days (0 to 29.5) and how much of it is lit (0 to 1). */
fun moonOf(now: Long): Pair<Double, Double> {
    val p = 29.530588853
    val age = (((now / 86400000.0) - 10962.759) % p + p) % p // days since the new moon of 6 Jan 2000, 18:14 UTC
    return Pair(age, (1 - Math.cos(2 * Math.PI * age / p)) / 2)
}

fun moonName(age: Double): String = when {
    age < 1.5 || age > 28 -> "محاق"
    age < 6.4 -> "هلال"
    age < 8.9 -> "تربيع أول"
    age < 13.8 -> "أحدب متزايد"
    age < 15.8 -> "بدر"
    age < 20.6 -> "أحدب متناقص"
    age < 23.1 -> "تربيع أخير"
    else -> "هلال آخر الشهر"
}

val ADHKAR = listOf(
    "سبحان الله وبحمده", "الحمد لله", "لا إله إلا الله", "الله أكبر", "أستغفر الله وأتوب إليه",
    "اللهم صلِّ وسلم على نبينا محمد", "لا حول ولا قوة إلا بالله", "سبحان الله العظيم", "حسبي الله ونعم الوكيل",
    "رب اغفر لي ولوالدي", "لا إله إلا أنت سبحانك إني كنت من الظالمين", "اللهم إنك عفو تحب العفو فاعف عني",
)
