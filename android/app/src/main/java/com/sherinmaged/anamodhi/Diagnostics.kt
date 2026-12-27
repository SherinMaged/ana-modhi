// التشخيص: يجمع الحالة التقنية للتطبيق في نص عربي بسيط تستطيع المستخدمة
// نسخه أو مشاركته (مثلاً عبر واتساب) عند حدوث مشكلة، مثل مشكلة تنزيل النموذج.
// لا يحتاج أي إذن إضافي. سجل الأحداث الأخيرة يُحفظ في ملف صغير على الجهاز
// حتى تبقى الأخطاء محفوظة بعد إعادة تشغيل التطبيق.
package com.sherinmaged.anamodhi

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------- سجل الأحداث
object DiagLog {
    private const val FILE_NAME = "diag-log.txt"
    private const val MAX_LINES = 60
    private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    @Synchronized
    fun log(ctx: Context, msg: String) {
        try {
            val f = File(ctx.applicationContext.filesDir, FILE_NAME)
            val line = fmt.format(Date()) + "  " + msg
            val old = if (f.exists()) f.readLines() else emptyList()
            val all = (old + line).takeLast(MAX_LINES)
            f.writeText(all.joinToString("\n") + "\n")
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun tail(ctx: Context, n: Int = 30): List<String> {
        return try {
            val f = File(ctx.applicationContext.filesDir, FILE_NAME)
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.takeLast(n)
            else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}

// ------------------------------------------------------------- جمع التقرير
object Diagnostics {

    fun collect(ctx: Context, prog: Progress?, speech: SpeechManager?): String {
        val sb = StringBuilder()
        sb.appendLine("تشخيص تطبيق «أنا مذيع»")
        sb.appendLine("التاريخ: " +
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
        sb.appendLine()

        // إصدار التطبيق والجهاز
        var verName = "غير معروف"
        var verCode = -1L
        try {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            verName = pi.versionName ?: "غير معروف"
            verCode = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode
            else pi.versionCode.toLong()
        } catch (_: Exception) {
        }
        sb.appendLine("إصدار التطبيق: $verName (رقم $verCode)")
        sb.appendLine("إصدار أندرويد: ${Build.VERSION.RELEASE} (مستوى ${Build.VERSION.SDK_INT})")
        sb.appendLine("الجهاز: ${Build.MANUFACTURER} ${Build.MODEL}")
        sb.appendLine("المعمارية: ${Build.SUPPORTED_ABIS?.joinToString(", ") ?: "غير معروفة"}")
        sb.appendLine()

        // الصوت
        val engineTxt = when (prog?.voiceEngine) {
            "online" -> "صوت سلمى العصبي (أونلاين)"
            "device" -> "صوت الجهاز (بدون إنترنت)"
            else -> "غير معروف"
        }
        sb.appendLine("صوت القراءة المختار: $engineTxt")
        sb.appendLine("صوت الجهاز العربي متوفر: " + when (speech?.arabicAvailable) {
            true -> "نعم"
            false -> "لا"
            null -> "لم يُفحص بعد"
        })
        sb.appendLine()

        // نموذج التعرف على الكلام
        val dir = VoskStt.modelDir(ctx)
        sb.appendLine("نموذج التعرف العربي:")
        sb.appendLine("  الحالة: " +
            if (VoskStt.available(ctx)) "مثبّت ويعمل" else "غير مثبّت")
        sb.appendLine("  المسار: ${dir.absolutePath}")
        if (dir.isDirectory) {
            sb.appendLine("  الحجم: ${dirSize(dir) / 1048576} ميجا")
        }
        val tmp = File(ctx.cacheDir, "vosk-model.zip")
        if (tmp.exists()) {
            sb.appendLine("  تنزيل غير مكتمل محفوظ: ${tmp.length() / 1048576} " +
                "ميجا (سيُستكمل منه عند إعادة المحاولة)")
        }
        sb.appendLine("  تنزيل جارٍ الآن: " +
            if (ModelDownloader.downloading) "نعم" else "لا")
        sb.appendLine("  رابط التنزيل: ${ModelDownloader.MODEL_URL}")
        sb.appendLine()

        // آخر الأحداث
        val tail = DiagLog.tail(ctx)
        sb.appendLine("آخر الأحداث المسجلة:")
        if (tail.isEmpty()) {
            sb.appendLine("  (لا أحداث مسجلة بعد)")
        } else {
            for (line in tail) sb.appendLine("  $line")
        }
        return sb.toString()
    }

    private fun dirSize(f: File): Long {
        var sum = 0L
        try {
            if (f.isFile) return f.length()
            f.listFiles()?.forEach { sum += dirSize(it) }
        } catch (_: Exception) {
        }
        return sum
    }
}
