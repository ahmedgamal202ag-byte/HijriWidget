package com.sanabel.hijriwidget

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import java.time.ZoneId
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** One choice in a list of options: what is saved, and what the person reads. */
data class Opt(val key: String, val name: String)

data class City(val key: String, val name: String, val lat: Double, val lon: Double, val zone: String)

val CITIES = listOf(
    City("fayoum", "الفيوم", 29.31, 30.84, "Africa/Cairo"),
    City("cairo", "القاهرة", 30.04, 31.24, "Africa/Cairo"),
    City("giza", "الجيزة", 30.01, 31.21, "Africa/Cairo"),
    City("alex", "الإسكندرية", 31.20, 29.92, "Africa/Cairo"),
    City("benisuef", "بني سويف", 29.07, 31.10, "Africa/Cairo"),
    City("minya", "المنيا", 28.10, 30.75, "Africa/Cairo"),
    City("asyut", "أسيوط", 27.18, 31.18, "Africa/Cairo"),
    City("sohag", "سوهاج", 26.56, 31.69, "Africa/Cairo"),
    City("qena", "قنا", 26.16, 32.73, "Africa/Cairo"),
    City("luxor", "الأقصر", 25.69, 32.64, "Africa/Cairo"),
    City("aswan", "أسوان", 24.09, 32.90, "Africa/Cairo"),
    City("tanta", "طنطا", 30.79, 31.00, "Africa/Cairo"),
    City("mansoura", "المنصورة", 31.04, 31.38, "Africa/Cairo"),
    City("zagazig", "الزقازيق", 30.59, 31.50, "Africa/Cairo"),
    City("shebin", "شبين الكوم", 30.55, 31.01, "Africa/Cairo"),
    City("banha", "بنها", 30.46, 31.18, "Africa/Cairo"),
    City("damanhour", "دمنهور", 31.03, 30.47, "Africa/Cairo"),
    City("kafr", "كفر الشيخ", 31.11, 30.94, "Africa/Cairo"),
    City("damietta", "دمياط", 31.42, 31.81, "Africa/Cairo"),
    City("portsaid", "بورسعيد", 31.26, 32.30, "Africa/Cairo"),
    City("ismailia", "الإسماعيلية", 30.60, 32.27, "Africa/Cairo"),
    City("suez", "السويس", 29.97, 32.53, "Africa/Cairo"),
    City("hurghada", "الغردقة", 27.26, 33.81, "Africa/Cairo"),
    City("makkah", "مكة المكرمة", 21.42, 39.83, "Asia/Riyadh"),
    City("madinah", "المدينة المنورة", 24.47, 39.61, "Asia/Riyadh"),
    City("riyadh", "الرياض", 24.71, 46.68, "Asia/Riyadh"),
    City("jeddah", "جدة", 21.49, 39.19, "Asia/Riyadh"),
    City("kuwait", "الكويت", 29.38, 47.99, "Asia/Kuwait"),
    City("dubai", "دبي", 25.20, 55.27, "Asia/Dubai"),
    City("doha", "الدوحة", 25.29, 51.53, "Asia/Qatar"),
)

val METHODS = listOf(Opt("5", "الهيئة المصرية"), Opt("4", "أم القرى"), Opt("3", "رابطة العالم الإسلامي"), Opt("9", "الكويت"), Opt("10", "قطر"), Opt("8", "دبي"))

/** Fonts: the key, the name shown, and the font file (0: a font of the phone). */
data class FontOpt(val key: String, val name: String, val res: Int, val family: String = "sans-serif", val bold: Boolean = true)

val CLOCK_FONTS = listOf(
    FontOpt("system", "عادي عريض", 0),
    FontOpt("light", "رفيع", 0, "sans-serif-light", false),
    FontOpt("condensed", "مضغوط", 0, "sans-serif-condensed"),
    FontOpt("cairo", "القاهرة", R.font.cairo_bold),
    FontOpt("cairolight", "القاهرة رفيع", R.font.cairo_light),
    FontOpt("tajawal", "تجوال", R.font.tajawal_bold),
    FontOpt("changa", "شنقا", R.font.changa_semibold),
    FontOpt("reemkufi", "ريم كوفي", R.font.reemkufi_bold),
    FontOpt("elmessiri", "المسيري", R.font.elmessiri_bold),
    FontOpt("amiri", "أميري", R.font.amiri_bold),
    FontOpt("arefruqaa", "رقعة", R.font.arefruqaa_bold),
)
val TEXT_FONTS = CLOCK_FONTS.filter { it.key != "condensed" && it.key != "light" }

