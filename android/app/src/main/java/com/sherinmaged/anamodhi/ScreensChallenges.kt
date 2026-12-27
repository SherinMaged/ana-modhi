// شاشات التحديات السبعة: منقولة سلوكاً عن ana_modhi_qt.py.
// أرقام النجوم والرسائل العربية مطابقة للنسخة الأصلية.
package com.sherinmaged.anamodhi

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.CheckBox
import java.io.File

private val mainHandler = Handler(Looper.getMainLooper())

// ------------------------------------------------------------- تحدي 1: سرعة النشرة
fun MainActivity.pageC1(): View {
    val (scroll, lay) = newPage(
        "اقرأ النشرة بصوت مرتفع ثم اضغط «انتهيت» ليحسب التطبيق سرعتك (كلمة في الدقيقة).")
    val st = object {
        var idx = 0
        var startMs = 0L
        var reading = false
        var rec: WavRecorder? = null
        var path: String? = null
        var micOk = false
        var micWhy = ""
        var transcribing = false
        var token = 0
    }
    val body = readerBox(BULLETINS[0].second, "نص النشرة: ${BULLETINS[0].first}، للقراءة فقط")
    val meta = label("", 12f, false, col.muted)
    val result = label("", 15f, true, col.accent, name = "نتيجة القراءة")

    fun savedRec() = WavRecorder.latestFor(this, "c1_")

    lateinit var startBtn: View
    lateinit var playRec: View

    fun load(idx: Int, talk: Boolean = true) {
        st.idx = idx
        st.token++
        st.reading = false
        st.transcribing = false
        val (title, text) = BULLETINS[idx]
        body.text = text
        body.contentDescription = "نص النشرة: $title، للقراءة فقط"
        meta.text = "نشرة: $title   (عدد كلمات النص: ${text.split(" ").size})"
        meta.contentDescription = meta.text
        result.text = ""
        result.contentDescription = "نتيجة القراءة"
        playRec.visibility = if (savedRec() != null) View.VISIBLE else View.GONE
        if (talk) announce("النشرة: $title")
    }

    fun toggle() {
        if (!st.reading) {
            if (st.transcribing) return
            requestMicThen {
                st.path = WavRecorder.newPath(this, "c1_")
                val rec = WavRecorder {
                    // إيقاف تلقائي عند 30 ثانية: نفس سقف الأمان في ويندوز.
                    mainHandler.post {
                        if (st.reading) {
                            announce("توقف التسجيل تلقائياً عند 30 ثانية.")
                            toggle()
                        }
                    }
                }
                val (ok, why) = rec.start(st.path!!)
                st.micOk = ok
                st.micWhy = why
                st.rec = if (ok) rec else null
                if (!ok) rec.cancel()
                st.startMs = SystemClock.elapsedRealtime()
                st.reading = true
                playSound("start")
                (startBtn as? android.widget.TextView)?.text = "انتهيت من القراءة"
                startBtn.contentDescription = "انتهيت من القراءة"
                if (ok) {
                    result.text = "اقرأ الآن بصوت مرتفع وواضح…"
                    announce("بدأ التوقيت والتسجيل. اقرأ الآن بصوت مرتفع، واضغط «انتهيت من القراءة» عندما تنتهي.")
                } else {
                    result.text = "الميكروفون غير متاح ($why)، فسيُحسب الوقت فقط دون عدّ الكلمات."
                    announce("بدأ الوقت. الميكروفون غير متاح، فلن يُحسب عدد الكلمات.")
                }
            }
            return
        }
        // الإيقاف
        st.reading = false
        val el = (SystemClock.elapsedRealtime() - st.startMs) / 1000.0
        val rec = st.rec
        val path = st.path
        (startBtn as? android.widget.TextView)?.text = "ابدأ القراءة مرة أخرى"
        startBtn.contentDescription = "ابدأ القراءة مرة أخرى"
        if (rec == null || path == null) {
            announce("سُجّل وقتك. الميكروفون لم يعمل، فلم يُسجَّل صوتك هذه المرة.")
            finishChallenge("c1", 0,
                "سُجّل وقتك: ${el.toInt()} ثانية. لم يعمل الميكروفون (${st.micWhy.ifBlank { "غير متاح" }})، " +
                    "فلم يُسجَّل صوتك. تأكّد من إذن الميكروفون ثم جرّب مرة أخرى.")
            return
        }
        rec.stop(join = true)
        st.rec = null
        val f = File(path)
        val saved = f.exists() && WavRecorder.wavIsValid(f)
        if (!saved) {
            announce("سُجّل وقتك. لم يُحفظ تسجيل صوتي واضح، فلا يمكن حساب عدد الكلمات.")
            finishChallenge("c1", 0,
                "سُجّل وقتك: ${el.toInt()} ثانية. لم يُحفظ تسجيلك، لذلك لم نحسب عدد الكلمات. " +
                    "تأكّد من أن الميكروفون يعمل ثم جرّب مرة أخرى.")
            return
        }
        WavRecorder.keepRecent(this, "c1_", 10)
        playRec.visibility = View.VISIBLE
        if (!VoskStt.available(this)) {
            announce("سُجّل وقتك. نموذج التعرف العربي غير مثبّت، فلا نحسب عدد الكلمات.")
            finishChallenge("c1", 0,
                "سُجّل وقتك: ${el.toInt()} ثانية. تسجيلك محفوظ، لكن نموذج التعرف العربي غير مثبّت بعد، " +
                    "لذلك لم نحسب عدد الكلمات ولا نذكر سرعة. نزّل النموذج من الزر أسفل النشرة ثم جرّب مرة أخرى.")
            return
        }
        st.transcribing = true
        st.token++
        val token = st.token
        result.text = "جارٍ تفريغ تسجيلك إلى نص…"
        result.contentDescription = "جارٍ تفريغ تسجيلك إلى نص"
        announce("جارٍ تفريغ تسجيلك. انتظر قليلاً، أول مرة قد تستغرق وقتاً لتحميل النموذج.")
        Thread {
            val wavSecs = WavRecorder.wavSeconds(f)
            val info = VoskStt.transcribe(this, path, if (wavSecs > 0) wavSecs else el)
            mainHandler.post {
                if (token != st.token || current != "c1") return@post
                st.transcribing = false
                val secs = if (info.seconds > 0) info.seconds else el
                if (!info.ok) {
                    finishChallenge("c1", 0, "سُجّل وقتك: ${secs.toInt()} ثانية. ${info.error}")
                    return@post
                }
                if (info.words <= 0) {
                    finishChallenge("c1", 0,
                        "سُجّل وقتك: ${secs.toInt()} ثانية. لم نسمع كلاماً واضحاً في التسجيل، " +
                            "فلا يمكن حساب عدد الكلمات. اقرأ بصوت أعلى قرب الميكروفون.")
                    return@post
                }
                val wpm = wordsPerMinute(info.words, secs)
                val stars = starsForWpm(wpm)
                val praise = if (stars == 3) "أنت في سرعة المذيع الصغير الممتازة!"
                else "استمر في التدريب فالسرعة تتحسن بالتكرار."
                finishChallenge("c1", stars,
                    "قرأت ${wordsPhrase(info.words)} في ${secs.toInt()} ثانية، أي نحو $wpm كلمة في الدقيقة. $praise")
            }
        }.start()
    }

    startBtn = button("ابدأ القراءة", "primary", big = true) { toggle() }
    playRec = button("استمع إلى تسجيلك", "gold", desc = "استمع إلى تسجيلك المحفوظ") {
        val p = savedRec()
        if (p != null) {
            val ok = RecordingPlayer.play(p)
            announce(if (ok) "يُشغَّل تسجيلك الآن." else "تعذّر تشغيل التسجيل.")
        } else {
            announce("لا يوجد تسجيل محفوظ بعد.")
        }
    }
    playRec.visibility = if (savedRec() != null) View.VISIBLE else View.GONE

    lay.addView(body)
    lay.addView(meta)
    lay.addView(result)
    lay.addView(startBtn)
    lay.addView(playRec)
    lay.addView(rowOf(
        button("استمع إلى النص", "gold") { speak(BULLETINS[st.idx].second) },
        button("نشرة أخرى", "neutral") { load((st.idx + 1) % BULLETINS.size) },
    ))
    // تثبيت النموذج: يظهر فقط ما دام النموذج غير مثبّت.
    if (!VoskStt.available(this)) {
        val dl = button("تنزيل نموذج التعرف العربي (مرة واحدة)", "accent",
            desc = "ينزّل نموذجاً صغيراً للتعرف على الكلام العربي دون إنترنت بعد ذلك") {
            ModelDownloader.download(this,
                onProgress = { msg -> mainHandler.post { announce(msg) } },
                onDone = { ok, msg -> mainHandler.post {
                    announce(msg)
                    if (ok) applyThemeAndRebuild()
                } })
        }
        lay.addView(dl)
        lay.addView(label(
            "لحساب عدد الكلمات من صوتك يحتاج التطبيق نموذج تعرف عربياً (يُنزَّل مرة واحدة ويعمل بعدها دون إنترنت).",
            12f, false, col.muted))
    }
    scroll.tag = "اقرأ النشرة ثم اضغط انتهيت."
    load(0, talk = false)
    return scroll
}

