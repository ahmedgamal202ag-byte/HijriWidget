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
    FontOpt("lalezar", "لاله‌زار", R.font.lalezar),
    FontOpt("rakkas", "ركاس", R.font.rakkas),
    FontOpt("jomhuria", "جمهورية", R.font.jomhuria),
    FontOpt("marhey", "مرحى", R.font.marhey_bold),
    FontOpt("lemonada", "ليموناضة", R.font.lemonada_bold),
    FontOpt("katibeh", "كاتبة", R.font.katibeh),
    FontOpt("vibes", "فايبز", R.font.vibes),
    FontOpt("blaka", "بلاكا", R.font.blaka),
    FontOpt("mirza", "ميرزا", R.font.mirza_bold),
    FontOpt("qahiri", "قاهري", R.font.qahiri),
    FontOpt("kufam", "كوفام", R.font.kufam_bold),
    FontOpt("badeen", "بديع", R.font.badeen),
    FontOpt("alkalami", "القلمي", R.font.alkalami),
    FontOpt("lateef", "لطيف", R.font.lateef_bold),
    FontOpt("scheherazade", "شهرزاد", R.font.scheherazade_bold),
    FontOpt("notokufi", "كوفي نوتو", R.font.notokufi_bold),
)
val TEXT_FONTS = CLOCK_FONTS.filter { it.key != "condensed" && it.key != "light" }

val CLOCK_STYLES = listOf(Opt("digital", "أرقام"), Opt("stacked", "فوق بعض"), Opt("boxes", "مربعات"), Opt("split", "ساعة كبيرة ودقايق صغيرة"), Opt("analog", "عقارب"), Opt("both", "عقارب + أرقام مع بعض"), Opt("none", "بدون ساعة"))
val BOTH_ARRANGE = listOf(Opt("auto", "تلقائي"), Opt("hr", "الأرقام يمين والعقارب شمال"), Opt("h", "العقارب يمين والأرقام شمال"), Opt("v", "العقارب فوق"), Opt("vr", "الأرقام فوق"))
val BOTH_DIGITAL = listOf(Opt("digital", "أرقام"), Opt("stacked", "فوق بعض"), Opt("boxes", "مربعات"), Opt("split", "ساعة كبيرة ودقايق صغيرة"))
val DIALS = listOf(Opt("numar", "أرقام عربي ١٢"), Opt("numen", "أرقام إنجليزي 12"), Opt("roman", "روماني XII"), Opt("quarter", "٣ ٦ ٩ ١٢ بس"), Opt("classic", "شرط كلاسيك"), Opt("ring", "حلقة"), Opt("min", "نقط"))
val CARD_LAYOUTS = listOf(Opt("auto", "تلقائي في المكان الفاضي"), Opt("under", "تحت بعض"), Opt("grid", "جنب بعض"), Opt("side", "على جنب الساعة"))
val SIDES = listOf(Opt("start", "يمين"), Opt("end", "شمال"))
val HOUR_MODES = listOf(Opt("12a", "١٢ ساعة + ص/م"), Opt("12", "١٢ ساعة"), Opt("24", "٢٤ ساعة"))
val PATTERNS = listOf(Opt("stars", "نجوم"), Opt("moon", "هلال ونجوم"), Opt("lantern", "فوانيس"), Opt("geo", "زخرفة هندسية"), Opt("none", "بدون"))
val MOTIONS = listOf(Opt("none", "ثابتة تحت بعض"), Opt("slide", "تقليب لفوق"), Opt("fade", "تلاشي"), Opt("zoom", "تكبير"))
val FLIP_SECONDS = listOf(Opt("5", "٥ ثواني"), Opt("8", "٨ ثواني"), Opt("12", "١٢ ثانية"), Opt("20", "٢٠ ثانية"))
val EVENT_MODES = listOf(Opt("next", "المناسبة الجاية"), Opt("major", "رمضان والأعياد"), Opt("ramadan", "رمضان بس"))
val EVENT_WITHIN = listOf(Opt("0", "على طول"), Opt("90", "قبلها بـ٩٠ يوم"), Opt("60", "قبلها بـ٦٠ يوم"), Opt("30", "قبلها بـ٣٠ يوم"), Opt("10", "قبلها بـ١٠ أيام"))
val DIGITS = listOf(Opt("ar", "عربي ١٢٣"), Opt("en", "إنجليزي 123"))
val CORNERS = listOf(Opt("0", "حادة"), Opt("14", "خفيفة"), Opt("26", "مدوّرة"), Opt("40", "مدوّرة جدًا"))
val ALIGNS = listOf(Opt("center", "في النص"), Opt("right", "يمين"), Opt("left", "شمال"))
val DATE_FORMATS = listOf(Opt("long", "١٨ ديسمبر ٢٠٢٦"), Opt("noyear", "١٨ ديسمبر"), Opt("num", "١٨/١٢/٢٠٢٦"))
val DATE_POS = listOf(Opt("under", "تحت الساعة"), Opt("over", "فوق الساعة"))
val UNITS = listOf(Opt("c", "مئوي °C"), Opt("f", "فهرنهايت °F"))
val FORECAST_DAYS = listOf(Opt("3", "٣ أيام"), Opt("4", "٤ أيام"), Opt("5", "٥ أيام"), Opt("7", "أسبوع"))
/** Colors to pick for the clock and the accent: "theme" keeps the theme's own. */
val PALETTE = listOf(Opt("theme", "لون الثيم"), Opt("#FFFFFF", "أبيض"), Opt("#E2B24E", "ذهبي"), Opt("#FFD54F", "أصفر"), Opt("#FF8A65", "مرجاني"),
    Opt("#EF5350", "أحمر"), Opt("#F2B5D4", "وردي"), Opt("#C9B8F0", "لافندر"), Opt("#8FBCFF", "سماوي"), Opt("#4DD0E1", "فيروزي"), Opt("#A8E6C9", "نعناعي"), Opt("#1C1C1E", "أسود"))

