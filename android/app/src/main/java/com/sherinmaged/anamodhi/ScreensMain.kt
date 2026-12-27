// الشاشات الرئيسية: الرئيسية، دليل المذيع، الإعدادات، التعليمات، النتيجة.
package com.sherinmaged.anamodhi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar

fun MainActivity.buildScreen(sid: String): View {
    return when (sid) {
        "home" -> pageHome()
        "guide" -> pageGuide()
        "settings" -> pageSettings()
        "help" -> pageHelp()
        "result" -> pageResult()
        "c1" -> pageC1()
        "c2" -> pageC2()
        "c3" -> pageC3()
        "c4" -> pageC4()
        "c5" -> pageC5()
        "c6" -> pageC6()
        "c7" -> pageC7()
        else -> pageHome()
    }
}

// ------------------------------------------------------------- الرئيسية
fun MainActivity.pageHome(): View {
    val (scroll, lay) = newPage()
    val name = prog.name.ifBlank { "المذيع الصغير" }
    lay.addView(label("أهلاً بك يا $name!", 20f, true, name = "ترحيب: أهلاً بك يا $name"))
    val starsTxt = "نجومك: ${prog.starsTotal()} من $MAX_TOTAL  •  ${medal(prog.starsTotal())}"
    lay.addView(label(starsTxt, 14f, true, col.gold, name = starsTxt))
    for ((i, ch) in CHALLENGES.withIndex()) {
        val best = prog.best(ch.id)
        val bestTxt = if (best > 0) "نجوم هذا التحدي: $best" else "لم يبدأ بعد"
        lay.addView(button(
            "${i + 1}. ${ch.title}: ${ch.desc} ($bestTxt)",
            "neutral", big = true,
            desc = "افتح ${ch.title}. ${ch.desc}. $bestTxt") {
            showScreen(ch.id)
        })
    }
    lay.addView(rowOf(
        button("دليل المذيع", "primary") { showScreen("guide") },
        button("الإعدادات", "gold") { showScreen("settings") },
        button("التعليمات", "accent") { showScreen("help") },
    ))
    scroll.tag = "اختر تحدياً لتبدأ التدريب."
    return scroll
}

// ------------------------------------------------------------- دليل المذيع
fun MainActivity.pageGuide(): View {
    val (scroll, lay) = newPage("دروس قصيرة تبني مهارة المذيع خطوة خطوة. اختر درساً لتقرأه أو تسمعه.")
    val box = readerBox(GUIDE_SECTIONS[0].second, "نص الدرس المختار")
    for ((title, body) in GUIDE_SECTIONS) {
        lay.addView(button(title, "neutral", desc = "اقرأ درس $title") {
            box.text = body
            box.contentDescription = "درس $title. $body"
            announce("الدرس: $title")
            speak("$title. $body")
        })
    }
    lay.addView(box)
    scroll.tag = "سبعة دروس في فنون الإذاعة."
    return scroll
}