// ------------------------------------------------------------- تحدي 2: مخارج الحروف
fun MainActivity.pageC2(): View {
    val (scroll, lay) = newPage("استمع للحرف والجملة، اقرأهما بوضوح وبصوت عالٍ، ثم قيّم أداءك.")
    val st = object {
        var i = 0
        var acc = 0
    }
    val big = card(LETTERS[0].first, 44f, col.accent, "الحرف: ${LETTERS[0].first}")
    val sent = card(LETTERS[0].second, 17f, col.fg, "جملة التدريب: ${LETTERS[0].second}")
    val pos = label("الحرف 1 من ${LETTERS.size}", 12f, false, col.muted, alignRight = false)

    fun hearNow() {
        val (letter, word) = LETTERS[st.i]
        speak("اقرأ معي. $letter. ثم الجملة: $word")
        announce("الحرف $letter. الجملة: $word")
    }

    fun choose(stars: Int) {
        st.acc += stars
        playSound(if (stars >= 2) "correct" else "positive")
        if (st.i + 1 < LETTERS.size) {
            st.i++
            val (letter, word) = LETTERS[st.i]
            big.text = letter
            big.contentDescription = "الحرف: $letter"
            sent.text = word
            sent.contentDescription = "جملة التدريب: $word"
            pos.text = "الحرف ${st.i + 1} من ${LETTERS.size}"
            pos.contentDescription = pos.text
            announce("الحرف ${st.i + 1} من ${LETTERS.size}: $letter")
        } else {
            val total = (Math.round(st.acc.toFloat() / LETTERS.size)).coerceIn(1, 3)
            finishChallenge("c2", total,
                "أكملت تدريب مخارج الحروف الثمانية. أعد كل حرف كل يوم حتى يصبح نطقه تلقائياً.")
        }
    }

    lay.addView(big)
    lay.addView(sent)
    lay.addView(pos)
    lay.addView(button("استمع إلى الحرف والجملة", "gold", big = true) { hearNow() })
    lay.addView(rowOf(
        button("ممتاز", "primary", big = true, desc = "قيّم أداءك بممتاز") { choose(3) },
        button("جيد", "gold", big = true, desc = "قيّم أداءك بجيد") { choose(2) },
        button("أحتاج تدريباً", "accent", big = true, desc = "قيّم أداءك بأحتاج تدريباً") { choose(1) },
    ))
    lay.addView(hint("ضع يدك على حلقك وتأكد أن الحروف النغمة مثل «ض» و«ق» تهتز بوضوح."))
    scroll.tag = "ثمانية حروف صعبة للتدريب على مخارجها."
    return scroll
}