/** All the choices of the person, saved on the phone. */
class Cfg(context: Context, val overlay: Map<String, Any>? = null) {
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
    var clockColor by S("clock_color", "theme")
    var clockSize by I("clock_size", 100)
    var dial by S("dial", "numar")
    var analogDigital by B("analog_digital", false)
    var bothArrange by S("both_arrange", "auto")
    var bothDigital by S("both_digital", "digital")
    var cardsLayout by S("cards_layout", "auto")
    var sideSide by S("side_side", "end")
    var sideWidth by I("side_width", 48)
    var padding by I("padding", 12)
    var cardGap by I("card_gap", 6)
    var weatherSize by I("weather_size", 14)
    var maxCards by I("max_cards", 8)
    var clockAlign by S("clock_align", "center")
    var accentColor by S("accent_color", "theme")
    var corner by S("corner", "26")
    var textShadow by B("text_shadow", false)

    var textFont by S("text_font", "elmessiri")
    var digits by S("digits", "ar")
    var weekdaySize by I("weekday_size", 21)
    var gregSize by I("greg_size", 15)
    var hijriSize by I("hijri_size", 13)
    var cardScale by I("card_scale", 100)
    var dateFormat by S("date_format", "long")
    var hijriSuffix by B("hijri_suffix", true)
    var datePos by S("date_pos", "under")
    var textAlign by S("text_align", "center")
    var greeting by B("greeting", false)
    var customText by S("custom_text", "")
    var customSize by I("custom_size", 14)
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
    var cardAyah by B("card_ayah", false)
    var cardReminder by B("card_reminder", true)
    var cardMoon by B("card_moon", false)
    var cardForecast by B("card_forecast", false)
    var forecastDays by S("forecast_days", "5")
    var cardHourly by B("card_hourly", false)
    var units by S("units", "c")
    var showFeels by B("show_feels", false)
    var showHumidity by B("show_humidity", false)
    var showWind by B("show_wind", false)
    var motion by S("motion", "slide")
    var flipSeconds by S("flip_seconds", "8")