// ------------------------------------------------------------- الإعدادات
fun MainActivity.pageSettings(): View {
    val (scroll, lay) = newPage("تعديلات مريحة للعين والأذن: الاسم، حجم الخط، المظهر، والقراءة الصوتية.")

    lay.addView(label("اسم المستخدم", 13f, true))
    val nameEdit = EditText(this)
    nameEdit.setText(prog.name)
    nameEdit.hint = "اكتب اسمك هنا"
    nameEdit.textSize = sp(15f)
    nameEdit.setTextColor(col.fg)
    nameEdit.setHintTextColor(col.muted)
    nameEdit.inputType = InputType.TYPE_CLASS_TEXT
    nameEdit.contentDescription = "حقل اسم المستخدم"
    lay.addView(nameEdit)

    lay.addView(label("حجم الخط", 13f, true))
    val sizeGroup = RadioGroup(this)
    sizeGroup.contentDescription = "حجم الخط"
    val sizeLabels = listOf("صغير", "متوسط", "كبير", "كبير جداً")
    val sizeButtons = sizeLabels.mapIndexed { i, lab ->
        val rb = RadioButton(this)
        rb.text = lab
        rb.textSize = sp(13f)
        rb.setTextColor(col.fg)
        rb.isChecked = prog.scaleIndex == i
        rb.contentDescription = "حجم الخط: $lab"
        sizeGroup.addView(rb)
        rb
    }
    lay.addView(sizeGroup)

    lay.addView(label("المظهر والألوان", 13f, true))
    val themeGroup = RadioGroup(this)
    themeGroup.contentDescription = "المظهر والألوان"
    val themeKeys = listOf("light", "dark", "hc")
    val themeLabels = listOf("فاتح", "داكن", "تباين عالٍ")
    themeKeys.mapIndexed { i, key ->
        val rb = RadioButton(this)
        rb.text = themeLabels[i]
        rb.textSize = sp(13f)
        rb.setTextColor(col.fg)
        rb.isChecked = prog.theme == key
        rb.contentDescription = "المظهر: ${themeLabels[i]}"
        themeGroup.addView(rb)
        rb
    }
    lay.addView(themeGroup)

    val ttsCb = CheckBox(this)
    ttsCb.text = "القراءة الصوتية بالعربية (تنطق النصوص لك)"
    ttsCb.textSize = sp(14f)
    ttsCb.setTextColor(col.fg)
    ttsCb.isChecked = prog.tts
    ttsCb.contentDescription = "القراءة الصوتية بالعربية. فعّل أو عطّل نطق النصوص"
    lay.addView(ttsCb)

    lay.addView(label("صوت القراءة", 13f, true))
    val voiceGroup = RadioGroup(this)
    voiceGroup.contentDescription = "صوت القراءة"
    val voiceKeys = listOf("online", "device")
    val voiceLabels = listOf(
        "صوت عصبي عالي الجودة (سلمى) — يحتاج إنترنت",
        "صوت الجهاز — يعمل بدون إنترنت",
    )
    val voiceButtons = voiceLabels.mapIndexed { i, lab ->
        val rb = RadioButton(this)
        rb.text = lab
        rb.textSize = sp(13f)
        rb.setTextColor(col.fg)
        rb.isChecked = prog.voiceEngine == voiceKeys[i]
        rb.contentDescription = "صوت القراءة: $lab"
        voiceGroup.addView(rb)
        rb
    }
    lay.addView(voiceGroup)
    if (prog.voiceEngine == "device" && !speech.arabicAvailable) {
        lay.addView(label(
            "تنبيه: لا يوجد صوت عربي مثبّت لمحرك القراءة على هذا الجهاز. " +
                "ثبّت صوتاً عربياً من إعدادات تحويل النص إلى كلام في الجهاز.",
            12f, false, col.accent))
    }

    lay.addView(label("سرعة القارئ الصوتي", 13f, true))
    val rateBar = SeekBar(this)
    rateBar.max = 9
    rateBar.progress = prog.rate - 1
    rateBar.contentDescription = "سرعة القارئ الصوتي: ${prog.rate} من 10"
    val rateLbl = label("${prog.rate}", 12f, false, col.muted, alignRight = false,
        name = "قيمة سرعة القارئ الصوتي: ${prog.rate} من 10")
    rateBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
            val value = v + 1
            rateLbl.text = "$value"
            rateLbl.contentDescription = "قيمة سرعة القارئ الصوتي: $value من 10"
            rateBar.contentDescription = "سرعة القارئ الصوتي: $value من 10"
            if (fromUser) announce("سرعة القارئ الصوتي: $value من 10")
        }
        override fun onStartTrackingTouch(sb: SeekBar?) {}
        override fun onStopTrackingTouch(sb: SeekBar?) {}
    })
    lay.addView(rateBar)
    lay.addView(rateLbl)

    lay.addView(button("حفظ الإعدادات", "primary", big = true) {
        prog.name = nameEdit.text.toString().trim()
        prog.scaleIndex = sizeButtons.indexOfFirst { it.isChecked }.coerceAtLeast(0)
        prog.theme = themeKeys[themeGroup.indexOfChild(
            themeGroup.findViewById(themeGroup.checkedRadioButtonId)).coerceAtLeast(0)]
        prog.tts = ttsCb.isChecked
        prog.rate = rateBar.progress + 1
        prog.voiceEngine = voiceKeys[voiceGroup.indexOfChild(
            voiceGroup.findViewById(voiceGroup.checkedRadioButtonId)).coerceAtLeast(0)]
        prog.save(this)
        speech.rate = prog.rate
        speech.engine = prog.voiceEngine
        playSound("positive")
        applyThemeAndRebuild()
        announce("تم حفظ الإعدادات")
    })

    lay.addView(button("تصفير نجوم التحديات", "accent", desc = "يمسح كل نجومك ويبدأ من جديد") {
        prog.perChallenge.clear()
        prog.save(this)
        playSound("end")
        announce("تم تصفير نجوم التحديات")
    })

    // التشخيص: تقرير عربي بسيط بالحالة التقنية يُنسخ أو يُشارك عند حدوث مشكلة.
    lay.addView(label("التشخيص", 13f, true))
    lay.addView(label("إذا حدثت مشكلة، انسخ التشخيص وأرسله لنا على واتساب لنفهم المشكلة ونرسل لك التحديث المناسب.",
        12f, false, col.muted))
    lay.addView(button("نسخ التشخيص", "primary",
        desc = "ينسخ تقرير التشخيص كاملاً لتلصقه في رسالة واتساب") {
        val report = Diagnostics.collect(this, prog, speech)
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("تشخيص أنا مذيع", report))
            DiagLog.log(this, "نُسخ تقرير التشخيص إلى الحافظة")
            announce("نُسخ التشخيص. افتح واتساب والصقه في الرسالة.")
        } catch (e: Exception) {
            announce("تعذّر النسخ. جرّب زر مشاركة التشخيص.")
        }
    })
    lay.addView(button("مشاركة التشخيص", "neutral",
        desc = "يفتح قائمة المشاركة لإرسال تقرير التشخيص عبر واتساب أو غيره") {
        val report = Diagnostics.collect(this, prog, speech)
        try {
            val send = Intent(Intent.ACTION_SEND)
            send.type = "text/plain"
            send.putExtra(Intent.EXTRA_TEXT, report)
            DiagLog.log(this, "فُتحت قائمة مشاركة تقرير التشخيص")
            startActivity(Intent.createChooser(send, "مشاركة التشخيص"))
        } catch (e: Exception) {
            announce("تعذّرت المشاركة. جرّب زر نسخ التشخيص.")
        }
    })
    lay.addView(label("الإعدادات والنجوم تُحفظ على جهازك.", 12f, false, col.muted))
    scroll.tag = "عدّل ثم اضغط حفظ الإعدادات."
    return scroll
}