// ------------------------------------------------------------- تحدي 3: النبرة والتلوين
fun MainActivity.pageC3(): View {
    val (scroll, lay) = newPage("لكل جملة نبرة خاصة. استمع إلى النموذج، أعد القراءة بالإحساس نفسه، ثم قيّم نفسك.")
    val st = object {
        var i = 0
        var acc = 0
    }
    val big = card(EMOTIONS[0].first, 24f, col.accent, "المشهد: ${EMOTIONS[0].first}")
    val sent = card(EMOTIONS[0].second, 17f, col.fg, "الجملة: ${EMOTIONS[0].second}")
    val pos = label("المشهد 1 من ${EMOTIONS.size}", 12f, false, col.muted, alignRight = false)

    fun hearNow() {
        val (nm, phrase) = EMOTIONS[st.i]
        speak("أداء بالشعور: $nm. $phrase")
        announce("النبرة: $nm. الجملة: $phrase")
    }

    fun choose(stars: Int) {
        st.acc += stars
        playSound(if (stars >= 2) "correct" else "positive")
        if (st.i + 1 < EMOTIONS.size) {
            st.i++
            val (nm, phrase) = EMOTIONS[st.i]
            big.text = nm
            big.contentDescription = "المشهد: $nm"
            sent.text = phrase
            sent.contentDescription = "الجملة: $phrase"
            pos.text = "المشهد ${st.i + 1} من ${EMOTIONS.size}"
            pos.contentDescription = pos.text
            announce("المشهد ${st.i + 1} من ${EMOTIONS.size}: $nm")
        } else {
            val total = (Math.round(st.acc.toFloat() / EMOTIONS.size)).coerceIn(1, 3)
            finishChallenge("c3", total,
                "أتقنت المشاهد الأربعة. المذيع الجيد يعرف متى يفرح ومتى يحزن بصوته فقط.")
        }
    }

    lay.addView(big)
    lay.addView(sent)
    lay.addView(pos)
    lay.addView(button("استمع إلى النموذج", "gold", big = true) { hearNow() })
    lay.addView(rowOf(
        button("ممتاز", "primary", big = true, desc = "قيّم أداءك بممتاز") { choose(3) },
        button("جيد", "gold", big = true, desc = "قيّم أداءك بجيد") { choose(2) },
        button("أحتاج تدريباً", "accent", big = true, desc = "قيّم أداءك بأحتاج تدريباً") { choose(1) },
    ))
    scroll.tag = "أربعة مشاهد بمشاعر مختلفة."
    return scroll
}

