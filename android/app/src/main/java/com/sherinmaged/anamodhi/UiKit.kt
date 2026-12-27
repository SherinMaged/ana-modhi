// أدوات بناء الواجهة: أزرار وعناوين وصناديق قراءة قابلة للوصول.
// كل عنصر له وصف مقروء لـ TalkBack، والتصميم يتبع مظهر التطبيق وحجم الخط.
package com.sherinmaged.anamodhi

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.method.ScrollingMovementMethod
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

fun MainActivity.sp(base: Float): Float = base * SCALE_FACTORS[prog.scaleIndex]

fun MainActivity.label(
    text: String,
    size: Float = 14f,
    bold: Boolean = false,
    color: Int? = null,
    focusable: Boolean = true,
    name: String? = null,
    alignRight: Boolean = true,
): TextView {
    val tv = TextView(this)
    tv.text = text
    tv.textSize = sp(size)
    tv.setTextColor(color ?: col.fg)
    if (bold) tv.typeface = Typeface.DEFAULT_BOLD
    tv.isFocusable = focusable
    tv.contentDescription = name ?: text
    tv.gravity = if (alignRight) Gravity.RIGHT else Gravity.CENTER
    tv.setPadding(dp(4), dp(4), dp(4), dp(4))
    val lp = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    lp.setMargins(0, dp(4), 0, dp(4))
    tv.layoutParams = lp
    return tv
}

fun MainActivity.button(
    text: String,
    kind: String = "primary",
    big: Boolean = false,
    desc: String? = null,
    onClick: () -> Unit,
): TextView {
    val b = TextView(this)
    b.text = text
    b.textSize = sp(if (big) 17f else 14f)
    b.typeface = Typeface.DEFAULT_BOLD
    b.gravity = Gravity.CENTER
    b.isFocusable = true
    b.isClickable = true
    b.contentDescription = desc?.let { "$text. $it" } ?: text
    val (bg, fg) = when (kind) {
        "primary" -> col.primary to readableOn(col.primary)
        "gold" -> col.gold to readableOn(col.gold)
        "accent" -> col.accent to readableOn(col.accent)
        else -> col.card to col.fg
    }
    b.setTextColor(fg)
    val d = GradientDrawable()
    d.setColor(bg)
    d.cornerRadius = dp(12).toFloat()
    d.setStroke(dp(1), if (kind == "neutral") col.line else bg)
    b.background = d
    b.minHeight = dp(if (big) 64 else 52)
    b.setPadding(dp(12), dp(8), dp(12), dp(8))
    val lp = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    lp.setMargins(0, dp(6), 0, dp(6))
    b.layoutParams = lp
    b.setOnClickListener { onClick() }
    return b
}

fun MainActivity.rowOf(vararg views: View): LinearLayout {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    for (v in views) {
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(dp(4), dp(6), dp(4), dp(6))
        v.layoutParams = lp
        row.addView(v)
    }
    return row
}

// صندوق قراءة للنصوص الطويلة: قابل للتحديد والتمرير ويصله TalkBack.
fun MainActivity.readerBox(text: String, name: String, minHeightDp: Int = 170): TextView {
    val tv = TextView(this)
    tv.text = text
    tv.textSize = sp(15f)
    tv.setTextColor(col.fg)
    tv.setTextIsSelectable(true)
    tv.movementMethod = ScrollingMovementMethod()
    tv.isFocusable = true
    tv.contentDescription = name
    tv.gravity = Gravity.RIGHT
    tv.setPadding(dp(14), dp(14), dp(14), dp(14))
    val d = GradientDrawable()
    d.setColor(col.card)
    d.cornerRadius = dp(12).toFloat()
    d.setStroke(dp(1), col.line)
    tv.background = d
    tv.minHeight = dp(minHeightDp)
    tv.maxHeight = dp(320)
    val lp = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    lp.setMargins(0, dp(6), 0, dp(6))
    tv.layoutParams = lp
    return tv
}

// بطاقة نصية بارزة (الحرف الكبير، الجملة، النشرة المختارة).
fun MainActivity.card(text: String, size: Float, color: Int?, name: String): TextView {
    val tv = label(text, size, true, color, focusable = true, name = name, alignRight = false)
    val d = GradientDrawable()
    d.setColor(col.card)
    d.cornerRadius = dp(12).toFloat()
    d.setStroke(dp(1), col.line)
    tv.background = d
    tv.setPadding(dp(14), dp(14), dp(14), dp(14))
    return tv
}

fun MainActivity.hint(text: String): TextView =
    label("نصيحة: $text", 12f, false, col.muted)

fun MainActivity.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun readableOn(bg: Int): Int {
    val r = android.graphics.Color.red(bg) / 255.0
    val g = android.graphics.Color.green(bg) / 255.0
    val b = android.graphics.Color.blue(bg) / 255.0
    fun ch(x: Double) = if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4)
    val lum = 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)
    return if (lum > 0.35) android.graphics.Color.parseColor("#101418")
    else android.graphics.Color.WHITE
}

// هيكل شاشة: تمرير عمودي، عنوان فرعي اختياري، ثم المحتوى.
fun MainActivity.newPage(subtitle: String = ""): Pair<ScrollView, LinearLayout> {
    val scroll = ScrollView(this)
    scroll.setBackgroundColor(col.bg)
    val lay = LinearLayout(this)
    lay.orientation = LinearLayout.VERTICAL
    lay.setPadding(dp(16), dp(8), dp(16), dp(24))
    lay.layoutDirection = View.LAYOUT_DIRECTION_RTL
    scroll.addView(lay)
    if (subtitle.isNotEmpty()) {
        lay.addView(label(subtitle, 13f, false, col.muted, name = "تعليمات الشاشة: $subtitle"))
    }
    return scroll to lay
}
