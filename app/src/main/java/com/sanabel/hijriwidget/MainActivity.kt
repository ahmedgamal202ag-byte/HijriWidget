package com.sanabel.hijriwidget

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The settings of the widget: templates, tabs of options, reminders, and a live preview at the top. */
class MainActivity : Activity() {
    private lateinit var cfg: Cfg
    private lateinit var previewBox: FrameLayout
    private lateinit var tabBox: FrameLayout
    private val tabs = linkedMapOf<String, LinearLayout>()
    private val main = Handler(Looper.getMainLooper())
    private var size = 1 // 0 small, 1 wide, 2 large
    private val sizes = listOf(Pair(170, 170), Pair(340, 190), Pair(340, 330))
    private var templatesDrawn = false
    private lateinit var reminderList: LinearLayout

    private val bg = Color.parseColor("#12100E")
    private val panel = Color.parseColor("#1E1B18")
    private val ink = Color.parseColor("#F2EEE8")
    private val soft = Color.parseColor("#A79E92")
    private val gold = Color.parseColor("#E2B24E")
    private val onGold = Color.parseColor("#2A1E08")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val screenDp get() = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Cfg(this)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        Digits.arabic = cfg.digits == "ar"

        // Opened while placing a widget: say yes at once, so the widget stays.
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        root.addView(TextView(this).apply {
            text = "ودجت الساعة والتاريخ الهجري"
            textSize = 20f; setTypeface(typeface, Typeface.BOLD); setTextColor(ink)
            setPadding(dp(20), dp(16), dp(20), dp(4))
        })