// ------------------------------------------------------------- تحدي 4: علامات الوقف
fun MainActivity.pageC4(): View {
    val (scroll, lay) = newPage("أين تقف وقفة تساعد السامع على فهم المعنى؟ اختر الموضع الصحيح.")
    val st = object {
        var q = 0
        var correct = 0
    }
    val txt = card("", 18f, col.fg, "جملة التدريب")
    val qst = label("", 13f, false, col.muted, name = "السؤال")
    val fb = label("", 15f, true, col.accent, name = "نتيجة الإجابة")
    val pos = label("", 12f, false, col.muted, alignRight = false)
    val opt = Array(3) { button("", "neutral") {} }
    val adv = Handler(Looper.getMainLooper())
    var pending: Runnable? = null
    lateinit var showQ: (Int) -> Unit

    fun endQuiz() {
        val c = st.correct
        val stars = if (c >= 5) 3 else if (c >= 4) 2 else if (c >= 3) 1 else 0
        finishChallenge("c4", stars, "أصبت $c من ${STOP_QUIZ.size}.")
    }

    fun nextQ() {
        if (st.q + 1 < STOP_QUIZ.size) {
            st.q++
            showQ(st.q)
        } else {
            endQuiz()
        }
    }

    fun answer(text: String) {
        val qu = STOP_QUIZ[st.q]
        if (text == qu.right) {
            st.correct++
            playSound("correct")
            fb.text = "أحسنت! وقعت وقفتك في المكان الصحيح."
        } else {
            playSound("wrong")
            fb.text = "الموضع الصحيح هو: ${qu.right}."
        }
        fb.contentDescription = "نتيجة الإجابة: ${fb.text}"
        for (b in opt) b.isEnabled = false
        announce(fb.text.toString())
        val r = Runnable { nextQ() }
        pending = r
        adv.postDelayed(r, 2600)
    }

    showQ = label@{ i: Int ->
        val qu = STOP_QUIZ[i]
        txt.text = qu.sentence
        txt.contentDescription = "جملة التدريب: ${qu.sentence}"
        qst.text = qu.question
        qst.contentDescription = "السؤال: ${qu.question}"
        fb.text = ""
        fb.contentDescription = "نتيجة الإجابة"
        pos.text = "السؤال ${i + 1} من ${STOP_QUIZ.size}"
        pos.contentDescription = pos.text
        val opts = rotated(listOf(qu.right, qu.wrong1, qu.wrong2), i)
        for ((k, b) in opt.withIndex()) {
            (b as? android.widget.TextView)?.text = opts[k]
            b.contentDescription = "الخيار ${k + 1}: ${opts[k]}"
            b.isEnabled = true
            b.setOnClickListener { answer(opts[k]) }
        }
        announce("السؤال ${i + 1} من ${STOP_QUIZ.size}. ${qu.question}")
    }

    lay.addView(txt)
    lay.addView(qst)
    lay.addView(fb)
    lay.addView(pos)
    for (b in opt) lay.addView(b)
    scroll.viewTreeObserver.addOnGlobalFocusChangeListener { _, _ ->
        if (current != "c4") {
            pending?.let { adv.removeCallbacks(it) }
        }
    }
    scroll.tag = "خمسة أسئلة عن مواضع الوقف."
    showQ(0)
    return scroll
}

