// التقدم المحفوظ: مطابق لبنية progress.json في نسخة ويندوز.
// يُحفظ في SharedPreferences بصيغة JSON على الجهاز فقط.
package com.sherinmaged.anamodhi

import android.content.Context
import org.json.JSONObject

data class Progress(
    var name: String = "",
    var tts: Boolean = true,
    var scaleIndex: Int = 1,
    var theme: String = "light",
    var rate: Int = 6,
    // محرك القراءة الصوتية: "online" صوت عصبي عالي الجودة (يحتاج إنترنت)
    // أو "device" صوت الجهاز (يعمل بدون إنترنت).
    var voiceEngine: String = "online",
    val perChallenge: MutableMap<String, Int> = mutableMapOf(),
) {
    fun starsTotal(): Int = perChallenge.values.sum()
    fun best(cid: String): Int = perChallenge[cid] ?: 0

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("name", name)
        o.put("tts", tts)
        o.put("scale_index", scaleIndex)
        o.put("theme", theme)
        o.put("rate", rate)
        o.put("voice_engine", voiceEngine)
        val pc = JSONObject()
        for ((k, v) in perChallenge) pc.put(k, v)
        o.put("per_challenge", pc)
        return o
    }

    companion object {
        private const val PREFS = "ana_modhi"
        private const val KEY = "progress"

        fun load(ctx: Context): Progress {
            val p = Progress()
            try {
                val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, null) ?: return p
                val o = JSONObject(raw)
                p.name = o.optString("name", "")
                p.tts = o.optBoolean("tts", true)
                p.scaleIndex = o.optInt("scale_index", 1).coerceIn(0, SCALE_FACTORS.size - 1)
                p.theme = if (THEMES.containsKey(o.optString("theme"))) o.optString("theme") else "light"
                p.rate = o.optInt("rate", 6).coerceIn(1, 10)
                p.voiceEngine = if (o.optString("voice_engine") == "device") "device" else "online"
                val pc = o.optJSONObject("per_challenge")
                if (pc != null) {
                    for (k in pc.keys()) p.perChallenge[k] = pc.optInt(k, 0).coerceIn(0, MAX_STARS)
                }
            } catch (_: Exception) {
            }
            return p
        }
    }

    fun save(ctx: Context) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, toJson().toString()).apply()
        } catch (_: Exception) {
        }
    }
}