        // The preview, on a backdrop like a wallpaper, and the sizes to try.
        val holder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A4A6B"), Color.parseColor("#6B4A5E"), Color.parseColor("#2E5A55"))).apply { cornerRadius = dp(22).toFloat() }
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        previewBox = FrameLayout(this)
        holder.addView(previewBox)
        root.addView(holder, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(14), dp(6), dp(14), dp(4)) })
        root.addView(chips(listOf(Opt("0", "صغير"), Opt("1", "عريض"), Opt("2", "كبير")), { size.toString() }) { size = it.toInt() }.apply { setPadding(dp(14), 0, dp(14), 0) })

        // The tabs.
        val tabNames = listOf(Opt("templates", "قوالب جاهزة"), Opt("look", "الشكل"), Opt("clock", "الساعة"), Opt("date", "التاريخ والخطوط"),
            Opt("sizes", "المقاسات"), Opt("cards", "الكروت"), Opt("weather", "الطقس"), Opt("remind", "التذكيرات"), Opt("place", "المكان"))
        var current = intent?.getStringExtra("tab") ?: "templates"
        tabNames.forEach { tabs[it.key] = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(4), dp(14), dp(24)) } }
        tabBox = FrameLayout(this)
        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun showTab() {
            tabRow.removeAllViews()
            tabNames.forEach { o ->
                tabRow.addView(TextView(this).apply {
                    text = o.name; textSize = 15f; gravity = Gravity.CENTER
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(if (o.key == current) gold else soft)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    background = if (o.key == current) GradientDrawable().apply { setColor(panel); cornerRadius = dp(14).toFloat() } else null
                    setOnClickListener { current = o.key; showTab() }
                })
            }
            tabBox.removeAllViews()
            tabBox.addView(tabs[current])
            if (current == "templates") drawTemplates()
            if (current == "remind") drawReminders()
        }
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(tabRow); setPadding(dp(8), dp(6), dp(8), 0) })
        root.addView(ScrollView(this).apply { addView(tabBox) }, LinearLayout.LayoutParams(-1, 0, 1f))

        buildTabs()

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), dp(8), dp(14), dp(14)) }
        bar.addView(button("ضيف ودجت للشاشة", true) { pin() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
        bar.addView(button("تم", false) { finish() }, LinearLayout.LayoutParams(dp(96), dp(48)))
        root.addView(bar)

        setContentView(root)
        showTab()
        refresh(false)
        Thread { HijriWidget.fetch(applicationContext, false); main.post { showPreview() } }.start()
    }

    private fun buildTabs() {
        tabs["look"]!!.apply {
            addView(label("الثيم"))
            addView(themeChips())
            addView(label("لون مميز (الهجري والزخرفة والحلقة)"))
            addView(colorChips({ cfg.accentColor }) { cfg.accentColor = it })
            addView(slider("شفافية الخلفية", 0, 100, "٪", { cfg.bgAlpha }) { cfg.bgAlpha = it })
            addView(label("الحواف"))
            addView(chips(CORNERS, { cfg.corner }) { cfg.corner = it })
            addView(label("الزخرفة"))
            addView(chips(PATTERNS, { cfg.pattern }) { cfg.pattern = it })
            addView(slider("وضوح الزخرفة", 4, 40, "٪", { cfg.patternAlpha }) { cfg.patternAlpha = it })
            addView(toggle("كارت زجاجي ورا الساعة", { cfg.glass }) { cfg.glass = it })
            addView(toggle("ظل للكلام", { cfg.textShadow }) { cfg.textShadow = it })
            addView(toggle("زراير التحديث والإعدادات", { cfg.showButtons }) { cfg.showButtons = it })
        }
        tabs["clock"]!!.apply {
            addView(label("شكل الساعة"))
            addView(chips(CLOCK_STYLES, { cfg.clockStyle }) { cfg.clockStyle = it })
            addView(label("وش ساعة العقارب"))
            addView(chips(DIALS, { cfg.dial }) { cfg.dial = it; if (cfg.clockStyle != "analog") cfg.clockStyle = "analog" })
            addView(toggle("ساعة رقمية صغيرة تحت العقارب", { cfg.analogDigital }) { cfg.analogDigital = it })
            addView(label("لما تختار «عقارب + أرقام مع بعض»: ترتيبهم"))
            addView(chips(BOTH_ARRANGE, { cfg.bothArrange }) { cfg.bothArrange = it; cfg.clockStyle = "both" })
            addView(label("وشكل الأرقام اللي جنب العقارب"))
            addView(chips(BOTH_DIGITAL, { cfg.bothDigital }) { cfg.bothDigital = it; cfg.clockStyle = "both" })
            addView(label("خط الساعة الرقمية"))
            addView(fontChips(CLOCK_FONTS, { cfg.clockFont }) { cfg.clockFont = it })
            addView(label("لون الساعة"))
            addView(colorChips({ cfg.clockColor }) { cfg.clockColor = it })
            addView(label("مكانها"))
            addView(chips(ALIGNS, { cfg.clockAlign }) { cfg.clockAlign = it })
            addView(label("النظام"))
            addView(chips(HOUR_MODES, { cfg.hourMode }) { cfg.hourMode = it })
            addView(toggle("الثواني (بتتحرك)", { cfg.seconds }) { cfg.seconds = it })
        }
        tabs["date"]!!.apply {
            addView(label("خط التاريخ والكلام"))
            addView(fontChips(TEXT_FONTS, { cfg.textFont }) { cfg.textFont = it })
            addView(label("شكل التاريخ"))
            addView(chips(DATE_FORMATS, { cfg.dateFormat }) { cfg.dateFormat = it })
            addView(label("مكان التاريخ"))
            addView(chips(DATE_POS, { cfg.datePos }) { cfg.datePos = it })
            addView(label("محاذاة الكلام"))
            addView(chips(ALIGNS, { cfg.textAlign }) { cfg.textAlign = it })
            addView(label("الأرقام"))
            addView(chips(DIGITS, { cfg.digits }) { cfg.digits = it })
            addView(toggle("صباح الخير / مساء الخير", { cfg.greeting }) { cfg.greeting = it })
            addView(toggle("اسم اليوم", { cfg.showWeekday }) { cfg.showWeekday = it })
            addView(toggle("التاريخ الميلادي", { cfg.showGreg }) { cfg.showGreg = it })
            addView(toggle("التاريخ الهجري", { cfg.showHijri }) { cfg.showHijri = it })
            addView(toggle("علامة «هـ» بعد الهجري", { cfg.hijriSuffix }) { cfg.hijriSuffix = it })
            addView(label("سطر من عندك (اسمك، اسم الشغل، جملة)"))
            addView(EditText(this@MainActivity).apply {
                setText(cfg.customText); setTextColor(ink); setHintTextColor(soft); hint = "مثلاً: سنابل لتصنيع الأعلاف"
                background = GradientDrawable().apply { setColor(panel); cornerRadius = dp(14).toFloat() }
                setPadding(dp(14), dp(12), dp(14), dp(12)); maxLines = 1
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: Editable?) { cfg.customText = s?.toString()?.take(60) ?: ""; refresh(false) }
                })
            })
        }
        tabs["sizes"]!!.apply {
            addView(note("الضغط على الودجت: الساعة بتفتح المنبه، والتاريخ والمناسبات بتفتح التقويم، والطقس بيفتح برنامج الطقس، والتذكير بيفتح التذكيرات."))
            addView(note("حرّك أي مؤشر وشوف التغيير في المعاينة فوق على طول."))
            addView(slider("حجم الساعة", 40, 100, "٪", { cfg.clockSize }) { cfg.clockSize = it })
            addView(slider("حجم اسم اليوم", 12, 40, "", { cfg.weekdaySize }) { cfg.weekdaySize = it })
            addView(slider("حجم التاريخ الميلادي", 10, 32, "", { cfg.gregSize }) { cfg.gregSize = it })
            addView(slider("حجم التاريخ الهجري", 10, 32, "", { cfg.hijriSize }) { cfg.hijriSize = it })
            addView(slider("حجم السطر بتاعك", 10, 32, "", { cfg.customSize }) { cfg.customSize = it })
            addView(slider("حجم الكروت وكلامها", 70, 140, "٪", { cfg.cardScale }) { cfg.cardScale = it })
            addView(slider("حجم الطقس فوق", 10, 22, "", { cfg.weatherSize }) { cfg.weatherSize = it })
            addView(slider("عرض الكروت اللي على الجنب", 30, 65, "٪", { cfg.sideWidth }) { cfg.sideWidth = it })
            addView(slider("المسافة بين الكروت", 0, 16, "", { cfg.cardGap }) { cfg.cardGap = it })
            addView(slider("الهامش حوالين الودجت", 4, 24, "", { cfg.padding }) { cfg.padding = it })
            addView(slider("أقصى عدد كروت", 1, 8, "", { cfg.maxCards }) { cfg.maxCards = it })
        }
        tabs["cards"]!!.apply {
            addView(label("مكان الكروت"))
            addView(chips(CARD_LAYOUTS, { cfg.cardsLayout }) { cfg.cardsLayout = it })
            addView(label("لو على الجنب، يبقوا في أنهي ناحية"))
            addView(chips(SIDES, { cfg.sideSide }) { cfg.sideSide = it })
            addView(note("«تلقائي» بيحط الكروت في المكان الفاضي: على جنب الساعة لو الودجت عريض وقصير، وجنب بعض تحتها لو عريض وطويل، وتحت بعض لو ضيق. وأول كارت دايمًا على اليمين."))
            addView(note("الكروت بتظهر تحت الساعة. لو المساحة صغيرة بيظهر اللي يكفي، ولو الحركة شغالة بيتقلبوا واحد ورا التاني."))
            addView(toggle("التذكير الجاي", { cfg.cardReminder }) { cfg.cardReminder = it })
            addView(toggle("الصلاة الجاية والعد التنازلي", { cfg.cardPrayer }) { cfg.cardPrayer = it })
            addView(toggle("مواعيد الصلاة كلها", { cfg.cardTimes }) { cfg.cardTimes = it })
            addView(toggle("العد للمناسبات", { cfg.cardEvent }) { cfg.cardEvent = it })
            addView(label("أنهي مناسبة"))
            addView(chips(EVENT_MODES, { cfg.eventMode }) { cfg.eventMode = it })
            addView(label("يظهر إمتى"))
            addView(chips(EVENT_WITHIN, { cfg.eventWithin }) { cfg.eventWithin = it })
            addView(note("«رمضان بس» مع «قبلها بـ٦٠ يوم»: العد بيختفي بعد رمضان ويرجع قبل رمضان الجاي بـ٦٠ يوم. وفي رمضان بيكتب «اليوم كام من رمضان»."))
            addView(toggle("توقعات الطقس للأيام", { cfg.cardForecast }) { cfg.cardForecast = it })
            addView(toggle("الطقس بالساعة", { cfg.cardHourly }) { cfg.cardHourly = it })
            addView(toggle("القمر النهارده", { cfg.cardMoon }) { cfg.cardMoon = it })
            addView(toggle("آية اليوم", { cfg.cardAyah }) { cfg.cardAyah = it })
            addView(toggle("ذكر بيتغير كل ساعة", { cfg.cardDhikr }) { cfg.cardDhikr = it })
            addView(label("حركة الكروت"))
            addView(chips(MOTIONS, { cfg.motion }) { cfg.motion = it })
            addView(label("تتقلب كل"))
            addView(chips(FLIP_SECONDS, { cfg.flipSeconds }) { cfg.flipSeconds = it })
        }
        tabs["weather"]!!.apply {
            addView(toggle("الطقس فوق", { cfg.showWeather }) { cfg.showWeather = it })
            addView(toggle("درجة الحرارة المحسوسة", { cfg.showFeels }) { cfg.showFeels = it })
            addView(toggle("الرطوبة", { cfg.showHumidity }) { cfg.showHumidity = it })
            addView(toggle("سرعة الرياح", { cfg.showWind }) { cfg.showWind = it })
            addView(toggle("كارت توقعات الأيام", { cfg.cardForecast }) { cfg.cardForecast = it })
            addView(label("عدد الأيام"))
            addView(chips(FORECAST_DAYS, { cfg.forecastDays }) { cfg.forecastDays = it })
            addView(toggle("كارت الطقس بالساعة", { cfg.cardHourly }) { cfg.cardHourly = it })
            addView(label("الوحدة"))
            addView(chips(UNITS, { cfg.units }, true) { cfg.units = it })
        }
        tabs["remind"]!!.apply {
            addView(note("تذكير لمهمة في يوم وساعة، مرة واحدة أو بيتكرر. «منبه» بيرن وبيفتح الشاشة زي المنبه، والعادي بيطلع إشعار بس."))
            addView(button("＋ تذكير جديد", true) { editReminder(null) }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(8); bottomMargin = dp(8) })
            reminderList = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            addView(reminderList)
        }
        tabs["place"]!!.apply {
            addView(label("المدينة"))
            addView(chips(CITIES.map { Opt(it.key, it.name) }, { cfg.city }, true) { cfg.city = it })
            addView(label("طريقة حساب المواقيت"))
            addView(chips(METHODS, { cfg.method }, true) { cfg.method = it })
            addView(stepper())
        }
    }

    // ——— Templates.

    private fun useTemplate(tp: Template) {
        cfg.apply(tp.values)
        HijriWidget.renderAll(applicationContext)
        Toast.makeText(this, "اتطبّق «" + tp.name + "» على الودجت", Toast.LENGTH_SHORT).show()
        recreate()
    }

    private fun drawTemplates() {
        if (templatesDrawn) return
        templatesDrawn = true
        val box = tabs["templates"]!!
        box.addView(note("اختار قالب وبعدين عدّل فيه زي ما تحب من التابات التانية."))
        val w = (screenDp - 60).coerceAtMost(360)
        TEMPLATES.forEach { tp ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { setColor(panel); cornerRadius = dp(20).toFloat() }
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@MainActivity).apply { text = tp.name; textSize = 17f; setTypeface(typeface, Typeface.BOLD); setTextColor(ink) })
                addView(TextView(this@MainActivity).apply { text = tp.note; textSize = 13f; setTextColor(soft) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(button("استخدمه", true) { useTemplate(tp) }, LinearLayout.LayoutParams(dp(100), dp(42)))
            card.addView(head)
            val frame = FrameLayout(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A4A6B"), Color.parseColor("#6B4A5E"))).apply { cornerRadius = dp(16).toFloat() }
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            try {
                val rv = Render(this, w, 180, tp.values).build(System.currentTimeMillis(), preview = true)
                frame.addView(rv.apply(this, frame), FrameLayout.LayoutParams(dp(w), dp(180)).apply { gravity = Gravity.CENTER })
            } catch (e: Exception) { }
            card.addView(frame, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            card.setOnClickListener { useTemplate(tp) }
            box.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
        // The template previews set the digits of the overlay; put back the person's own.
        Digits.arabic = cfg.digits == "ar"
    }

    // ——— Reminders.

    private fun whenText(r: Reminder): String {
        val now = System.currentTimeMillis()
        val next = Reminders.nextTime(r, now)
        val z = Instant.ofEpochMilli(next ?: r.at).atZone(ZoneId.systemDefault())
        val rep = REPEATS.firstOrNull { it.key == r.repeat }?.name ?: ""
        return WEEKDAYS[z.dayOfWeek.value - 1] + " " + ar(z.dayOfMonth) + " " + GREG_MONTHS[z.monthValue - 1] + " · " +
            clockText("%02d:%02d".format(z.hour, z.minute), cfg.hourMode == "24") + " · " + rep +
            (if (r.alarm) " · منبه" else "") + (if (next == null && r.on) " · خلص" else "")
    }

    private fun drawReminders() {
        reminderList.removeAllViews()
        val now = System.currentTimeMillis()
        val list = Reminders.all(this).sortedBy { Reminders.nextTime(it, now) ?: Long.MAX_VALUE }
        if (list.isEmpty()) reminderList.addView(note("مفيش تذكيرات لسه."))
        list.forEach { r ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { setColor(panel); cornerRadius = dp(16).toFloat() }
                setPadding(dp(14), dp(10), dp(8), dp(10))
                setOnClickListener { editReminder(r) }
            }
            row.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@MainActivity).apply { text = (if (r.alarm) "⏰ " else "🔔 ") + r.title; textSize = 16f; setTypeface(typeface, Typeface.BOLD); setTextColor(if (r.on) ink else soft) })
                addView(TextView(this@MainActivity).apply { text = whenText(r); textSize = 13f; setTextColor(soft) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Switch(this).apply {
                isChecked = r.on
                setOnCheckedChangeListener { _, on -> Reminders.put(this@MainActivity, r.copy(on = on)); HijriWidget.renderAll(applicationContext); refresh(false); main.post { drawReminders() } }
            })
            row.addView(TextView(this).apply {
                text = "✕"; textSize = 18f; setTextColor(soft); gravity = Gravity.CENTER
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity, AlertDialog.THEME_DEVICE_DEFAULT_DARK).setMessage("تمسح «" + r.title + "»؟")
                        .setPositiveButton("امسح") { _, _ -> Reminders.remove(this@MainActivity, r.id); HijriWidget.renderAll(applicationContext); refresh(false); drawReminders() }
                        .setNegativeButton("لأ", null).show()
                }
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            reminderList.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        // What the phone must allow for reminders to show and ring.
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            reminderList.addView(button("اسمح بالإشعارات عشان التذكير يظهر", false) { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 5) },
                LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8) })
        if (Build.VERSION.SDK_INT >= 34 && list.any { it.alarm } && !getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
            reminderList.addView(button("اسمح للمنبه يفتح الشاشة كاملة", false) {
                try { startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName"))) } catch (e: Exception) { }
            }, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8) })
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        drawReminders()
    }

    override fun onResume() {
        super.onResume()
        if (::reminderList.isInitialized) drawReminders()
    }

    private fun editReminder(old: Reminder?) {
        val start = old?.let { Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).toLocalDateTime() }
            ?: LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)
        var date = start.toLocalDate()
        var time = start.toLocalTime()
        var repeat = old?.repeat ?: "none"
        var alarm = old?.alarm ?: true

        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(12), dp(18), dp(4)); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val title = EditText(this).apply {
            setText(old?.title ?: ""); hint = "المهمة، مثلاً: أكلم المورد"; setTextColor(ink); setHintTextColor(soft)
            background = GradientDrawable().apply { setColor(panel); cornerRadius = dp(14).toFloat() }
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        box.addView(title)
        val dateBtn = button("", false) {}
        val timeBtn = button("", false) {}
        fun show() {
            dateBtn.text = "📅  " + WEEKDAYS[date.dayOfWeek.value - 1] + " " + ar(date.dayOfMonth) + " " + GREG_MONTHS[date.monthValue - 1] + " " + ar(date.year)
            timeBtn.text = "🕒  " + clockText("%02d:%02d".format(time.hour, time.minute), cfg.hourMode == "24")
        }
        show()
        dateBtn.setOnClickListener { DatePickerDialog(this, { _, y, m, d -> date = java.time.LocalDate.of(y, m + 1, d); show() }, date.year, date.monthValue - 1, date.dayOfMonth).show() }
        timeBtn.setOnClickListener { TimePickerDialog(this, { _, h, m -> time = java.time.LocalTime.of(h, m); show() }, time.hour, time.minute, cfg.hourMode == "24").show() }
        box.addView(dateBtn, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
        box.addView(timeBtn, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        box.addView(label("التكرار"))
        box.addView(chipsLocal(REPEATS, { repeat }) { repeat = it })
        box.addView(toggleLocal("منبه بيرن (مش إشعار بس)", alarm) { alarm = it })

        val d = AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle(if (old == null) "تذكير جديد" else "تعديل التذكير")
            .setView(box)
            .setPositiveButton("حفظ", null)
            .setNegativeButton("إلغاء", null)
            .create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = title.text.toString().trim()
                if (name.isEmpty()) { title.error = "اكتب المهمة"; return@setOnClickListener }
                val at = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (repeat == "none" && at <= System.currentTimeMillis()) { Toast.makeText(this, "الوقت ده عدّى، اختار وقت جاي", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                Reminders.put(this, Reminder(old?.id ?: System.currentTimeMillis(), name, at, repeat, alarm, true))
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 5)
                HijriWidget.renderAll(applicationContext)
                refresh(false)
                drawReminders()
                d.dismiss()
            }
        }
        d.show()
    }

    // ——— Drawing the preview and pushing to the Home screen.

    private var refetchSoon = false
    private val push = Runnable {
        if (refetchSoon) {
            refetchSoon = false
            Thread { HijriWidget.fetch(applicationContext, true); main.post { showPreview() } }.start()
        } else HijriWidget.renderAll(applicationContext)
    }

    private fun refresh(refetch: Boolean) {
        showPreview()
        if (refetch) refetchSoon = true
        main.removeCallbacks(push)
        main.postDelayed(push, 350)
    }

    private fun showPreview() {
        val (w, h) = sizes[size]
        val pw = minOf(w, screenDp - 48)
        try {
            val views = Render(this, pw, h).build(System.currentTimeMillis(), preview = true)
            val v = views.apply(this, previewBox)
            previewBox.removeAllViews()
            previewBox.addView(v, FrameLayout.LayoutParams(dp(pw), dp(h)))
        } catch (e: Exception) {
            previewBox.removeAllViews()
            previewBox.addView(TextView(this).apply { text = "مش قادر أعرض المعاينة: " + e.message; setTextColor(ink) })
        }
    }

    private fun pin() {
        val m = AppWidgetManager.getInstance(this)
        if (m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(ComponentName(this, HijriWidget::class.java), null, null)
        else Toast.makeText(this, "دوس مطوّل على الشاشة الرئيسية ← الأدوات ← التاريخ الهجري", Toast.LENGTH_LONG).show()
    }

    // ——— Small parts of the screen.

    private fun label(text: String) = TextView(this).apply {
        this.text = text; textSize = 14f; setTextColor(soft); setPadding(dp(4), dp(12), dp(4), dp(6))
    }

    private fun note(text: String) = TextView(this).apply {
        this.text = text; textSize = 13f; setTextColor(soft); setPadding(dp(6), dp(10), dp(6), dp(4))
    }

    private fun pillBg(on: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(20).toFloat()
        setColor(if (on) gold else panel)
        if (!on) setStroke(dp(1), Color.parseColor("#3A352F"))
    }

    private fun chip(text: String, on: Boolean, face: Typeface? = null, dot: GradientDrawable? = null) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(if (on) onGold else ink)
        if (face != null) typeface = face else setTypeface(typeface, Typeface.BOLD)
        background = pillBg(on)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        minHeight = dp(40)
        if (dot != null) { setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null); compoundDrawablePadding = dp(8) }
    }

    private fun row(build: (LinearLayout) -> Unit): View {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        build(r)
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(r) }
    }

    /** A row of choices; the chosen one is gold. */
    private fun chipsLocal(opts: List<Opt>, get: () -> String, set: (String) -> Unit): View = row { r ->
        fun draw() {
            r.removeAllViews()
            opts.forEach { o ->
                r.addView(chip(o.name, o.key == get()).apply { setOnClickListener { set(o.key); draw() } },
                    LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
    }

    private fun chips(opts: List<Opt>, get: () -> String, refetch: Boolean = false, set: (String) -> Unit): View =
        chipsLocal(opts, get) { set(it); refresh(refetch) }

    private fun dotOf(fill: IntArray, stroke: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        colors = if (fill.size > 1) fill else intArrayOf(fill[0], fill[0])
        setStroke(dp(3), stroke)
        setSize(dp(20), dp(20))
    }

    private fun themeChips(): View = row { r ->
        fun draw() {
            r.removeAllViews()
            val grey = Color.parseColor("#55888888")
            THEMES.forEach { th ->
                r.addView(chip(th.name, th.key == cfg.theme, dot = dotOf(intArrayOf(if (th.top == 0) grey else th.top, if (th.bottom == 0) grey else th.bottom), th.accent)).apply {
                    setOnClickListener { cfg.theme = th.key; draw(); refresh(false) }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
    }

    private fun colorChips(get: () -> String, set: (String) -> Unit): View = row { r ->
        fun draw() {
            r.removeAllViews()
            PALETTE.forEach { o ->
                val dot = if (o.key == "theme") null else dotOf(intArrayOf(Color.parseColor(o.key)), Color.parseColor("#55FFFFFF"))
                r.addView(chip(o.name, o.key == get(), dot = dot).apply { setOnClickListener { set(o.key); draw(); refresh(false) } },
                    LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
    }

    /** Fonts, each written in itself. */
    private fun fontChips(fonts: List<FontOpt>, get: () -> String, set: (String) -> Unit): View = row { r ->
        fun draw() {
            r.removeAllViews()
            fonts.forEach { f ->
                r.addView(chip(f.name + "  " + ar(12) + ":" + ar(45), f.key == get(), typefaceOf(this, f)).apply {
                    textSize = 17f
                    setOnClickListener { set(f.key); draw(); refresh(false) }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
    }

    private fun toggleLocal(text: String, value: Boolean, set: (Boolean) -> Unit): View {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(4)); minimumHeight = dp(48) }
        r.addView(TextView(this).apply { this.text = text; textSize = 15f; setTextColor(ink) }, LinearLayout.LayoutParams(0, -2, 1f))
        val sw = Switch(this).apply { isChecked = value }
        sw.setOnCheckedChangeListener { _, on -> set(on) }
        r.addView(sw)
        r.setOnClickListener { sw.toggle() }
        return r
    }

    private fun toggle(text: String, get: () -> Boolean, set: (Boolean) -> Unit): View = toggleLocal(text, get()) { set(it); refresh(false) }

    private fun slider(text: String, min: Int, max: Int, unit: String, get: () -> Int, set: (Int) -> Unit): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(10), dp(4), 0) }
        val title = TextView(this).apply { textSize = 14f; setTextColor(soft) }
        fun show(v: Int) { title.text = text + ": " + ar(v) + unit }
        show(get())
        box.addView(title)
        box.addView(SeekBar(this).apply {
            this.max = max - min
            progress = get() - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) { if (fromUser) { set(value + min); show(value + min); refresh(false) } }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }, LinearLayout.LayoutParams(-1, dp(40)))
        return box
    }

    /** One or two days more or less for the hijri date. */
    private fun stepper(): View {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(12), dp(4), dp(4)) }
        r.addView(TextView(this).apply { text = "تصحيح التاريخ الهجري"; textSize = 15f; setTextColor(ink) }, LinearLayout.LayoutParams(0, -2, 1f))
        val value = TextView(this).apply { textSize = 16f; setTextColor(ink); gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD) }
        fun show() { val a = cfg.hijriAdjust; value.text = if (a == 0) "بدون" else (if (a > 0) "+" else "−") + ar(Math.abs(a)) + " يوم" }
        show()
        r.addView(chip("−", false).apply { setOnClickListener { if (cfg.hijriAdjust > -2) { cfg.hijriAdjust -= 1; show(); refresh(false) } } }, LinearLayout.LayoutParams(dp(48), dp(44)))
        r.addView(value, LinearLayout.LayoutParams(dp(88), -2))
        r.addView(chip("+", false).apply { setOnClickListener { if (cfg.hijriAdjust < 2) { cfg.hijriAdjust += 1; show(); refresh(false) } } }, LinearLayout.LayoutParams(dp(48), dp(44)))
        return r
    }

    private fun button(text: String, primary: Boolean, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 16f
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (primary) onGold else ink)
        background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(if (primary) gold else panel) }
        setOnClickListener { onClick() }
    }
}