val CLOCK_STYLES = listOf(Opt("digital", "أرقام"), Opt("stacked", "فوق بعض"), Opt("classic", "عقارب كلاسيك"), Opt("minimal", "عقارب بسيطة"), Opt("none", "بدون ساعة"))
val HOUR_MODES = listOf(Opt("12a", "١٢ ساعة + ص/م"), Opt("12", "١٢ ساعة"), Opt("24", "٢٤ ساعة"))
val PATTERNS = listOf(Opt("stars", "نجوم"), Opt("moon", "هلال ونجوم"), Opt("lantern", "فوانيس"), Opt("geo", "زخرفة هندسية"), Opt("none", "بدون"))
val MOTIONS = listOf(Opt("none", "ثابتة تحت بعض"), Opt("slide", "تقليب لفوق"), Opt("fade", "تلاشي"), Opt("zoom", "تكبير"))
val FLIP_SECONDS = listOf(Opt("5", "٥ ثواني"), Opt("8", "٨ ثواني"), Opt("12", "١٢ ثانية"), Opt("20", "٢٠ ثانية"))
val EVENT_MODES = listOf(Opt("next", "المناسبة الجاية"), Opt("major", "رمضان والأعياد"), Opt("ramadan", "رمضان بس"))
val EVENT_WITHIN = listOf(Opt("0", "على طول"), Opt("90", "قبلها بـ٩٠ يوم"), Opt("60", "قبلها بـ٦٠ يوم"), Opt("30", "قبلها بـ٣٠ يوم"), Opt("10", "قبلها بـ١٠ أيام"))
val DIGITS = listOf(Opt("ar", "عربي ١٢٣"), Opt("en", "إنجليزي 123"))
val DATE_SIZES = listOf(Opt("s", "صغير"), Opt("m", "متوسط"), Opt("l", "كبير"))

/** All the choices of the person, saved on the phone. */
class Cfg(context: Context) {
    val p: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var theme by S("theme", "gold")
    var bgAlpha by I("bg_alpha", 100)
    var pattern by S("pattern", "stars")
    var patternAlpha by I("pattern_alpha", 14)
    var glass by B("glass", true)

    var clockStyle by S("clock_style", "digital")
    var clockFont by S("clock_font", "system")
    var hourMode by S("hour_mode", "12a")
    var seconds by B("seconds", false)
    var clockAccent by B("clock_accent", false)

    var textFont by S("text_font", "elmessiri")
    var digits by S("digits", "ar")
    var dateSize by S("date_size", "m")
    var showWeekday by B("show_weekday", true)
    var showGreg by B("show_greg", true)
    var showHijri by B("show_hijri", true)
    var showWeather by B("show_weather", true)
    var showButtons by B("show_buttons", true)

    var cardPrayer by B("card_prayer", true)
    var cardTimes by B("card_times", false)
    var cardEvent by B("card_event", true)
    var eventMode by S("event_mode", "next")
    var eventWithin by S("event_within", "0")
    var cardDhikr by B("card_dhikr", false)
    var motion by S("motion", "slide")
    var flipSeconds by S("flip_seconds", "8")

    var city by S("city", "fayoum")
    var method by S("method", "5")
    var hijriAdjust by I("hijri_adjust", 0)

    val themeObj: Theme get() = THEMES.firstOrNull { it.key == theme } ?: THEMES[0]
    val cityObj: City get() = CITIES.firstOrNull { it.key == city } ?: CITIES[0]
    val zone: ZoneId get() = ZoneId.of(cityObj.zone)

    private class S(val k: String, val d: String) : ReadWriteProperty<Cfg, String> {
        override fun getValue(thisRef: Cfg, property: KProperty<*>) = thisRef.p.getString(k, d) ?: d
        override fun setValue(thisRef: Cfg, property: KProperty<*>, value: String) { thisRef.p.edit().putString(k, value).apply() }
    }
    private class B(val k: String, val d: Boolean) : ReadWriteProperty<Cfg, Boolean> {
        override fun getValue(thisRef: Cfg, property: KProperty<*>) = thisRef.p.getBoolean(k, d)
        override fun setValue(thisRef: Cfg, property: KProperty<*>, value: Boolean) { thisRef.p.edit().putBoolean(k, value).apply() }
    }
    private class I(val k: String, val d: Int) : ReadWriteProperty<Cfg, Int> {
        override fun getValue(thisRef: Cfg, property: KProperty<*>) = thisRef.p.getInt(k, d)
        override fun setValue(thisRef: Cfg, property: KProperty<*>, value: Int) { thisRef.p.edit().putInt(k, value).apply() }
    }
}

/** The typeface of a font option. */
fun typefaceOf(context: Context, f: FontOpt): Typeface = try {
    if (f.res != 0) context.resources.getFont(f.res)
    else Typeface.create(f.family, if (f.bold) Typeface.BOLD else Typeface.NORMAL)
} catch (e: Exception) { Typeface.DEFAULT_BOLD }

fun clockFontOf(key: String) = CLOCK_FONTS.firstOrNull { it.key == key } ?: CLOCK_FONTS[0]
fun textFontOf(key: String) = TEXT_FONTS.firstOrNull { it.key == key } ?: TEXT_FONTS[0]
