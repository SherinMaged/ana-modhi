// تفريغ تسجيل الطفل إلى نص عربي: منطق العد منقول حرفياً عن ana_stt.py،
// والمحرك هنا Vosk لأندرويد (نفس عائلة محرك ويندوز) ويعمل دون إنترنت.
// قاعدة الملف الأصلية محفوظة: لا يُختلق نص أبداً. إن لم يتوفّر النموذج أو
// فشل التفريغ يُرجَع ok=false برسالة عربية واضحة، ولا يُحسب عدد كلمات من
// مصدر آخر إطلاقاً.
package com.sherinmaged.anamodhi

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

// ------------------------------------------------------------- عدّ الكلمات
private val PUNCT = Regex("[^0-9A-Za-z؀-ۿݐ-ݿ]+")
private val ARABIC_LETTER = Regex("[ء-يa-zA-Z]")
private val TASHKEEL = Regex("[ؐ-ًؚ-ٰٟـ‌‏]")

const val MIN_SECONDS = 0.4

fun normalizeText(text: String?): String {
    if (text.isNullOrBlank()) return ""
    val out = mutableListOf<String>()
    for (token0 in text.replace("\n", " ").split(" ")) {
        var token = TASHKEEL.replace(token0, "")
        token = PUNCT.replace(token, " ")
        out.addAll(token.split(" ").filter { it.isNotBlank() && ARABIC_LETTER.containsMatchIn(it) })
    }
    return out.joinToString(" ")
}

fun wordCount(text: String?): Int = normalizeText(text).let {
    if (it.isBlank()) 0 else it.split(" ").size
}

fun wordsPhrase(n0: Int): String {
    val n = n0
    if (n <= 0) return "لم تُفرَّغ أي كلمة"
    if (n == 1) return "كلمة واحدة"
    if (n == 2) return "كلمتان"
    return if (n in 3..10) "$n كلمات" else "$n كلمة"
}

fun wordsPerMinute(words: Int, seconds: Double): Int {
    if (words <= 0 || seconds < MIN_SECONDS) return 0
    return (words / maxOf(seconds / 60.0, MIN_SECONDS / 60.0)).toInt()
}

// ------------------------------------------------------------- نتيجة التفريغ
data class SttResult(
    val ok: Boolean,
    val text: String,
    val words: Int,
    val seconds: Double,
    val error: String = "",
)

// ------------------------------------------------------------- محرك Vosk
object VoskStt {
    fun modelDir(ctx: Context): File = File(ctx.filesDir, "vosk-model")

    fun available(ctx: Context): Boolean {
        val d = modelDir(ctx)
        return d.isDirectory && (File(d, "am").isDirectory || File(d, "conf").isDirectory)
    }

    // يفرّغ ملف WAV عربياً. لا يخترع نصاً أبداً: أي فشل يرجع ok=false.
    fun transcribe(ctx: Context, path: String, seconds: Double): SttResult {
        val f = File(path)
        if (!f.exists()) {
            return SttResult(false, "", 0, seconds, "لم يُعثر على ملف التسجيل.")
        }
        if (seconds < MIN_SECONDS) {
            return SttResult(false, "", 0, seconds,
                "التسجيل قصير جداً فلا يمكن تفريغه.")
        }
        if (!available(ctx)) {
            return SttResult(false, "", 0, seconds,
                "نموذج التعرف العربي غير مثبّت بعد على هذا الجهاز.")
        }
        return try {
            org.vosk.LibVosk.setLogLevel(org.vosk.LogLevel.WARNINGS)
            val model = org.vosk.Model(modelDir(ctx).absolutePath)
            try {
                val rec = org.vosk.Recognizer(model, SAMPLE_RATE.toFloat())
                try {
                    FileInputStream(f).use { fis ->
                        fis.skip(44)  // تخطّي ترويسة WAV
                        val buf = ByteArray(4000)
                        while (true) {
                            val n = fis.read(buf)
                            if (n <= 0) break
                            rec.acceptWaveForm(buf, n)
                        }
                    }
                    val text = (JSONObject(rec.finalResult).optString("text") ?: "").trim()
                    SttResult(true, text, wordCount(text), seconds)
                } finally {
                    rec.close()
                }
            } finally {
                model.close()
            }
        } catch (e: Exception) {
            DiagLog.log(ctx, "فشل التفريغ: ${e.message ?: "خطأ غير معروف"}")
            SttResult(false, "", 0, seconds,
                "فشل التفريغ: ${e.message ?: "خطأ غير معروف"}")
        }
    }
}

// ------------------------------------------------------------- تنزيل النموذج
// النموذج الافتراضي صغير ليناسب الهاتف. القرار النهائي لاختيار النموذج
// (صغير وسريع مقابل كبير وأدق) موثّق في README ويحتاج اختباراً بصوت طفل.
object ModelDownloader {
    // ملاحظة 2026-11-22: الملف القديم باسم "limited" لم يعد موجوداً على خادم
    // Vosk (يرجع 404)؛ الاسم الصحيح الحالي "linto".
    const val MODEL_URL =
        "https://alphacephei.com/vosk/models/vosk-model-small-ar-tn-0.1-linto.zip"