    var city by S("city", "fayoum")
    var method by S("method", "5")
    var hijriAdjust by I("hijri_adjust", 0)

    /** The theme, with the accent the person picked. */
    val themeObj: Theme get() {
        val t = THEMES.firstOrNull { it.key == theme } ?: THEMES[0]
        return if (accentColor == "theme") t else t.copy(accent = android.graphics.Color.parseColor(accentColor))
    }

    /** Saves a template: every key it names. */
    fun apply(values: Map<String, Any>) {
        val e = p.edit()
        values.forEach { (k, v) -> when (v) { is String -> e.putString(k, v); is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v) } }
        e.apply()
    }
    val cityObj: City get() = CITIES.firstOrNull { it.key == city } ?: CITIES[0]
    val zone: ZoneId get() = ZoneId.of(cityObj.zone)

    private class S(val k: String, val d: String) : ReadWriteProperty<Cfg, String> {
        override fun getValue(thisRef: Cfg, property: KProperty<*>) = thisRef.overlay?.get(k) as? String ?: thisRef.p.getString(k, d) ?: d
        override fun setValue(thisRef: Cfg, property: KProperty<*>, value: String) { thisRef.p.edit().putString(k, value).apply() }
    }
    private class B(val k: String, val d: Boolean) : ReadWriteProperty<Cfg, Boolean> {
        override fun getValue(thisRef: Cfg, property: KProperty<*>) = thisRef.overlay?.get(k) as? Boolean ?: thisRef.p.getBoolean(k, d)
        override fun setValue(thisRef: Cfg, property: KProperty<*>, value: Boolean) { thisRef.p.edit().putBoolean(k, value).apply() }
    }
    private class I(val k: String, val d: Int) : ReadWriteProperty<Cfg, Int> {
        override fun getValue(thisRef: Cfg, property: KProperty<*>) = thisRef.overlay?.get(k) as? Int ?: thisRef.p.getInt(k, d)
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

/** Ready-made templates: one tap sets the whole look, and everything stays editable. */
data class Template(val name: String, val note: String, val values: Map<String, Any>)

private val BASE: Map<String, Any> = mapOf(
    "accent_color" to "theme", "clock_color" to "theme", "clock_size" to 100, "clock_align" to "center", "corner" to "26",
    "text_shadow" to false, "seconds" to false, "pattern_alpha" to 14, "bg_alpha" to 100, "glass" to true,
    "show_weekday" to true, "show_greg" to true, "show_hijri" to true, "show_weather" to true, "show_buttons" to true,
    "weekday_size" to 21, "greg_size" to 15, "hijri_size" to 13, "date_pos" to "under", "text_align" to "center", "greeting" to false,
    "card_prayer" to true, "card_times" to false, "card_event" to true, "card_dhikr" to false, "card_ayah" to false,
    "card_moon" to false, "card_forecast" to false, "card_hourly" to false, "motion" to "slide", "flip_seconds" to "8",
    "cards_layout" to "auto", "padding" to 12, "card_gap" to 6, "analog_digital" to false, "weather_size" to 14, "max_cards" to 8,
)

val TEMPLATES = listOf(
    Template("فخامة ذهبية", "زجاج داكن وساعة المسيري", BASE + mapOf("theme" to "gold", "pattern" to "stars", "clock_style" to "digital", "clock_font" to "elmessiri", "text_font" to "arefruqaa", "hour_mode" to "12a")),
    Template("ليالي رمضان", "فوانيس وخط لاله‌زار", BASE + mapOf("theme" to "purple", "pattern" to "lantern", "clock_style" to "digital", "clock_font" to "lalezar", "text_font" to "rakkas", "hour_mode" to "12", "card_dhikr" to true, "card_ayah" to true, "motion" to "fade", "pattern_alpha" to 22)),
    Template("حديقة خضرا", "عقارب كلاسيك بالثواني", BASE + mapOf("theme" to "green", "pattern" to "geo", "clock_style" to "analog", "dial" to "numar", "seconds" to true, "text_font" to "amiri", "weekday_size" to 24, "hour_mode" to "12a", "card_times" to true)),
    Template("كوفي ليلي", "أسود وأرقام فوق بعض", BASE + mapOf("theme" to "black", "pattern" to "moon", "clock_style" to "stacked", "clock_font" to "kufam", "text_font" to "notokufi", "clock_color" to "#FFC857", "hour_mode" to "12", "card_moon" to true, "corner" to "40")),
    Template("زجاج شفاف", "على الخلفية مباشرة", BASE + mapOf("theme" to "clear", "pattern" to "none", "clock_style" to "digital", "clock_font" to "cairolight", "text_font" to "tajawal", "hour_mode" to "12", "text_shadow" to true, "show_buttons" to false)),
    Template("أبيض بسيط", "هادي ونضيف", BASE + mapOf("theme" to "white", "pattern" to "none", "glass" to false, "clock_style" to "digital", "clock_font" to "light", "text_font" to "cairo", "hour_mode" to "12a", "motion" to "none", "card_event" to false)),
    Template("رملي تراثي", "رقعة على ورق قديم", BASE + mapOf("theme" to "sand", "pattern" to "geo", "clock_style" to "digital", "clock_font" to "arefruqaa", "text_font" to "alkalami", "hour_mode" to "12", "corner" to "14", "card_ayah" to true)),
    Template("طقس كحلي", "توقعات الأيام والساعات", BASE + mapOf("theme" to "navy", "pattern" to "none", "clock_style" to "digital", "clock_font" to "changa", "text_font" to "tajawal", "hour_mode" to "12a", "card_forecast" to true, "card_hourly" to true, "show_humidity" to true, "show_wind" to true)),
    Template("فيروزي مرح", "خط مرحى وحركة تكبير", BASE + mapOf("theme" to "teal", "pattern" to "stars", "clock_style" to "digital", "clock_font" to "marhey", "text_font" to "lemonada", "hour_mode" to "12", "motion" to "zoom", "card_dhikr" to true)),
    Template("مخطوطة", "شهرزاد وعقارب بسيطة", BASE + mapOf("theme" to "gold", "pattern" to "geo", "clock_style" to "analog", "dial" to "roman", "seconds" to true, "text_font" to "scheherazade", "weekday_size" to 26, "accent_color" to "#F2B5D4", "card_ayah" to true)),
    Template("نيون", "أسود ولون سماوي", BASE + mapOf("theme" to "black", "pattern" to "geo", "clock_style" to "digital", "clock_font" to "blaka", "text_font" to "blaka", "accent_color" to "#4DD0E1", "clock_color" to "#4DD0E1", "hour_mode" to "12", "pattern_alpha" to 20, "corner" to "0")),
    Template("عقارب وأرقام", "ساعة عقارب بالأرقام والكروت جنبها", BASE + mapOf("theme" to "navy", "pattern" to "stars", "clock_style" to "analog", "dial" to "numen", "seconds" to true, "analog_digital" to true, "text_font" to "cairo", "cards_layout" to "side", "card_event" to true, "card_prayer" to true)),
    Template("عقارب ورقمي", "الساعتين مع بعض جنب بعض", BASE + mapOf("theme" to "gold", "pattern" to "geo", "clock_style" to "both", "dial" to "numar", "seconds" to true, "both_arrange" to "auto", "both_digital" to "split", "clock_font" to "elmessiri", "text_font" to "arefruqaa", "hour_mode" to "12a")),
    Template("مربعات", "ساعة مربعات وكروت جنب بعض", BASE + mapOf("theme" to "teal", "pattern" to "none", "clock_style" to "boxes", "clock_font" to "kufam", "text_font" to "tajawal", "hour_mode" to "12", "cards_layout" to "grid", "card_times" to false)),
    Template("الساعة بس", "ساعة كبيرة وتاريخ", BASE + mapOf("theme" to "navy", "pattern" to "moon", "clock_style" to "digital", "clock_font" to "reemkufi", "text_font" to "reemkufi", "hour_mode" to "12", "card_prayer" to false, "card_event" to false, "show_greg" to false)),
)
