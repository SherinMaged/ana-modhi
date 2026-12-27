// النشاط الرئيسي: هيكل التطبيق، التنقل بين الشاشات، شريط الحالة المعلن،
// القراءة الصوتية، المؤثرات، حفظ التقدم، وتطبيق المظهر وحجم الخط.
// يعادل فئة AnaModhiQt في نسخة ويندوز.
package com.sherinmaged.anamodhi

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    lateinit var prog: Progress
    lateinit var col: ThemeColors
    lateinit var speech: SpeechManager
    lateinit var sfx: SoundFx

    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var titleBar: LinearLayout
    private lateinit var titleText: TextView
    private lateinit var container: FrameLayout

    // مكدس التنقل: مثل show_screen/go_back في نسخة ويندوز.
    private val backStack = ArrayDeque<String>()
    var current: String = "home"
        private set

    // بيانات شاشة النتيجة.
    var resultChallenge: String = ""
    var resultAttempt: Int = 0
    var resultBest: Int = 0
    var resultMessage: String = ""

    // طلب إذن الميكروفون المعلّق (يُستكمَل بعد رد المستخدم).
    var pendingMicAction: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prog = Progress.load(this)
        DiagLog.log(this, "تشغيل التطبيق")
        col = THEMES[prog.theme] ?: THEMES.getValue("light")
        speech = SpeechManager(this)
        speech.rate = prog.rate
        speech.engine = prog.voiceEngine
        sfx = SoundFx(this)

        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL

        // شريط علوي: زر رجوع + اسم الشاشة + زر إعادة الوصف.
        titleBar = LinearLayout(this)
        titleBar.orientation = LinearLayout.HORIZONTAL
        titleText = TextView(this)
        titleText.textSize = sp(18f)
        titleText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD)
        titleText.setPadding(dp(8), dp(10), dp(8), dp(4))
        val backBtn = button("رجوع", "neutral", desc = "العودة للشاشة السابقة") { goBack() }
        val descBtn = button("أعد وصف الشاشة", "neutral", desc = "قراءة اسم الشاشة ومحتواها من جديد") {
            describeScreen()
        }
        titleBar.addView(backBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        titleBar.addView(titleText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f))
        titleBar.addView(descBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // شريط الحالة: منطقة حيّة تعلن نتائج الإجراءات لقارئ الشاشة،
        // والنقر عليه يعيد آخر إعلان (يعادل F2 في ويندوز).
        status = TextView(this)
        status.textSize = sp(12f)
        status.setPadding(dp(12), dp(4), dp(12), dp(6))
        status.isFocusable = true
        status.contentDescription = "شريط الحالة. انقر لسماع آخر إعلان."
        status.setOnClickListener {
            val t = status.text?.toString().orEmpty()
            if (t.isNotBlank()) {
                announce(t)
            }
        }

        container = FrameLayout(this)
        root.addView(titleBar)
        root.addView(status)
        root.addView(container, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        showScreen("home")
    }

    // ------------------------------------------------------------- التنقل
    fun showScreen(sid: String) {
        if (current != sid && current.isNotEmpty() && container.childCount > 0) {
            backStack.addLast(current)
            while (backStack.size > 12) backStack.removeFirst()
        }
        current = sid
        container.removeAllViews()
        val view = buildScreen(sid)
        container.addView(view)
        titleText.text = screenTitle(sid)
        titleText.contentDescription = "الشاشة الحالية: ${screenTitle(sid)}"
        val sub = view.tag as? String ?: ""
        announce("الشاشة: ${screenTitle(sid)}" + if (sub.isNotEmpty()) ". $sub" else "")
        applyChrome()
    }

    fun goBack() {
        val prev = backStack.removeLastOrNull()
        if (prev == null) {
            announce("أنت في الشاشة الرئيسية.")
            return
        }
        current = ""           // لا ندفع الشاشة الحالية للمكدس عند الرجوع
        showScreen(prev)
    }

    override fun onBackPressed() {
        if (backStack.isEmpty() || current == "home") {
            super.onBackPressed()
        } else {
            goBack()
        }
    }

    fun screenTitle(sid: String): String = when (sid) {
        "home" -> "الرئيسية"
        "guide" -> "دليل المذيع"
        "settings" -> "الإعدادات"
        "help" -> "التعليمات"
        "result" -> "نتيجة التحدي"
        else -> CHALLENGES.firstOrNull { it.id == sid }?.title ?: "أنا مذيع"
    }

    private fun describeScreen() {
        announce("الشاشة: ${screenTitle(current)}. ${status.text ?: ""}")
    }

    // ------------------------------------------------------------- الإعلان والنطق
    fun announce(text: String) {
        status.text = text
        status.announceForAccessibility(text)
        if (prog.tts) speech.speak(text)
    }

    fun speak(text: String) {
        if (prog.tts) speech.speak(text)
    }

    fun playSound(key: String) = sfx.play(key)

    // ------------------------------------------------------------- إنهاء تحدٍ
    fun finishChallenge(cid: String, stars: Int, message: String) {
        val best = prog.best(cid)
        if (stars > best) {
            prog.perChallenge[cid] = stars
            prog.save(this)
        }
        playSound(if (stars > 0) "applause" else "end")
        resultChallenge = cid
        resultAttempt = stars
        resultBest = maxOf(best, stars)
        resultMessage = message
        showScreen("result")
    }

    // ------------------------------------------------------------- الميكروفون
    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun requestMicThen(action: () -> Unit) {
        if (hasMicPermission()) {
            action()
        } else {
            pendingMicAction = action
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.RECORD_AUDIO), 77)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 77) {
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            val action = pendingMicAction
            pendingMicAction = null
            if (granted && action != null) {
                action()
            } else {
                announce("لم يُمنح إذن الميكروفون. لن يعمل التسجيل ولا عدّ الكلمات.")
            }
        }
    }

    // ------------------------------------------------------------- المظهر
    fun applyThemeAndRebuild() {
        col = THEMES[prog.theme] ?: THEMES.getValue("light")
        root.setBackgroundColor(col.bg)
        // إعادة بناء الشاشة الحالية دون دفعها للمكدس.
        val cur = current
        current = ""
        showScreen(cur)
    }

    private fun applyChrome() {
        root.setBackgroundColor(col.bg)
        titleText.setTextColor(col.fg)
        status.setTextColor(col.muted)
    }

    override fun onDestroy() {
        speech.shutdown()
        sfx.stop()
        RecordingPlayer.stop()
        super.onDestroy()
    }
}