    @Volatile var downloading = false
        private set

    fun download(
        ctx: Context,
        onProgress: (String) -> Unit,
        onDone: (Boolean, String) -> Unit,
    ) {
        if (downloading) return
        downloading = true
        DiagLog.log(ctx, "بدء تنزيل نموذج التعرف العربي")
        Thread({
            try {
                val tmp = File(ctx.cacheDir, "vosk-model.zip")
                var total = -1L
                var lastError = ""
                var done = false
                // حتى ٣ محاولات، مع استكمال التنزيل من نقطة التوقف إن أمكن.
                for (attempt in 1..3) {
                    try {
                        if (attempt == 1) {
                            onProgress("جارٍ الاتصال بخادم النموذج…")
                        } else {
                            onProgress("انقطع التنزيل. إعادة المحاولة $attempt من 3…")
                        }
                        val conn = URL(MODEL_URL).openConnection() as HttpURLConnection
                        conn.connectTimeout = 20000
                        conn.readTimeout = 60000
                        var existing = if (tmp.exists()) tmp.length() else 0L
                        if (existing > 0) conn.setRequestProperty("Range", "bytes=$existing-")
                        conn.connect()
                        val code = conn.responseCode
                        if (code == 416) {
                            // النطاق غير مقبول: الملف الجزئي غير صالح، نبدأ من جديد.
                            tmp.delete()
                            existing = 0
                            conn.disconnect()
                            continue
                        }
                        if (code != 200 && code != 206) {
                            DiagLog.log(ctx, "خادم النموذج أجاب برمز $code")
                            throw RuntimeException("الخادم أجاب برمز $code")
                        }
                        val append = code == 206 && existing > 0
                        if (!append) {
                            tmp.delete()
                            existing = 0
                        }
                        if (total <= 0) total = conn.contentLengthLong + existing
                        var got = existing
                        (if (append) FileOutputStream(tmp, true) else FileOutputStream(tmp)).use { fos ->
                            conn.inputStream.use { ins ->
                                val buf = ByteArray(65536)
                                var lastPct = -1
                                while (true) {
                                    val n = ins.read(buf)
                                    if (n <= 0) break
                                    fos.write(buf, 0, n)
                                    got += n
                                    if (total > 0) {
                                        val pct = ((got * 100) / total).toInt()
                                        if (pct != lastPct && pct % 5 == 0) {
                                            lastPct = pct
                                            onProgress("جارٍ تنزيل النموذج: $pct% " +
                                                "(${got / 1048576} من ${total / 1048576} ميجا)")
                                        }
                                    }
                                }
                            }
                        }
                        conn.disconnect()
                        if (total <= 0 || got >= total) {
                            done = true
                            break
                        }
                        // انقطع قبل الاكتمال: نعيد المحاولة ونستكمل من نفس المكان.
                    } catch (e: Exception) {
                        lastError = e.message ?: "خطأ غير معروف"
                        DiagLog.log(ctx, "انقطع تنزيل النموذج (محاولة $attempt): $lastError")
                        try { Thread.sleep(1500) } catch (_: Exception) {}
                    }
                }
                if (!done) {
                    throw RuntimeException(lastError.ifBlank { "انقطع الاتصال أثناء التنزيل" })
                }
                onProgress("جارٍ فك ضغط النموذج…")
                val dest = VoskStt.modelDir(ctx)
                if (dest.exists()) dest.deleteRecursively()
                dest.mkdirs()
                try {
                    unzipStripTop(tmp, dest)
                } catch (e: Exception) {
                    // ملف تالف: نحذفه حتى يبدأ التنزيل من جديد في المرة القادمة.
                    tmp.delete()
                    throw e
                }
                tmp.delete()
                val ok = VoskStt.available(ctx)
                DiagLog.log(ctx, if (ok) "اكتمل تنزيل النموذج وتثبيته"
                else "فُكّ ضغط النموذج لكن بنيته غير متوقعة")
                onDone(ok, if (ok) "اكتمل تثبيت نموذج التعرف العربي."
                else "فُكّ الضغط لكن بنية النموذج غير متوقعة.")
            } catch (e: Exception) {
                DiagLog.log(ctx, "فشل تنزيل النموذج نهائياً: ${e.message ?: "خطأ غير معروف"}")
                onDone(false, "تعذّر تنزيل النموذج: ${e.message ?: "خطأ غير معروف"}. " +
                    "يمكن وضع مجلد النموذج يدوياً كما في README.")
            } finally {
                downloading = false
            }
        }, "ana-model-dl").start()
    }

    // حزم vosk تتضمن مجلداً أعلى واحداً؛ نفك محتواه مباشرة في dest.
    private fun unzipStripTop(zip: File, dest: File) {
        ZipInputStream(FileInputStream(zip)).use { zis ->
            var top: String? = null
            var entry = zis.nextEntry
            while (entry != null) {
                var name = entry.name.replace('\\', '/')
                if (top == null) top = name.substringBefore('/')
                val prefix = top ?: ""
                if (name.startsWith("$prefix/")) name = name.substring(prefix.length + 1)
                if (name.isNotEmpty()) {
                    val out = File(dest, name)
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}