// ------------------------------------------------------------- تحدي 5: الأذن المدربة
fun MainActivity.pageC5(): View {
    val (scroll, lay) = newPage("اضغط «استمع» لتسمع الكلمة مرتين، ثم اختر من الخيارات ما سمعته بالضبط.")
    val st = object {
        var q = 0
        var correct = 0
    }
    val txt = card("؟", 26f, col.accent, "الكلمة المخفية")
    val fb = label("", 15f, true, col.accent, name = "نتيجة الإجابة")
    val pos = label("", 12f, false, col.muted, alignRight = false)
    val opt = Array(3) { button("", "neutral") {} }
    val adv = Handler(Looper.getMainLooper())
    var pending: Runnable? = null
    lateinit var showQ: (Int) -> Unit

    fun hearNow() {
        val word = LISTEN_QUIZ[st.q].word
        speak("$word، $word")
        announce("استمع جيداً ثم اختر ما سمعته.")
    }

    fun endQuiz() {
        val c = st.correct
        val stars = if (c >= 5) 3 else if (c >= 4) 2 else if (c >= 3) 1 else 0
        finishChallenge("c5", stars, "أصبت $c من ${LISTEN_QUIZ.size}.")
    }

    fun nextQ() {
        if (st.q + 1 < LISTEN_QUIZ.size) {
            st.q++
            showQ(st.q)
        } else {
            endQuiz()
        }
    }

    fun answer(text: String) {
        val qu = LISTEN_QUIZ[st.q]
        if (text == qu.word) {
            st.correct++
            playSound("correct")
            fb.text = "أحسنت! سمعت الكلمة سماعاً صحيحاً."
        } else {
            playSound("wrong")
            fb.text = "الكلمة الصحيحة هي: ${qu.word}."
        }
        fb.contentDescription = "نتيجة الإجابة: ${fb.text}"
        for (b in opt) b.isEnabled = false
        announce(fb.text.toString())
        val r = Runnable { nextQ() }
        pending = r
        adv.postDelayed(r, 2600)
    }

    showQ = label2@{ i: Int ->
        val qu = LISTEN_QUIZ[i]
        fb.text = ""
        fb.contentDescription = "نتيجة الإجابة"
        pos.text = "السؤال ${i + 1} من ${LISTEN_QUIZ.size}"
        pos.contentDescription = pos.text
        for ((k, b) in opt.withIndex()) {
            (b as? android.widget.TextView)?.text = qu.options[k]
            b.contentDescription = "الخيار ${k + 1}: ${qu.options[k]}"
            b.isEnabled = true
            b.setOnClickListener { answer(qu.options[k]) }
        }
        announce("السؤال ${i + 1} من ${LISTEN_QUIZ.size}. اضغط استمع لتسمع الكلمة.")
    }

    lay.addView(txt)
    lay.addView(fb)
    lay.addView(pos)
    lay.addView(button("استمع", "gold", big = true) { hearNow() })
    for (b in opt) lay.addView(b)
    scroll.viewTreeObserver.addOnGlobalFocusChangeListener { _, _ ->
        if (current != "c5") {
            pending?.let { adv.removeCallbacks(it) }
        }
    }
    scroll.tag = "خمس كلمات متقاربة الأصوات."
    showQ(0)
    return scroll
}

