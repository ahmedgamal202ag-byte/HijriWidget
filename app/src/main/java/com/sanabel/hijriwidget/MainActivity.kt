package com.sanabel.hijriwidget

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.TextView
import kotlin.concurrent.thread

/** A small screen that says how to add the widget, and updates it at once. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = TextView(this).apply {
            text = "ودجت الساعة والتاريخ الهجري\n\nعشان تضيفه: دوس مطوّل على الشاشة الرئيسية ← الأدوات (Widgets) ← «التاريخ الهجري» ← اسحبه للشاشة.\n\nبيتحدّث لوحده، ودوس ↻ في الودجت عشان تحدّثه بإيدك."
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F1EDE7"))
            setBackgroundColor(Color.parseColor("#141210"))
            setPadding(48, 48, 48, 48)
            textDirection = View.TEXT_DIRECTION_RTL
        }
        setContentView(text)
        thread { HijriWidget.fetch(applicationContext, true) }
    }
}
