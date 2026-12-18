package com.sanabel.hijriwidget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId

/** Draws the widget for a size in dp, from the settings and what is saved. */
class Render(private val context: Context, private val widthDp: Int, private val heightDp: Int) {
    private val cfg = Cfg(context)
    private val t = cfg.themeObj
    private val store = Store(context)
    private val density = context.resources.displayMetrics.density.coerceAtMost(3f)
    private val textFace: Typeface = typefaceOf(context, textFontOf(cfg.textFont))
    private val shadow = t.key == "clear"

    private fun px(dp: Float) = (dp * density).toInt()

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
        while (p.measureText(text) > width && p.textSize > 8 * density) p.textSize = p.textSize * 0.92f
        return p
    }

    data class Line(val text: String, val size: Float, val color: Int, val face: Typeface? = null)

    /** Lines of text, centered, one under another. */
    private fun textBlock(lines: List<Line>, widthPx: Int): Bitmap? {
        if (lines.isEmpty()) return null
        val pad = 2 * density
        val paints = lines.map { fit(paint(it.size, it.color, it.face ?: textFace), it.text, widthPx - 4 * density) }
        val heights = paints.map { it.fontMetrics.let { m -> m.descent - m.ascent } * 0.98f }
        val bmp = bitmap(widthPx, (heights.sum() + 2 * pad).toInt())
        val c = Canvas(bmp)
        var y = pad
        lines.forEachIndexed { i, l ->
            val p = paints[i]
            p.textAlign = Paint.Align.CENTER
            c.drawText(l.text, widthPx / 2f, y - p.fontMetrics.ascent, p)
            y += heights[i]
        }
        return bmp
    }

    /** The ring and the words of the event card. */
    private fun eventBitmap(e: EventView, widthPx: Int): Bitmap {
        val h = px(52f)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val r = 21 * density
        val cx = widthPx - r - 3 * density
        val cy = h / 2f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * density; strokeCap = Paint.Cap.ROUND }
        ring.color = (t.soft and 0x00FFFFFF) or 0x40000000
        c.drawCircle(cx, cy, r, ring)
        ring.color = t.accent
        c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * e.fill, false, ring)
        val num = fit(paint(if (e.number.length > 2) 13f else 16f, t.ink), e.number, 2 * r - 8 * density).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        c.drawText(e.number, cx, cy - (num.fontMetrics.ascent + num.fontMetrics.descent) / 2, num)
        val right = cx - r - 10 * density
        val title = fit(paint(15f, t.ink), e.title, right).apply { textAlign = Paint.Align.RIGHT }
        val sub = fit(paint(12f, t.soft), e.sub, right).apply { textAlign = Paint.Align.RIGHT }
        val th = title.fontMetrics.descent - title.fontMetrics.ascent
        val sh = sub.fontMetrics.descent - sub.fontMetrics.ascent
        val top = (h - th - sh) / 2
        c.drawText(e.title, right, top - title.fontMetrics.ascent, title)
        c.drawText(e.sub, right, top + th - sub.fontMetrics.ascent, sub)
        return bmp
    }

    /** The five prayer times in a row, the next one marked. */
    private fun timesBitmap(day: Day, next: Int, widthPx: Int, h24: Boolean): Bitmap {
        val h = px(52f)
        val bmp = bitmap(widthPx, h)
        val c = Canvas(bmp)
        val cell = widthPx / 5f
        for (i in 0 until 5) {
            val cx = widthPx - cell * (i + 0.5f)
            if (i == next) {
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (t.accent and 0x00FFFFFF) or 0x33000000 }
                c.drawRoundRect(RectF(cx - cell / 2 + 2 * density, 2 * density, cx + cell / 2 - 2 * density, h - 2 * density), 12 * density, 12 * density, bg)
            }
            val name = fit(paint(12f, if (i == next) t.accent else t.soft), PRAYER_NAMES[i], cell - 6 * density).apply { textAlign = Paint.Align.CENTER }
            val time = clockText(day.times[i], h24).replace(" ص", "").replace(" م", "")
            val tp = fit(paint(14f, t.ink), time, cell - 6 * density).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = i == next }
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
        p.color = (t.pillInk and 0x00FFFFFF) or 0x2E000000
        c.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
        p.color = t.pillAccent
        // Right to left: the line fills from the right.
        c.drawRoundRect(RectF(widthPx * (1 - share), 0f, widthPx.toFloat(), h.toFloat()), h / 2f, h / 2f, p)
        return bmp
    }

    private fun broadcast(action: String): PendingIntent =
        PendingIntent.getBroadcast(context, action.hashCode(), Intent(context, HijriWidget::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun activity(intent: Intent, code: Int): PendingIntent =
        PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun clockViews(heightLeftDp: Int): RemoteViews? {
        val style = cfg.clockStyle
        if (style == "none") return null
        val pkg = context.packageName
        if (style == "classic" || style == "minimal") {
            val name = "clock_a_" + (if (style == "classic") "classic" else "min") + (if (cfg.seconds && Build.VERSION.SDK_INT >= 31) "_sec" else "")
            val v = RemoteViews(pkg, context.resources.getIdentifier(name, "layout", pkg))
            if (Build.VERSION.SDK_INT >= 31) {
                v.setColorStateList(R.id.clock, "setDialTintList", ColorStateList.valueOf(if (cfg.clockAccent) t.accent else t.soft))
                v.setColorStateList(R.id.clock, "setHourHandTintList", ColorStateList.valueOf(t.ink))
                v.setColorStateList(R.id.clock, "setMinuteHandTintList", ColorStateList.valueOf(if (cfg.clockAccent) t.ink else t.accent))
                v.setColorStateList(R.id.clock, "setSecondHandTintList", ColorStateList.valueOf(t.accent))
            }
            return v
        }
        val font = clockFontOf(cfg.clockFont).key
        val stacked = style == "stacked" && heightLeftDp >= 90
        val v = RemoteViews(pkg, context.resources.getIdentifier((if (stacked) "clock_s_" else "clock_d_") + font, "layout", pkg))
        val color = if (cfg.clockAccent) t.accent else t.ink
        if (stacked) {
            val hh = if (cfg.hourMode == "24") "HH" else "hh"
            for (id in listOf(R.id.clock, R.id.clock2)) {
                val f = if (id == R.id.clock) hh else "mm"
                v.setCharSequence(id, "setFormat12Hour", f)
                v.setCharSequence(id, "setFormat24Hour", f)
            }
            v.setTextColor(R.id.clock, color)
            v.setTextColor(R.id.clock2, if (cfg.clockAccent) t.ink else t.accent)
        } else {
            val base = if (cfg.hourMode == "24") "HH:mm" else "h:mm"
            val f = base + (if (cfg.seconds) ":ss" else "") + (if (cfg.hourMode == "12a") " a" else "")
            v.setCharSequence(R.id.clock, "setFormat12Hour", f)
            v.setCharSequence(R.id.clock, "setFormat24Hour", f)
            v.setTextColor(R.id.clock, color)
        }
        return v
    }

    fun build(now: Long, preview: Boolean = false): RemoteViews {
        Digits.arabic = cfg.digits == "ar"
        val pkg = context.packageName
        val v = RemoteViews(pkg, R.layout.widget_root)
        val zone = cfg.zone
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val t0 = today.toEpochDay()
        val key = cfg.city + "/" + cfg.method
        val days = if (store.daysKey == key) store.days else emptyList()
        val cal = Hijri(days.associateBy { it.epochDay }, store.shift, cfg.hijriAdjust)
        val hijri = cal.of(today)
        val h24 = cfg.hourMode == "24"

        // The ground: color, how solid, and the pattern.
        if (t.bg == 0) v.setViewVisibility(R.id.bg, View.GONE) else {
            v.setViewVisibility(R.id.bg, View.VISIBLE)
            v.setImageViewResource(R.id.bg, t.bg)
            v.setInt(R.id.bg, "setImageAlpha", cfg.bgAlpha * 255 / 100)
        }
        val pat = when (cfg.pattern) { "moon" -> R.drawable.pat_moon; "geo" -> R.drawable.pat_geo; "lantern" -> R.drawable.pat_lantern; "none" -> 0; else -> R.drawable.pat_stars }
        if (pat == 0) v.setViewVisibility(R.id.pattern, View.GONE) else {
            v.setViewVisibility(R.id.pattern, View.VISIBLE)
            v.setImageViewResource(R.id.pattern, pat)
            v.setInt(R.id.pattern, "setColorFilter", t.accent)
            v.setInt(R.id.pattern, "setImageAlpha", cfg.patternAlpha * 255 / 100)
        }
        v.setInt(R.id.card, "setBackgroundResource", if (cfg.glass) t.card else 0)

        // What fits: the room under the clock goes first to the dates, then to the cards.
        val innerW = widthDp - 24
        val cardW = innerW - if (cfg.glass) 16 else 0
        var room = heightDp - 24 - (if (cfg.glass) 16 else 0) - 4
        val tiny = heightDp < 130 || widthDp < 150
        val showTop = (cfg.showWeather || cfg.showButtons) && !tiny && heightDp >= 150
        if (showTop) room -= 28
        val clockMin = when (cfg.clockStyle) { "none" -> 0; "classic", "minimal" -> 72; "stacked" -> 60; else -> 44 }
        room -= clockMin

        // The dates.
        val k = when (cfg.dateSize) { "s" -> 0.85f; "l" -> 1.2f; else -> 1f }
        val gregText = ar(today.dayOfMonth) + " " + GREG_MONTHS[today.monthValue - 1] + " " + ar(today.year)
        val hijriText = ar(hijri[0]) + " " + HIJRI_MONTHS[hijri[1] - 1] + " " + ar(hijri[2]) + " هـ"
        val lines = mutableListOf<Line>()
        if (cfg.showWeekday) lines += Line(WEEKDAYS[today.dayOfWeek.value - 1], 21f * k, t.second)
        if (cfg.showGreg) lines += Line(gregText, 15f * k, t.ink)
        if (cfg.showHijri) lines += Line(hijriText, 13f * k, t.accent)
        fun linesDp() = lines.sumOf { (it.size * 1.5f).toDouble() }.toInt() + 4
        while (lines.isNotEmpty() && linesDp() > room) {
            // Drop the gregorian date first, then the weekday, the hijri date last.
            val drop = lines.indexOfFirst { it.text == gregText }.takeIf { it >= 0 } ?: 0
            lines.removeAt(drop)
        }
        room -= if (lines.isEmpty()) 0 else linesDp()
        val dateBmp = textBlock(lines, px(cardW.toFloat()))
        if (dateBmp == null) v.setViewVisibility(R.id.date, View.GONE) else {
            v.setViewVisibility(R.id.date, View.VISIBLE)
            v.setImageViewBitmap(R.id.date, dateBmp)
        }

        // The top row: the weather and two buttons.
        if (!showTop) v.setViewVisibility(R.id.top, View.GONE) else {
            v.setViewVisibility(R.id.top, View.VISIBLE)
            val w = store.weather
            val fresh = w != null && store.weatherKey == cfg.city && now - w.at < 3 * 60 * 60 * 1000
            if (cfg.showWeather && fresh && w != null) {
                val code = w.code ?: -1
                val icon = when { code <= 1 -> if (w.isDay) "☀" else "☾"; code in 51..82 || code >= 95 -> "☂"; else -> "☁" }
                val text = icon + "  " + ar(Math.round(w.c)) + "°" + (if (code >= 0) "  " + skyOf(code) else "")
                val p = paint(14f, t.ink).apply { textAlign = Paint.Align.RIGHT }
                val wpx = px((innerW - 60).toFloat())
                fit(p, text, wpx.toFloat())
                val bmp = bitmap(wpx, px(22f))
                Canvas(bmp).drawText(text, wpx.toFloat(), (px(22f) - p.fontMetrics.ascent - p.fontMetrics.descent) / 2f, p)
                v.setImageViewBitmap(R.id.weather, bmp)
                v.setViewVisibility(R.id.weather, View.VISIBLE)
            } else v.setViewVisibility(R.id.weather, View.INVISIBLE)
            val bv = if (cfg.showButtons) View.VISIBLE else View.GONE
            v.setViewVisibility(R.id.settings, bv)
            v.setViewVisibility(R.id.refresh, bv)
            v.setInt(R.id.settings, "setColorFilter", t.soft)
            v.setInt(R.id.refresh, "setColorFilter", t.soft)
        }

        // The clock.
        v.removeAllViews(R.id.clockBox)
        val clock = clockViews(clockMin + room.coerceAtLeast(0))
        if (clock == null) v.setViewVisibility(R.id.clockBox, View.GONE) else {
            v.setViewVisibility(R.id.clockBox, View.VISIBLE)
            v.addView(R.id.clockBox, clock)
        }

        // The cards: the next prayer, all the times, the event, a dhikr.
        val cards = mutableListOf<RemoteViews>()
        val times = days.filter { it.epochDay in t0 - 1..t0 + 1 }
            .flatMap { d -> d.times.mapIndexed { i, hm -> Triple(i, momentOf(d.epochDay, hm, zone), d) } }.sortedBy { it.second }
        val next = times.firstOrNull { it.second > now }
        val prev = times.lastOrNull { it.second <= now }
        val cardPx = px(innerW.toFloat())
        if (cfg.cardPrayer && next != null) {
            val c = RemoteViews(pkg, R.layout.card_prayer)
            c.setInt(R.id.pill, "setBackgroundResource", t.pill)
            c.setTextViewText(R.id.prayer, PRAYER_NAMES[next.first] + " " + clockText(next.third.times[next.first], h24) + " · بعد")
            c.setTextColor(R.id.prayer, t.pillInk)
            c.setTextColor(R.id.countdown, t.pillAccent)
            c.setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + (next.second - now), null, true)
            c.setChronometerCountDown(R.id.countdown, true)
            val share = if (prev != null) ((now - prev.second).toFloat() / (next.second - prev.second)).coerceIn(0f, 1f) else 0f
            c.setImageViewBitmap(R.id.line, lineBitmap(share, cardPx - px(28f)))
            cards += c
        }
        if (cfg.cardTimes) {
            val day = days.firstOrNull { it.epochDay == t0 }
            if (day != null) {
                val idx = if (next != null && next.third.epochDay == t0) next.first else -1
                cards += img(timesBitmap(day, idx, cardPx, h24))
            }
        }
        if (cfg.cardEvent) eventView(cfg, cal, today)?.let { cards += img(eventBitmap(it, cardPx)) }
        if (cfg.cardDhikr) {
            val friday = today.dayOfWeek.value == 5
            val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
            val text = if (friday && hour < 18 && hour % 3 == 0) "لا تنسَ سورة الكهف" else ADHKAR[((t0 * 24 + hour) % ADHKAR.size).toInt()]
            textBlock(listOf(Line(text, 15f, t.second)), cardPx)?.let { cards += img(it) }
        }

        v.removeAllViews(R.id.bottom)
        val flip = cfg.motion != "none" && cards.size > 1
        val slots = if (tiny) 0 else (room / 58).coerceAtLeast(0)
        val shown = if (flip) (if (slots >= 1) cards else emptyList()) else cards.take(slots)
        if (shown.isEmpty()) v.setViewVisibility(R.id.bottom, View.GONE) else {
            v.setViewVisibility(R.id.bottom, View.VISIBLE)
            val holder = RemoteViews(pkg, if (flip) when (cfg.motion) { "fade" -> R.layout.flip_fade; "zoom" -> R.layout.flip_zoom; else -> R.layout.flip_slide } else R.layout.flip_none)
            shown.forEach { holder.addView(R.id.cards, it) }
            if (flip) holder.setInt(R.id.cards, "setFlipInterval", (cfg.flipSeconds.toIntOrNull() ?: 8) * 1000)
            v.addView(R.id.bottom, holder)
        }

        // Taps: the clock opens the alarms, the dates open the calendar, the buttons refresh and open the settings.
        if (!preview) {
            v.setOnClickPendingIntent(R.id.clockBox, activity(Intent(AlarmClock.ACTION_SHOW_ALARMS), 11))
            v.setOnClickPendingIntent(R.id.date, activity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR), 12))
            v.setOnClickPendingIntent(R.id.refresh, broadcast(HijriWidget.ACTION_REFRESH))
            v.setOnClickPendingIntent(R.id.settings, activity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), 13))
            v.setOnClickPendingIntent(R.id.bottom, activity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), 14))
        }
        return v
    }

    private fun img(bmp: Bitmap): RemoteViews = RemoteViews(context.packageName, R.layout.card_img).also { it.setImageViewBitmap(R.id.img, bmp) }
}
