package com.sanabel.hijriwidget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Draws the widget for a size in dp, from the settings (or a template laid over them) and what is saved. */
class Render(private val context: Context, private val widthDp: Int, private val heightDp: Int, overlay: Map<String, Any>? = null) {
    private val cfg = Cfg(context, overlay)
    private val t = cfg.themeObj
    private val store = Store(context)
    private val density = context.resources.displayMetrics.density.coerceAtMost(3f)
    private val textFace: Typeface = typefaceOf(context, textFontOf(cfg.textFont))
    private val shadow = t.key == "clear" || cfg.textShadow
    private val cs = cfg.cardScale / 100f

    private fun px(dp: Float) = (dp * density).toInt()
    private fun alpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))

    private fun paint(size: Float, color: Int, face: Typeface = textFace) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = size * density
        this.color = color
        if (shadow) setShadowLayer(3 * density, 0f, density, 0x99000000.toInt())
    }

    private fun bitmap(w: Int, h: Int): Bitmap = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        .also { it.density = context.resources.displayMetrics.densityDpi }

    /** Makes a paint smaller until the text fits a width. */
    private fun fit(p: Paint, text: String, width: Float): Paint {
        while (p.measureText(text) > width && p.textSize > 7 * density) p.textSize = p.textSize * 0.92f
        return p
    }

    private fun lineH(p: Paint) = p.fontMetrics.let { it.descent - it.ascent }

    data class Line(val text: String, val size: Float, val color: Int, val face: Typeface? = null)

    /** Lines of text one under another, in the middle, or at the right or the left. */
    private fun textBlock(lines: List<Line>, widthPx: Int, align: String = "center"): Bitmap? {
        if (lines.isEmpty()) return null
        val pad = 3 * density
        val paints = lines.map { fit(paint(it.size, it.color, it.face ?: textFace), it.text, widthPx - 8 * density) }
        val heights = paints.map { lineH(it) * 0.98f }
        val bmp = bitmap(widthPx, (heights.sum() + 2 * pad).toInt())
        val c = Canvas(bmp)
        var y = pad
        lines.forEachIndexed { i, l ->
            val p = paints[i]
            val x = when (align) {
                "right" -> { p.textAlign = Paint.Align.RIGHT; widthPx - 4 * density }
                "left" -> { p.textAlign = Paint.Align.LEFT; 4 * density }
                else -> { p.textAlign = Paint.Align.CENTER; widthPx / 2f }
            }
            c.drawText(l.text, x, y - p.fontMetrics.ascent, p)
            y += heights[i]
        }
        return bmp
    }

    // ——— Weather pictures, drawn flat: sun, moon, cloud, rain, snow, storm, fog.

    private fun cloud(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        c.drawCircle(cx - s * 0.18f, cy, s * 0.22f, p)
        c.drawCircle(cx + s * 0.08f, cy - s * 0.1f, s * 0.28f, p)
        c.drawCircle(cx + s * 0.3f, cy + s * 0.04f, s * 0.18f, p)
        c.drawRoundRect(RectF(cx - s * 0.4f, cy, cx + s * 0.48f, cy + s * 0.22f), s * 0.11f, s * 0.11f, p)
    }

    private fun sun(c: Canvas, cx: Float, cy: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC23D.toInt(); strokeWidth = r * 0.28f; strokeCap = Paint.Cap.ROUND }
        c.drawCircle(cx, cy, r * 0.62f, p)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            c.drawLine(cx + (r * 0.85f * Math.cos(a)).toFloat(), cy + (r * 0.85f * Math.sin(a)).toFloat(),
                cx + (r * 1.15f * Math.cos(a)).toFloat(), cy + (r * 1.15f * Math.sin(a)).toFloat(), p)
        }
    }

    private fun moonShape(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val path = Path()
        path.addCircle(cx, cy, r, Path.Direction.CW)
        val cut = Path().apply { addCircle(cx + r * 0.45f, cy - r * 0.3f, r * 0.85f, Path.Direction.CW) }
        path.op(cut, Path.Op.DIFFERENCE)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun sky(c: Canvas, code: Int, isDay: Boolean, cx: Float, cy: Float, s: Float) {
        val cloudC = if (t.light) 0xFF9AA3B5.toInt() else 0xFFE8ECF4.toInt()
        val moonC = 0xFFF3E3B0.toInt()
        when {
            code <= 1 -> if (isDay) sun(c, cx, cy, s * 0.36f) else moonShape(c, cx, cy, s * 0.36f, moonC)
            code <= 2 -> {
                if (isDay) sun(c, cx + s * 0.16f, cy - s * 0.14f, s * 0.26f) else moonShape(c, cx + s * 0.16f, cy - s * 0.14f, s * 0.26f, moonC)
                cloud(c, cx - s * 0.04f, cy + s * 0.06f, s * 0.85f, cloudC)
            }
            code == 3 -> cloud(c, cx, cy - s * 0.05f, s, cloudC)
            code <= 48 -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cloudC; strokeWidth = s * 0.09f; strokeCap = Paint.Cap.ROUND }
                for (i in 0 until 3) c.drawLine(cx - s * 0.38f + i * s * 0.06f, cy - s * 0.2f + i * s * 0.2f, cx + s * 0.38f - i * s * 0.04f, cy - s * 0.2f + i * s * 0.2f, p)
            }
            code in 71..77 || code in 85..86 -> {
                cloud(c, cx, cy - s * 0.15f, s * 0.9f, cloudC)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                for (i in -1..1) c.drawCircle(cx + i * s * 0.22f, cy + s * 0.32f, s * 0.06f, p)
            }
            code >= 95 -> {
                cloud(c, cx, cy - s * 0.15f, s * 0.9f, cloudC)
                val bolt = Path().apply {
                    moveTo(cx + s * 0.04f, cy + s * 0.05f); lineTo(cx - s * 0.12f, cy + s * 0.3f); lineTo(cx + s * 0.02f, cy + s * 0.3f)
                    lineTo(cx - s * 0.08f, cy + s * 0.5f); lineTo(cx + s * 0.16f, cy + s * 0.22f); lineTo(cx + s * 0.02f, cy + s * 0.22f); close()
                }
                c.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC23D.toInt() })
            }
            else -> {
                cloud(c, cx, cy - s * 0.15f, s * 0.9f, cloudC)
                val rain = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6FB1FF.toInt(); strokeWidth = s * 0.08f; strokeCap = Paint.Cap.ROUND }
                for (i in -1..1) c.drawLine(cx + i * s * 0.22f + s * 0.04f, cy + s * 0.22f, cx + i * s * 0.22f - s * 0.04f, cy + s * 0.42f, rain)
            }
        }
    }

    private fun deg(v: Double) = ar(Math.round(v)) + "°"

    /** The weather row at the top: the picture, the degrees and the sky, and what else was chosen. */
    private fun weatherBitmap(w: Weather, widthPx: Int): Bitmap {
        val h = px(22f)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val code = w.code ?: 0
        sky(c, code, w.isDay, widthPx - h / 2f, h / 2f, h * 0.95f)
        val parts = mutableListOf(deg(w.c) + "  " + skyOf(code))
        if (cfg.showFeels && w.feels != null) parts += "محسوسة " + deg(w.feels)
        if (cfg.showHumidity && w.humidity != null) parts += "رطوبة " + ar(w.humidity) + "٪"
        if (cfg.showWind && w.wind != null) parts += "رياح " + ar(Math.round(w.wind)) + " كم/س"
        val text = parts.joinToString("  ·  ")
        val right = widthPx - h - 6 * density
        val p = fit(paint(14f, t.ink), text, right).apply { textAlign = Paint.Align.RIGHT }
        c.drawText(text, right, (h - p.fontMetrics.ascent - p.fontMetrics.descent) / 2f, p)
        return bmp
    }

    private fun forecastBitmap(w: Weather, widthPx: Int, today: LocalDate): Bitmap? {
        val n = cfg.forecastDays.toIntOrNull() ?: 5
        val days = w.days.filter { !it.date.isBefore(today) }.take(n)
        if (days.isEmpty()) return null
        val h = px(84f * cs)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val cell = widthPx / days.size.toFloat()
        days.forEachIndexed { i, d ->
            val cx = widthPx - cell * (i + 0.5f)
            if (i == 0) c.drawRoundRect(RectF(cx - cell / 2 + 2 * density, 0f, cx + cell / 2 - 2 * density, h.toFloat()), 14 * density, 14 * density,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(t.accent, 0x2A) })
            val name = if (i == 0) "النهارده" else WEEKDAYS[d.date.dayOfWeek.value - 1]
            val np = fit(paint(12f * cs, if (i == 0) t.accent else t.soft), name, cell - 6 * density).apply { textAlign = Paint.Align.CENTER }
            c.drawText(name, cx, h * 0.2f, np)
            sky(c, d.code, true, cx, h * 0.47f, h * 0.32f)
            // The high in full ink, the low softer beside it.
            val hi = deg(d.max); val lo = deg(d.min)
            val mx = paint(14f * cs, t.ink).apply { isFakeBoldText = true }
            fit(mx, "$hi $lo", cell - 6 * density)
            val mn = Paint(mx).apply { isFakeBoldText = false; color = t.soft }
            val gap = mx.measureText(" ")
            val total = mx.measureText(hi) + gap + mn.measureText(lo)
            val x0 = cx + total / 2
            mx.textAlign = Paint.Align.RIGHT; mn.textAlign = Paint.Align.RIGHT
            c.drawText(hi, x0, h * 0.92f, mx)
            c.drawText(lo, x0 - mx.measureText(hi) - gap, h * 0.92f, mn)
        }
        return bmp
    }

    private fun hourLabel(hour: Int, h24: Boolean) = if (h24) ar(hour) + ":" + ar("00") else ar(if (hour % 12 == 0) 12 else hour % 12) + (if (hour < 12) " ص" else " م")

    private fun hourlyBitmap(w: Weather, widthPx: Int, now: Long, h24: Boolean): Bitmap? {
        val hours = w.hours.filter { it.at > now - 30 * 60 * 1000 }.filterIndexed { i, _ -> i % 2 == 0 }.take(6)
        if (hours.size < 2) return null
        val h = px(72f * cs)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val cell = widthPx / hours.size.toFloat()
        hours.forEachIndexed { i, hr ->
            val cx = widthPx - cell * (i + 0.5f)
            val z = Instant.ofEpochMilli(hr.at).atZone(ZoneId.systemDefault())
            val label = if (i == 0) "دلوقتي" else hourLabel(z.hour, h24)
            val lp = fit(paint(12f * cs, if (i == 0) t.accent else t.soft), label, cell - 4 * density).apply { textAlign = Paint.Align.CENTER }
            c.drawText(label, cx, h * 0.22f, lp)
            sky(c, hr.code, hr.isDay, cx, h * 0.5f, h * 0.32f)
            val tp = fit(paint(14f * cs, t.ink), deg(hr.temp), cell - 4 * density).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
            c.drawText(deg(hr.temp), cx, h * 0.92f, tp)
        }
        return bmp
    }

    // ——— The other cards.

    /** A round picture at the right, and a title and a line beside it. */
    private fun sideCard(widthPx: Int, title: String, sub: String, drawIcon: (Canvas, Float, Float, Float) -> Unit): Bitmap {
        val h = px(52f * cs)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val r = h * 0.4f
        val cx = widthPx - r - 3 * density
        drawIcon(c, cx, h / 2f, r)
        val right = cx - r - 10 * density
        val tp = fit(paint(15f * cs, t.ink), title, right).apply { textAlign = Paint.Align.RIGHT }
        val sp = fit(paint(12f * cs, t.soft), sub, right).apply { textAlign = Paint.Align.RIGHT }
        val top = (h - lineH(tp) - lineH(sp)) / 2
        c.drawText(title, right, top - tp.fontMetrics.ascent, tp)
        c.drawText(sub, right, top + lineH(tp) - sp.fontMetrics.ascent, sp)
        return bmp
    }

    private fun ring(c: Canvas, cx: Float, cy: Float, r0: Float, fill: Float, number: String) {
        val r = r0 * 0.92f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * density * cs; strokeCap = Paint.Cap.ROUND }
        ring.color = alpha(t.soft, 0x40)
        c.drawCircle(cx, cy, r, ring)
        ring.color = t.accent
        c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * fill, false, ring)
        val num = fit(paint((if (number.length > 2) 13f else 16f) * cs, t.ink), number, 2 * r - 8 * density).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        c.drawText(number, cx, cy - (num.fontMetrics.ascent + num.fontMetrics.descent) / 2, num)
    }

    private fun eventBitmap(e: EventView, widthPx: Int) = sideCard(widthPx, e.title, e.sub) { c, cx, cy, r -> ring(c, cx, cy, r, e.fill, e.number) }

    /** The next reminder: its title, its day and time, and a bell. */
    private fun reminderBitmap(r: Reminder, at: Long, now: Long, widthPx: Int, h24: Boolean): Bitmap {
        val z = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val day = when (z.toLocalDate().toEpochDay() - today.toEpochDay()) {
            0L -> "النهارده"
            1L -> "بكرة"
            else -> WEEKDAYS[z.dayOfWeek.value - 1] + " " + ar(z.dayOfMonth) + " " + GREG_MONTHS[z.monthValue - 1]
        }
        val mins = ((at - now) / 60000).toInt()
        val left = when {
            mins < 60 -> "باقي " + ar(mins.coerceAtLeast(1)) + " دقيقة"
            mins < 24 * 60 -> "باقي " + ar(mins / 60) + " ساعة"
            else -> "باقي " + daysWord(mins / (24 * 60))
        }
        val time = clockText("%02d:%02d".format(z.hour, z.minute), h24)
        return sideCard(widthPx, r.title, "$day $time · $left") { c, cx, cy, rr ->
            c.drawCircle(cx, cy, rr * 0.92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(t.accent, 0x33) })
            val bell = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = t.accent }
            val s = rr * 0.5f
            val path = Path().apply {
                moveTo(cx - s, cy + s * 0.55f)
                cubicTo(cx - s * 0.75f, cy + s * 0.2f, cx - s * 0.8f, cy - s * 0.85f, cx, cy - s * 0.85f)
                cubicTo(cx + s * 0.8f, cy - s * 0.85f, cx + s * 0.75f, cy + s * 0.2f, cx + s, cy + s * 0.55f)
                close()
            }
            c.drawPath(path, bell)
            c.drawCircle(cx, cy + s * 0.78f, s * 0.2f, bell)
        }
    }

    private fun moonBitmap(now: Long, hijriDay: Int, widthPx: Int): Bitmap {
        val (age, lit) = moonOf(now)
        val sub = "منوّر " + ar(Math.round(lit * 100)) + "٪ · ليلة " + ar(hijriDay) + if (hijriDay in 13..15) " · الأيام البيض" else ""
        return sideCard(widthPx, "القمر: " + moonName(age), sub) { c, cx, cy, r ->
            val rr = r * 0.85f
            c.drawCircle(cx, cy, rr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(t.soft, 0x55) })
            // The lit part: half a disc on the lit side, and the terminator, an ellipse that adds to it or cuts into it.
            val waxing = age < 14.765
            val k = (1 - 2 * lit).toFloat() // 1 new, 0 half, -1 full
            val litSide = Path().apply { addArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), -90f, if (waxing) 180f else -180f) }
            val ell = Path().apply { addOval(RectF(cx - rr * Math.abs(k), cy - rr, cx + rr * Math.abs(k), cy + rr), Path.Direction.CW) }
            val shape = Path(litSide).apply { close() }
            if (k > 0) shape.op(ell, Path.Op.DIFFERENCE) else shape.op(ell, Path.Op.UNION)
            c.drawPath(shape, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF6E7B6.toInt() })
        }
    }

    private fun timesBitmap(day: Day, next: Int, widthPx: Int, h24: Boolean): Bitmap {
        val h = px(52f * cs)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val cell = widthPx / 5f
        for (i in 0 until 5) {
            val cx = widthPx - cell * (i + 0.5f)
            if (i == next) c.drawRoundRect(RectF(cx - cell / 2 + 2 * density, 2 * density, cx + cell / 2 - 2 * density, h - 2 * density), 12 * density, 12 * density,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(t.accent, 0x33) })
            val name = fit(paint(12f * cs, if (i == next) t.accent else t.soft), PRAYER_NAMES[i], cell - 6 * density).apply { textAlign = Paint.Align.CENTER }
            val time = clockText(day.times[i], h24).replace(" ص", "").replace(" م", "")
            val tp = fit(paint(14f * cs, t.ink), time, cell - 6 * density).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = i == next }
            c.drawText(PRAYER_NAMES[i], cx, h * 0.42f, name)
            c.drawText(time, cx, h * 0.82f, tp)
        }
        return bmp
    }

    private fun lineBitmap(share: Float, widthPx: Int): Bitmap {
        val h = px(4f)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = alpha(t.pillInk, 0x2E)
        c.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
        p.color = t.pillAccent
        c.drawRoundRect(RectF(widthPx * (1 - share), 0f, widthPx.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
        return bmp
    }

    private fun broadcast(action: String): PendingIntent =
        PendingIntent.getBroadcast(context, action.hashCode(), Intent(context, HijriWidget::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun activity(intent: Intent, code: Int): PendingIntent =
        PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun pickColor(key: String, fallback: Int) = if (key == "theme") fallback else try { Color.parseColor(key) } catch (e: Exception) { fallback }

    private fun clockViews(heightLeftDp: Int): RemoteViews? {
        val style = cfg.clockStyle
        if (style == "none") return null
        val pkg = context.packageName
        val main = pickColor(cfg.clockColor, t.ink)
        if (style == "classic" || style == "minimal") {
            val name = "clock_a_" + (if (style == "classic") "classic" else "min") + (if (cfg.seconds && Build.VERSION.SDK_INT >= 31) "_sec" else "")
            val v = RemoteViews(pkg, context.resources.getIdentifier(name, "layout", pkg))
            if (Build.VERSION.SDK_INT >= 31) {
                v.setColorStateList(R.id.clock, "setDialTintList", ColorStateList.valueOf(alpha(t.soft, 0xCC)))
                v.setColorStateList(R.id.clock, "setHourHandTintList", ColorStateList.valueOf(main))
                v.setColorStateList(R.id.clock, "setMinuteHandTintList", ColorStateList.valueOf(t.accent))
                v.setColorStateList(R.id.clock, "setSecondHandTintList", ColorStateList.valueOf(0xFFEF5350.toInt()))
            }
            return v
        }
        val font = clockFontOf(cfg.clockFont).key
        val stacked = style == "stacked" && heightLeftDp >= 90
        val v = RemoteViews(pkg, context.resources.getIdentifier((if (stacked) "clock_s_" else "clock_d_") + font, "layout", pkg))
        val gravity = when (cfg.clockAlign) { "right" -> Gravity.RIGHT or Gravity.CENTER_VERTICAL; "left" -> Gravity.LEFT or Gravity.CENTER_VERTICAL; else -> Gravity.CENTER }
        if (stacked) {
            val hh = if (cfg.hourMode == "24") "HH" else "hh"
            for (id in listOf(R.id.clock, R.id.clock2)) {
                val f = if (id == R.id.clock) hh else "mm"
                v.setCharSequence(id, "setFormat12Hour", f)
                v.setCharSequence(id, "setFormat24Hour", f)
                v.setInt(id, "setGravity", gravity)
            }
            v.setTextColor(R.id.clock, main)
            v.setTextColor(R.id.clock2, t.accent)
        } else {
            val base = if (cfg.hourMode == "24") "HH:mm" else "h:mm"
            val f = base + (if (cfg.seconds) ":ss" else "") + (if (cfg.hourMode == "12a") " a" else "")
            v.setCharSequence(R.id.clock, "setFormat12Hour", f)
            v.setCharSequence(R.id.clock, "setFormat24Hour", f)
            v.setTextColor(R.id.clock, main)
            v.setInt(R.id.clock, "setGravity", gravity)
        }
        return v
    }

    fun build(now: Long, preview: Boolean = false): RemoteViews {
        Digits.arabic = cfg.digits == "ar"
        val pkg = context.packageName
        val v = RemoteViews(pkg, R.layout.widget_root)
        val zone = cfg.zone
        val local = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        val today = local.toLocalDate()
        val hourNow = local.hour
        val t0 = today.toEpochDay()
        val key = cfg.city + "/" + cfg.method
        val days = if (store.daysKey == key) store.days else emptyList()
        val cal = Hijri(days.associateBy { it.epochDay }, store.shift, cfg.hijriAdjust)
        val hijri = cal.of(today)
        val h24 = cfg.hourMode == "24"

        // The ground: color, corners, how solid, and the pattern.
        if (t.bg == 0) v.setViewVisibility(R.id.bg, View.GONE) else {
            v.setViewVisibility(R.id.bg, View.VISIBLE)
            val res = context.resources.getIdentifier("bg_" + t.key + "_" + cfg.corner, "drawable", pkg).takeIf { it != 0 } ?: t.bg
            v.setImageViewResource(R.id.bg, res)
            v.setInt(R.id.bg, "setImageAlpha", cfg.bgAlpha * 255 / 100)
        }
        val pat = when (cfg.pattern) { "moon" -> R.drawable.pat_moon; "geo" -> R.drawable.pat_geo; "lantern" -> R.drawable.pat_lantern; "none" -> 0; else -> R.drawable.pat_stars }
        if (pat == 0) v.setViewVisibility(R.id.pattern, View.GONE) else {
            v.setViewVisibility(R.id.pattern, View.VISIBLE)
            v.setImageViewResource(R.id.pattern, pat)
            v.setInt(R.id.pattern, "setColorFilter", t.accent)
            v.setInt(R.id.pattern, "setImageAlpha", cfg.patternAlpha * 255 / 100)
        }
        val cardRes = if (!cfg.glass) 0 else context.resources.getIdentifier("card_" + t.key + "_" + cfg.corner, "drawable", pkg).takeIf { it != 0 } ?: t.card
        v.setInt(R.id.card, "setBackgroundResource", cardRes)

        // What fits: the room under the clock goes first to the dates, then to the cards.
        val innerW = widthDp - 24
        val cardW = innerW - if (cfg.glass) 16 else 0
        var room = heightDp - 24 - (if (cfg.glass) 16 else 0) - 4
        val tiny = heightDp < 130 || widthDp < 150
        val showTop = (cfg.showWeather || cfg.showButtons) && !tiny && heightDp >= 150
        if (showTop) room -= 28
        val clockMin = when (cfg.clockStyle) { "none" -> 0; "classic", "minimal" -> 72; "stacked" -> 60; else -> 44 }
        room -= clockMin

        // The dates and the lines of words.
        val gregText = when (cfg.dateFormat) {
            "num" -> ar(today.dayOfMonth) + "/" + ar(today.monthValue) + "/" + ar(today.year)
            "noyear" -> ar(today.dayOfMonth) + " " + GREG_MONTHS[today.monthValue - 1]
            else -> ar(today.dayOfMonth) + " " + GREG_MONTHS[today.monthValue - 1] + " " + ar(today.year)
        }
        val withYear = cfg.dateFormat != "noyear"
        val hijriText = ar(hijri[0]) + " " + HIJRI_MONTHS[hijri[1] - 1] + (if (withYear) " " + ar(hijri[2]) else "") + (if (cfg.hijriSuffix && withYear) " هـ" else "")
        val weekday = WEEKDAYS[today.dayOfWeek.value - 1]
        val greet = if (hourNow in 4..11) "صباح الخير" else "مساء الخير"
        val custom = cfg.customText.trim()
        val lines = mutableListOf<Line>()
        if (cfg.greeting) lines += Line(greet, cfg.weekdaySize * 0.7f, t.soft)
        if (cfg.showWeekday) lines += Line(weekday, cfg.weekdaySize.toFloat(), t.second)
        if (cfg.showGreg) lines += Line(gregText, cfg.gregSize.toFloat(), t.ink)
        if (cfg.showHijri) lines += Line(hijriText, cfg.hijriSize.toFloat(), t.accent)
        if (custom.isNotEmpty()) lines += Line(custom, cfg.customSize.toFloat(), t.ink)
        fun linesDp() = lines.sumOf { (it.size * 1.45f).toDouble() }.toInt() + 6
        // When room is short: drop the extra line, the gregorian date, the greeting, the weekday; the hijri date last.
        val order = listOf(custom, gregText, greet, weekday)
        while (lines.size > 1 && linesDp() > room) {
            val drop = order.map { o -> lines.indexOfFirst { it.text == o } }.firstOrNull { it >= 0 } ?: 0
            lines.removeAt(drop)
        }
        if (lines.size == 1 && linesDp() > room + clockMin / 2) lines.clear()
        room -= if (lines.isEmpty()) 0 else linesDp()
        val dateBmp = textBlock(lines, px(cardW.toFloat()), cfg.textAlign)
        val dateId = if (cfg.datePos == "over") R.id.dateTop else R.id.date
        v.setViewVisibility(R.id.date, View.GONE)
        v.setViewVisibility(R.id.dateTop, View.GONE)
        if (dateBmp != null) {
            v.setViewVisibility(dateId, View.VISIBLE)
            v.setImageViewBitmap(dateId, dateBmp)
        }

        // The top row: the weather and two buttons.
        val weather = store.weather
        val freshW = weather != null && store.weatherKey == cfg.city + "/" + cfg.units && now - weather.at < 6 * 60 * 60 * 1000
        if (!showTop) v.setViewVisibility(R.id.top, View.GONE) else {
            v.setViewVisibility(R.id.top, View.VISIBLE)
            if (cfg.showWeather && freshW && weather != null) {
                v.setImageViewBitmap(R.id.weather, weatherBitmap(weather, px((innerW - (if (cfg.showButtons) 60 else 4)).toFloat())))
                v.setViewVisibility(R.id.weather, View.VISIBLE)
            } else v.setViewVisibility(R.id.weather, View.INVISIBLE)
            val bv = if (cfg.showButtons) View.VISIBLE else View.GONE
            v.setViewVisibility(R.id.settings, bv)
            v.setViewVisibility(R.id.refresh, bv)
            v.setInt(R.id.settings, "setColorFilter", t.soft)
            v.setInt(R.id.refresh, "setColorFilter", t.soft)
        }

        // The cards, each with its height in dp.
        val cards = mutableListOf<Pair<RemoteViews, Int>>()
        val times = days.filter { it.epochDay in t0 - 1..t0 + 1 }
            .flatMap { d -> d.times.mapIndexed { i, hm -> Triple(i, momentOf(d.epochDay, hm, zone), d) } }.sortedBy { it.second }
        val next = times.firstOrNull { it.second > now }
        val prev = times.lastOrNull { it.second <= now }
        val cardPx = px(innerW.toFloat())
        fun addImg(b: Bitmap?) { if (b != null) cards += Pair(img(b), (b.height / density).toInt() + 6) }
        if (cfg.cardReminder) Reminders.next(context, now)?.let { (r, at) -> addImg(reminderBitmap(r, at, now, cardPx, h24)) }
        if (cfg.cardPrayer && next != null) {
            val c = RemoteViews(pkg, R.layout.card_prayer)
            c.setInt(R.id.pill, "setBackgroundResource", t.pill)
            val name = PRAYER_NAMES[next.first] + " " + clockText(next.third.times[next.first], h24) + " · بعد"
            val np = paint(14f * cs, t.pillInk).also { it.clearShadowLayer() }
            val nw = cardPx - px(28f + 76f * cs)
            fit(np, name, nw.toFloat()).textAlign = Paint.Align.RIGHT
            val nb = bitmap(nw, lineH(np).toInt() + px(2f))
            Canvas(nb).drawText(name, nw.toFloat(), -np.fontMetrics.ascent + density, np)
            c.setImageViewBitmap(R.id.prayer, nb)
            c.setTextColor(R.id.countdown, t.pillAccent)
            c.setTextViewTextSize(R.id.countdown, TypedValue.COMPLEX_UNIT_SP, 15f * cs)
            c.setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + (next.second - now), null, true)
            c.setChronometerCountDown(R.id.countdown, true)
            val share = if (prev != null) ((now - prev.second).toFloat() / (next.second - prev.second)).coerceIn(0f, 1f) else 0f
            c.setImageViewBitmap(R.id.line, lineBitmap(share, cardPx - px(28f)))
            cards += Pair(c, (48 * cs).toInt().coerceAtLeast(48) + 8)
        }
        if (cfg.cardTimes) days.firstOrNull { it.epochDay == t0 }?.let { day ->
            addImg(timesBitmap(day, if (next != null && next.third.epochDay == t0) next.first else -1, cardPx, h24))
        }
        if (cfg.cardEvent) eventView(cfg, cal, today)?.let { addImg(eventBitmap(it, cardPx)) }
        if (cfg.cardForecast && freshW && weather != null) addImg(forecastBitmap(weather, cardPx, today))
        if (cfg.cardHourly && freshW && weather != null) addImg(hourlyBitmap(weather, cardPx, now, h24))
        if (cfg.cardMoon) addImg(moonBitmap(now, hijri[0], cardPx))
        if (cfg.cardAyah) {
            val (ayah, ref) = AYAT[(t0 % AYAT.size).toInt()]
            addImg(textBlock(listOf(Line("﴿ $ayah ﴾", 16f * cs, t.second), Line(ref, 11f * cs, t.soft)), cardPx))
        }
        if (cfg.cardDhikr) {
            val friday = today.dayOfWeek.value == 5
            val text = if (friday && hourNow < 18 && hourNow % 3 == 0) "لا تنسَ سورة الكهف" else ADHKAR[((t0 * 24 + hourNow) % ADHKAR.size).toInt()]
            addImg(textBlock(listOf(Line(text, 15f * cs, t.second)), cardPx))
        }

        v.removeAllViews(R.id.bottom)
        val shown = mutableListOf<Pair<RemoteViews, Int>>()
        val flip = cfg.motion != "none" && cards.size > 1
        if (!tiny) {
            if (flip) shown += cards.filter { it.second <= room }
            else {
                var used = 0
                for (c in cards) if (used + c.second <= room) { shown += c; used += c.second }
            }
        }
        val flipping = flip && shown.size > 1
        room -= if (shown.isEmpty()) 0 else if (flipping) shown.maxOf { it.second } else shown.sumOf { it.second }
        if (shown.isEmpty()) v.setViewVisibility(R.id.bottom, View.GONE) else {
            v.setViewVisibility(R.id.bottom, View.VISIBLE)
            val holder = RemoteViews(pkg, if (flipping) when (cfg.motion) { "fade" -> R.layout.flip_fade; "zoom" -> R.layout.flip_zoom; else -> R.layout.flip_slide } else R.layout.flip_none)
            shown.forEach { holder.addView(R.id.cards, it.first) }
            if (flipping) holder.setInt(R.id.cards, "setFlipInterval", (cfg.flipSeconds.toIntOrNull() ?: 8) * 1000)
            v.addView(R.id.bottom, holder)
        }

        // The clock, in the room that is left, made smaller if the person asked.
        v.removeAllViews(R.id.clockBox)
        val clockH = clockMin + room.coerceAtLeast(0)
        val clock = clockViews(clockH)
        if (clock == null) v.setViewVisibility(R.id.clockBox, View.GONE) else {
            v.setViewVisibility(R.id.clockBox, View.VISIBLE)
            v.addView(R.id.clockBox, clock)
            val k = 1f - cfg.clockSize / 100f
            val padV = px(clockH * k / 2f)
            val padH = px(cardW * k / 2f)
            v.setViewPadding(R.id.clockBox, padH, padV, padH, padV)
        }

        // Taps: the clock opens the alarms, the dates the calendar, the cards and the buttons the app.
        if (!preview) {
            v.setOnClickPendingIntent(R.id.clockBox, activity(Intent(AlarmClock.ACTION_SHOW_ALARMS), 11))
            val calendar = activity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR), 12)
            v.setOnClickPendingIntent(R.id.date, calendar)
            v.setOnClickPendingIntent(R.id.dateTop, calendar)
            v.setOnClickPendingIntent(R.id.refresh, broadcast(HijriWidget.ACTION_REFRESH))
            v.setOnClickPendingIntent(R.id.settings, activity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), 13))
            v.setOnClickPendingIntent(R.id.bottom, activity(Intent(context, MainActivity::class.java).putExtra("tab", "remind").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), 14))
        }
        return v
    }

    private fun img(bmp: Bitmap): RemoteViews = RemoteViews(context.packageName, R.layout.card_img).also { it.setImageViewBitmap(R.id.img, bmp) }
}
