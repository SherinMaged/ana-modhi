// القراءة الصوتية العربية داخل التطبيق.
// محركان يختار المستخدم بينهما من شاشة الإعدادات:
//   online  — صوت عصبي عالي الجودة (سلمى المصرية عبر EdgeSalma)، يحتاج إنترنت؛
//   device  — محرك TTS المثبت على الجهاز (صوت Google العربي أو غيره)، يعمل دون إنترنت.
// عند فشل الصوت العصبي (انقطاع نت أو مشكلة خدمة) نرجع تلقائياً لصوت الجهاز
// لنفس النص حتى لا يضيع الإعلان على المستخدم.
package com.sherinmaged.anamodhi

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.io.File
import java.util.Locale

class SpeechManager(private val ctx: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    var arabicAvailable = false
        private set

    // "online" = صوت سلمى العصبي (يحتاج إنترنت)، "device" = صوت الجهاز.
    var engine: String = "online"

    var rate: Int = 6
        set(value) {
            field = value.coerceIn(1, 10)
            applyRate()
        }

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null

    // عدّاد جيل النطق: أي نطق جديد أو إيقاف يلغي ما قبله.
    @Volatile private var speakGen = 0

    init {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                if (engine != null) {
                    val res = engine.setLanguage(Locale("ar"))
                    arabicAvailable = res != TextToSpeech.LANG_MISSING_DATA &&
                        res != TextToSpeech.LANG_NOT_SUPPORTED
                    if (!arabicAvailable) {
                        DiagLog.log(ctx, "لا يوجد صوت عربي في محرك قراءة الجهاز")
                    }
                    ready = arabicAvailable
                    applyRate()
                }
            }
        }
    }

    private fun applyRate() {
        // مقياس ويندوز 1..10 (الافتراضي 6 = سرعة عادية) يقابله هنا
        // 0.35 + 0.11*rate بحيث 6 تعطي نحو 1.0 (سرعة عادية).
        try {
            tts?.setSpeechRate(0.35f + 0.11f * rate)
        } catch (_: Exception) {
        }
    }

    // سرعة الصوت العصبي كنسبة مئوية: 6 = عادية (+0%)، 1 = -50%، 10 = +40%.
    private fun ratePercent(): Int = (rate - 6) * 10

    fun speak(text: String?) {
        if (text.isNullOrBlank()) return
        if (engine == "device") {
            speakGen++
            stopPlayer()
            speakDevice(text)
            return
        }
        val gen = ++speakGen
        stopPlayer()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        val say = text
        Thread({
            val out = File(ctx.cacheDir, "ana-salma.mp3")
            var errMsg = ""
            val ok = try {
                EdgeSalma.synthesize(say, ratePercent(), out)
            } catch (e: Exception) {
                errMsg = e.message ?: "خطأ غير معروف"
                false
            }
            if (gen != speakGen) return@Thread
            if (!ok) {
                DiagLog.log(ctx, "تعذّر الصوت العصبي واستُخدم صوت الجهاز بدلاً منه" +
                    if (errMsg.isNotBlank()) ": $errMsg" else "")
            }
            if (ok) {
                handler.post {
                    if (gen != speakGen) return@post
                    try {
                        val p = MediaPlayer()
                        p.setDataSource(out.absolutePath)
                        p.setOnCompletionListener {
                            try { it.release() } catch (_: Exception) {}
                            if (player === it) player = null
                        }
                        p.setOnErrorListener { mp, _, _ ->
                            try { mp.release() } catch (_: Exception) {}
                            if (player === mp) player = null
                            true
                        }
                        p.prepare()
                        p.start()
                        player = p
                    } catch (_: Exception) {
                        speakDevice(say)
                    }
                }
            } else {
                handler.post {
                    if (gen == speakGen) speakDevice(say)
                }
            }
        }, "ana-salma-say").start()
    }

    private fun speakDevice(text: String?) {
        if (!ready || text.isNullOrBlank()) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ana-modhi")
        } catch (_: Exception) {
        }
    }

    fun stop() {
        speakGen++
        stopPlayer()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    private fun stopPlayer() {
        handler.post {
            try { player?.stop() } catch (_: Exception) {}
            try { player?.release() } catch (_: Exception) {}
            player = null
        }
    }

    fun shutdown() {
        speakGen++
        stopPlayer()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