// ------------------------------------------------------------- تحدي 6: الأداء أمام الكاميرا
fun MainActivity.pageC6(): View {
    val (scroll, lay) = newPage("اختر نشرة، قف أمام المرآة، أَدِّ النشرة، ثم علّم على ما أنجزته.")
    val st = object {
        var sel = 0
    }
    val selTxt = card("", 15f, col.fg, "النشرة المختارة")

    fun choose(i: Int, talk: Boolean = true) {
        st.sel = i
        playSound("positive")
        selTxt.text = "النشرة المختارة: ${BULLETINS[i].first}\n${BULLETINS[i].second}"
        selTxt.contentDescription = "النشرة المختارة: ${BULLETINS[i].first}"
        if (talk) announce("النشرة المختارة: ${BULLETINS[i].first}")
    }

    for ((i, b) in BULLETINS.withIndex()) {
        lay.addView(button(b.first, "neutral", desc = "اختر ${b.first}") { choose(i) })
    }
    lay.addView(selTxt)
    lay.addView(label("قف أمام المرآة وأدِّ النشرة كاملة، ثم علّم على ما أنجزته:",
        14f, true, name = "تعليمات الأداء"))
    val checks = SELFCHECK.map { item ->
        val cb = CheckBox(this)
        cb.text = item
        cb.textSize = sp(13f)
        cb.setTextColor(col.fg)
        cb.contentDescription = item
        lay.addView(cb)
        cb
    }
    lay.addView(button("انتهيت من الأداء", "primary", big = true) {
        val n = checks.count { it.isChecked }
        val stars = if (n >= 4) 3 else if (n >= 2) 2 else 1
        finishChallenge("c6", stars,
            "أكملت $n بنود من أصل ${SELFCHECK.size} من أداء المذيع المحترف.")
    })
    scroll.tag = "اختر نشرة وأدّها أمام المرآة."
    choose(0, talk = false)
    return scroll
}

