package com.sanabel.hijriwidget

// Written by genres.py: the color themes of the widget.

data class Theme(val key: String, val name: String, val bg: Int, val card: Int, val pill: Int,
    val ink: Int, val soft: Int, val accent: Int, val second: Int, val pillInk: Int, val pillAccent: Int,
    val top: Int, val bottom: Int, val light: Boolean)

val THEMES = listOf(
    Theme("gold", "ذهبي ليلي", R.drawable.bg_gold_26, R.drawable.card_gold_26, R.drawable.pill_gold, 0xFFF2EEE8.toInt(), 0xFFB8AFA3.toInt(), 0xFFE2B24E.toInt(), 0xFFC9B8F0.toInt(), 0xFF3A2C17.toInt(), 0xFF8A5A12.toInt(), 0xFF2B2219.toInt(), 0xFF110D0A.toInt(), false),
    Theme("green", "أخضر وذهبي", R.drawable.bg_green_26, R.drawable.card_green_26, R.drawable.pill_green, 0xFFF1F7F3.toInt(), 0xFFA9C7B8.toInt(), 0xFFE2C275.toInt(), 0xFFA8E6C9.toInt(), 0xFF10301F.toInt(), 0xFF10301F.toInt(), 0xFF0F4232.toInt(), 0xFF05201A.toInt(), false),
    Theme("navy", "كحلي", R.drawable.bg_navy_26, R.drawable.card_navy_26, R.drawable.pill_navy, 0xFFEEF3FF.toInt(), 0xFF9FB0CF.toInt(), 0xFF8FBCFF.toInt(), 0xFFC7D7F5.toInt(), 0xFF14213D.toInt(), 0xFF2A4C8F.toInt(), 0xFF1A2A4F.toInt(), 0xFF0A1126.toInt(), false),
    Theme("purple", "بنفسجي", R.drawable.bg_purple_26, R.drawable.card_purple_26, R.drawable.pill_purple, 0xFFF7F0FF.toInt(), 0xFFBFAED3.toInt(), 0xFFF2B5D4.toInt(), 0xFFD7C3F7.toInt(), 0xFF3B1E54.toInt(), 0xFF6A2E5C.toInt(), 0xFF45225F.toInt(), 0xFF1A0C29.toInt(), false),
    Theme("teal", "فيروزي", R.drawable.bg_teal_26, R.drawable.card_teal_26, R.drawable.pill_teal, 0xFFEEF9F8.toInt(), 0xFF9CC4C1.toInt(), 0xFFF4D58D.toInt(), 0xFF9EE6E0.toInt(), 0xFF0B3036.toInt(), 0xFF6B4A0E.toInt(), 0xFF0F5560.toInt(), 0xFF05272D.toInt(), false),
    Theme("black", "أسود", R.drawable.bg_black_26, R.drawable.card_black_26, R.drawable.pill_black, 0xFFFFFFFF.toInt(), 0xFFA0A0A0.toInt(), 0xFFFFC857.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFC857.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), false),
    Theme("sand", "رملي فاتح", R.drawable.bg_sand_26, R.drawable.card_sand_26, R.drawable.pill_sand, 0xFF2A2116.toInt(), 0xFF6E6250.toInt(), 0xFF9A6A1E.toInt(), 0xFF5D4590.toInt(), 0xFFF7F0E3.toInt(), 0xFFE2B24E.toInt(), 0xFFF7F0E3.toInt(), 0xFFE8DAC0.toInt(), true),
    Theme("white", "أبيض", R.drawable.bg_white_26, R.drawable.card_white_26, R.drawable.pill_white, 0xFF1C1C1E.toInt(), 0xFF6B6B70.toInt(), 0xFFA8731A.toInt(), 0xFF4B3F99.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFC857.toInt(), 0xFFFFFFFF.toInt(), 0xFFEEEEF3.toInt(), true),
    Theme("clear", "شفاف", 0, R.drawable.card_clear_26, R.drawable.pill_clear, 0xFFFFFFFF.toInt(), 0xFFE6E6E6.toInt(), 0xFFFFD27A.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD27A.toInt(), 0x00000000.toInt(), 0x00000000.toInt(), false)
)
