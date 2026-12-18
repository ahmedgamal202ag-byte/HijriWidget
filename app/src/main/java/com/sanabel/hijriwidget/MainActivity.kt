package com.sanabel.hijriwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** The settings of the widget, with a live preview at the top. */
class MainActivity : Activity() {
    private lateinit var cfg: Cfg
    private lateinit var previewBox: FrameLayout
    private lateinit var previewHolder: LinearLayout
    private val main = Handler(Looper.getMainLooper())
    private var size = 1 // 0 small, 1 wide, 2 large
    private val sizes = listOf(Pair(170, 170), Pair(340, 190), Pair(340, 330))

    private val bg = Color.parseColor("#12100E")
    private val panel = Color.parseColor("#1E1B18")
    private val ink = Color.parseColor("#F2EEE8")
    private val soft = Color.parseColor("#A79E92")
    private val gold = Color.parseColor("#E2B24E")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Cfg(this)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        // Opened while placing a widget: say yes at once, so the widget stays.
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(TextView(this).apply {
            text = "إعدادات الودجت"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ink)
            setPadding(dp(20), dp(18), dp(20), dp(6))
        })

        // The preview, on a backdrop like a wallpaper, and the sizes to try.
        previewHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A4A6B"), Color.parseColor("#6B4A5E"), Color.parseColor("#2E5A55"))).apply { cornerRadius = dp(22).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        previewBox = FrameLayout(this)
        previewHolder.addView(previewBox)
        root.addView(previewHolder, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(14), dp(6), dp(14), dp(4)) })
        root.addView(chips(listOf(Opt("0", "صغير"), Opt("1", "عريض"), Opt("2", "كبير")), { size.toString() }) { size = it.toInt() }.apply { setPadding(dp(14), 0, dp(14), 0) })

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(14), dp(24)) }
        val scroll = ScrollView(this).apply { addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // The look.
        list.addView(section("الألوان والخلفية"))
        list.addView(label("الثيم"))
        list.addView(themeChips())
        list.addView(slider("شفافية الخلفية", 0, 100, { cfg.bgAlpha }) { cfg.bgAlpha = it })
        list.addView(label("الزخرفة"))
        list.addView(chips(PATTERNS, { cfg.pattern }) { cfg.pattern = it })
        list.addView(slider("وضوح الزخرفة", 4, 40, { cfg.patternAlpha }) { cfg.patternAlpha = it })
        list.addView(toggle("كارت زجاجي ورا الساعة", { cfg.glass }) { cfg.glass = it })

        list.addView(section("الساعة"))
        list.addView(label("شكل الساعة"))
        list.addView(chips(CLOCK_STYLES, { cfg.clockStyle }) { cfg.clockStyle = it })
        list.addView(label("خط الساعة"))
        list.addView(fontChips(CLOCK_FONTS, { cfg.clockFont }) { cfg.clockFont = it })
        list.addView(label("النظام"))
        list.addView(chips(HOUR_MODES, { cfg.hourMode }) { cfg.hourMode = it })
        list.addView(toggle("الثواني (بتتحرك)", { cfg.seconds }) { cfg.seconds = it })
        list.addView(toggle("الساعة بلون الثيم الذهبي", { cfg.clockAccent }) { cfg.clockAccent = it })

        list.addView(section("التاريخ والكلام"))
        list.addView(label("خط التاريخ"))
        list.addView(fontChips(TEXT_FONTS, { cfg.textFont }) { cfg.textFont = it })
        list.addView(label("حجم التاريخ"))
        list.addView(chips(DATE_SIZES, { cfg.dateSize }) { cfg.dateSize = it })
        list.addView(label("الأرقام"))
        list.addView(chips(DIGITS, { cfg.digits }) { cfg.digits = it })
        list.addView(toggle("اسم اليوم", { cfg.showWeekday }) { cfg.showWeekday = it })
        list.addView(toggle("التاريخ الميلادي", { cfg.showGreg }) { cfg.showGreg = it })
        list.addView(toggle("التاريخ الهجري", { cfg.showHijri }) { cfg.showHijri = it })
        list.addView(toggle("الطقس ودرجة الحرارة", { cfg.showWeather }) { cfg.showWeather = it })
        list.addView(toggle("زراير التحديث والإعدادات", { cfg.showButtons }) { cfg.showButtons = it })

        list.addView(section("الكروت اللي تحت"))
        list.addView(toggle("الصلاة الجاية والعد التنازلي", { cfg.cardPrayer }) { cfg.cardPrayer = it })
        list.addView(toggle("مواعيد الصلاة كلها", { cfg.cardTimes }) { cfg.cardTimes = it })
        list.addView(toggle("العد للمناسبات (رمضان والأعياد)", { cfg.cardEvent }) { cfg.cardEvent = it })
        list.addView(label("أنهي مناسبة"))
        list.addView(chips(EVENT_MODES, { cfg.eventMode }) { cfg.eventMode = it })
        list.addView(label("يظهر إمتى"))
        list.addView(chips(EVENT_WITHIN, { cfg.eventWithin }) { cfg.eventWithin = it })
        list.addView(note("لو اخترت «رمضان بس» و«قبلها بـ٦٠ يوم»: العد بيختفي بعد رمضان، ويرجع لما يفضل ٦٠ يوم على رمضان الجاي. وفي رمضان نفسه بيكتب «اليوم كام من رمضان»."))
        list.addView(toggle("ذكر بيتغير كل ساعة", { cfg.cardDhikr }) { cfg.cardDhikr = it })
        list.addView(label("حركة الكروت"))
        list.addView(chips(MOTIONS, { cfg.motion }) { cfg.motion = it })
        list.addView(label("تتقلب كل"))
        list.addView(chips(FLIP_SECONDS, { cfg.flipSeconds }) { cfg.flipSeconds = it })

        list.addView(section("المكان والحساب"))
        list.addView(label("المدينة"))
        list.addView(chips(CITIES.map { Opt(it.key, it.name) }, { cfg.city }, true) { cfg.city = it })
        list.addView(label("طريقة حساب المواقيت"))
        list.addView(chips(METHODS, { cfg.method }, true) { cfg.method = it })
        list.addView(stepper())

        // The buttons at the bottom.
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), dp(8), dp(14), dp(14)) }
        bar.addView(button("ضيف ودجت للشاشة", true) { pin() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
        bar.addView(button("تم", false) { finish() }, LinearLayout.LayoutParams(dp(96), dp(48)))
        root.addView(bar)

        setContentView(root)
        refresh(false)
        Thread { HijriWidget.fetch(applicationContext, false); main.post { showPreview() } }.start()
    }

    private var refetchSoon = false
    private val push = Runnable {
        if (refetchSoon) {
            refetchSoon = false
            Thread { HijriWidget.fetch(applicationContext, true); main.post { showPreview() } }.start()
        } else HijriWidget.renderAll(applicationContext)
    }

    /** Redraws the preview, and soon the widgets on the Home screen. */
    private fun refresh(refetch: Boolean) {
        showPreview()
        if (refetch) refetchSoon = true
        main.removeCallbacks(push)
        main.postDelayed(push, 350)
    }

    private fun showPreview() {
        val (w, h) = sizes[size]
        val maxW = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt() - 52
        val pw = minOf(w, maxW)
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

    private fun section(text: String) = TextView(this).apply {
        this.text = text
        textSize = 17f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(gold)
        setPadding(dp(4), dp(22), dp(4), dp(4))
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(soft)
        setPadding(dp(4), dp(10), dp(4), dp(6))
    }

    private fun note(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(soft)
        setPadding(dp(8), dp(8), dp(8), dp(4))
    }

    private fun pillBg(on: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(20).toFloat()
        setColor(if (on) gold else panel)
        if (!on) setStroke(dp(1), Color.parseColor("#3A352F"))
    }

    private fun chip(text: String, on: Boolean, face: Typeface? = null, swatch: Theme? = null) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(if (on) Color.parseColor("#2A1E08") else ink)
        if (face != null) typeface = face else setTypeface(typeface, Typeface.BOLD)
        background = pillBg(on)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        minHeight = dp(40)
        if (swatch != null) {
            val dot = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(if (swatch.top == 0) Color.parseColor("#55888888") else swatch.top, if (swatch.bottom == 0) Color.parseColor("#55888888") else swatch.bottom)
                setStroke(dp(3), swatch.accent)
                setSize(dp(20), dp(20))
            }
            setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null)
            compoundDrawablePadding = dp(8)
        }
    }

    /** A row of choices; the chosen one is gold. Several rows wrap when there are many. */
    private fun chips(opts: List<Opt>, get: () -> String, refetch: Boolean = false, set: (String) -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun draw() {
            row.removeAllViews()
            opts.forEach { o ->
                row.addView(chip(o.name, o.key == get()).apply {
                    setOnClickListener { set(o.key); draw(); refresh(refetch) }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun themeChips(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun draw() {
            row.removeAllViews()
            THEMES.forEach { th ->
                row.addView(chip(th.name, th.key == cfg.theme, swatch = th).apply {
                    setOnClickListener { cfg.theme = th.key; draw(); refresh(false) }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    /** Fonts, each written in itself. */
    private fun fontChips(fonts: List<FontOpt>, get: () -> String, set: (String) -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun draw() {
            row.removeAllViews()
            fonts.forEach { f ->
                row.addView(chip(f.name + "  " + ar(12) + ":" + ar(45), f.key == get(), typefaceOf(this, f)).apply {
                    textSize = 16f
                    setOnClickListener { set(f.key); draw(); refresh(false) }
                }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            }
        }
        draw()
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun toggle(text: String, get: () -> Boolean, set: (Boolean) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            minimumHeight = dp(48)
        }
        row.addView(TextView(this).apply { this.text = text; textSize = 15f; setTextColor(ink) }, LinearLayout.LayoutParams(0, -2, 1f))
        val sw = Switch(this).apply { isChecked = get() }
        sw.setOnCheckedChangeListener { _, on -> set(on); refresh(false) }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        return row
    }

    private fun slider(text: String, min: Int, max: Int, get: () -> Int, set: (Int) -> Unit): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(4), dp(10), dp(4), 0) }
        val title = TextView(this).apply { textSize = 14f; setTextColor(soft) }
        fun show(v: Int) { title.text = text + ": " + ar(v) + "٪" }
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
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(12), dp(4), dp(4)) }
        row.addView(TextView(this).apply { text = "تصحيح التاريخ الهجري"; textSize = 15f; setTextColor(ink) }, LinearLayout.LayoutParams(0, -2, 1f))
        val value = TextView(this).apply { textSize = 16f; setTextColor(ink); gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD) }
        fun show() { val a = cfg.hijriAdjust; value.text = if (a == 0) "بدون" else (if (a > 0) "+" else "−") + ar(Math.abs(a)) + " يوم" }
        show()
        val minus = chip("−", false).apply { setOnClickListener { if (cfg.hijriAdjust > -2) { cfg.hijriAdjust -= 1; show(); refresh(false) } } }
        val plus = chip("+", false).apply { setOnClickListener { if (cfg.hijriAdjust < 2) { cfg.hijriAdjust += 1; show(); refresh(false) } } }
        row.addView(minus, LinearLayout.LayoutParams(dp(48), dp(44)))
        row.addView(value, LinearLayout.LayoutParams(dp(88), -2))
        row.addView(plus, LinearLayout.LayoutParams(dp(48), dp(44)))
        return row
    }

    private fun button(text: String, primary: Boolean, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 16f
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (primary) Color.parseColor("#2A1E08") else ink)
        background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(if (primary) gold else panel) }
        setOnClickListener { onClick() }
    }
}