// ------------------------------------------------------------- تحدي 7: المذيع الصغير
fun MainActivity.pageC7(): View {
    val (scroll, lay) = newPage("اقرأ جملة قصيرة بصوتك أنت، سجّلها، ثم استمع إليها. مشروعك الأول كمذيع!")
    val st = object {
        var sent = 0
        var rec: WavRecorder? = null
        var path: String? = null
        var recording = false
    }
    val picks = CHILD_SENTENCES.take(3)
    lay.addView(label(
        "مرحباً يا مذيع صغير! اختر جملة، اقرأها بصوتك، ثم سجّلها. تُحسب لك نجوم على تسجيلك.",
        16f, true, col.primary,
        name = "مقدمة تحدي المذيع الصغير: اختر جملة واقرأها بصوتك ثم سجّلها"))
    lay.addView(label(
        "اقرأ الجملة بصوت واضح، ثم اضغط زر ابدأ التسجيل، وتكلّم في الميكروفون، " +
            "ثم اضغط زر إيقاف التسجيل لحفظ صوتك.", 13f, false, col.muted))
    val sentCard = card(picks[0], 18f, col.accent, "الجملة المطلوبة: ${picks[0]}")
    lay.addView(sentCard)
    lay.addView(rowOf(
        button("جملة أخرى", "neutral") {
            st.sent = (st.sent + 1) % picks.size
            sentCard.text = picks[st.sent]
            sentCard.contentDescription = "الجملة المطلوبة: ${picks[st.sent]}"
            announce("الجملة: ${picks[st.sent]}")
        },
        button("استمع إلى الجملة", "gold") { speak(picks[st.sent]) },
    ))
    val clock = label("", 16f, true, col.fg, alignRight = false, name = "مدة التسجيل")
    lay.addView(clock)

    fun stopRecord() {
        val rec = st.rec ?: return
        st.recording = false
        rec.stop(join = true)
        st.rec = null
        val path = st.path
        val f = path?.let { File(it) }
        val secs = if (f != null && f.exists()) WavRecorder.wavSeconds(f) else 0.0
        if (f == null || !f.exists() || !WavRecorder.wavIsValid(f)) {
            announce("لم يُحفظ تسجيل واضح. تأكّد من إذن الميكروفون ثم أعد المحاولة.")
            playSound("end")
            return
        }
        WavRecorder.keepRecent(this, "c7_", 10)
        clock.text = "${secs.toInt()} ثانية"
        clock.contentDescription = "مدة التسجيل: ${secs.toInt()} ثانية"
        val (stars, praise) = when {
            secs < 2 -> 1 to "سجّلت قليلاً جداً، اقرأ الجملة كاملةً ثم أعد المحاولة."
            secs < 6 -> 2 to "تسجيلك جيد، اقرأها مرة أخرى لتحصل على نجمة إضافية."
            else -> 3 to "رائع، تسجيلك كامل وواضح. أنت مذيع حقيقي."
        }
        playSound(if (stars == 3) "applause" else "positive")
        finishChallenge("c7", stars, praise)
    }

    var recBtn: View? = null
    recBtn = button("ابدأ التسجيل", "primary", big = true) {
        if (!st.recording) {
            requestMicThen {
                st.path = WavRecorder.newPath(this, "c7_")
                val rec = WavRecorder {
                    mainHandler.post {
                        if (st.recording) {
                            announce("توقف التسجيل تلقائياً عند 30 ثانية.")
                            stopRecord()
                        }
                    }
                }
                val (ok, why) = rec.start(st.path!!)
                if (!ok) {
                    rec.cancel()
                    announce("تعذّر بدء التسجيل: $why")
                    return@requestMicThen
                }
                st.rec = rec
                st.recording = true
                playSound("start")
                (recBtn as? android.widget.TextView)?.text = "إيقاف التسجيل"
                recBtn?.contentDescription = "إيقاف التسجيل"
                announce("بدأ التسجيل. تكلّم الآن بصوت واضح.")
            }
        } else {
            (recBtn as? android.widget.TextView)?.text = "ابدأ التسجيل"
            recBtn?.contentDescription = "ابدأ التسجيل"
            stopRecord()
        }
    }
    lay.addView(recBtn)
    lay.addView(button("استمع إلى آخر تسجيل", "gold") {
        val p = WavRecorder.latestFor(this, "c7_")
        if (p != null) {
            val ok = RecordingPlayer.play(p)
            announce(if (ok) "يُشغَّل تسجيلك الآن." else "تعذّر تشغيل التسجيل.")
        } else {
            announce("لا يوجد تسجيل محفوظ بعد.")
        }
    })
    scroll.tag = "سجّل جملة قصيرة بصوتك."
    return scroll
}