// ------------------------------------------------------------- التعليمات
fun MainActivity.pageHelp(): View {
    val (scroll, lay) = newPage("طريقة استخدام التطبيق ونصائح الإتاحة.")
    lay.addView(readerBox(HELP_TEXT, "نص التعليمات كاملاً"))
    lay.addView(button("استمع إلى التعليمات", "gold") { speak(HELP_TEXT) })
    scroll.tag = "تعليمات الاستخدام والإتاحة."
    return scroll
}

// ------------------------------------------------------------- نتيجة التحدي
fun MainActivity.pageResult(): View {
    val cid = resultChallenge
    val attempt = resultAttempt
    val best = resultBest
    val hasRec = cid == "c1" || cid == "c7"
    val recPath = if (hasRec) WavRecorder.latestFor(this, cid + "_") else null
    val recHint = if (recPath != null) " يمكنك الضغط على «استمع إلى تسجيلك» لإعادة سماع محاولتك." else ""
    val (scroll, lay) = newPage("أفضل نتيجة لك في هذا التحدي: $best نجوم")
    lay.addView(label(resultMessage, 17f, name = "نتيجة: $resultMessage"))
    val attemptTxt = "إنجاز هذا التحدي: $attempt نجوم"
    lay.addView(label(attemptTxt, 22f, true, col.gold, alignRight = false, name = attemptTxt))
    lay.addView(label("★".repeat(attempt), 26f, true, col.gold, alignRight = false,
        name = "$attempt من $MAX_STARS نجوم"))
    val totalTxt = "مجموع نجومك الآن: ${prog.starsTotal()} من $MAX_TOTAL، ${medal(prog.starsTotal())}"
    lay.addView(label(totalTxt, 14f, name = totalTxt))
    if (recPath != null) {
        lay.addView(button("استمع إلى تسجيلك", "gold",
            desc = "استمع إلى تسجيلك المحفوظ في هذا التحدي") {
            val ok = RecordingPlayer.play(recPath)
            announce(if (ok) "يُشغَّل تسجيلك الآن." else "تعذّر تشغيل التسجيل.")
        })
    }
    lay.addView(button("أعد التحدي", "primary", big = true) { showScreen(cid) })
    val ids = CHALLENGES.map { it.id }
    val nextId = ids[(ids.indexOf(cid) + 1) % ids.size]
    lay.addView(button("التحدي التالي", "gold", big = true) { showScreen(nextId) })
    lay.addView(button("العودة للرئيسية", "neutral") { showScreen("home") })
    scroll.tag = "نتيجة التحدي. $resultMessage حصلت على $attempt من $MAX_STARS نجوم.$recHint"
    return scroll
}
