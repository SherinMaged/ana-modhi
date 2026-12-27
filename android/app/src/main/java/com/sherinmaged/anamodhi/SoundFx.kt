// مؤثرات صوتية من مجلد assets/audio (نفس أسماء ملفات نسخة ويندوز).
// غياب الملف لا يوقف التطبيق: يُتخطّى الصوت بصمت مثل نسخة ويندوز تماماً.
package com.sherinmaged.anamodhi

import android.content.Context
import android.media.MediaPlayer

class SoundFx(private val ctx: Context) {
    private var player: MediaPlayer? = null

    fun play(key: String) {
        val fname = SOUNDS[key] ?: return
        try {
            stop()
            val afd = ctx.assets.openFd("audio/$fname")
            val p = MediaPlayer()
            p.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            p.setOnCompletionListener { it.release(); if (player === it) player = null }
            p.prepare()
            p.start()
            player = p
        } catch (_: Exception) {
            // ملف الصوت غير موجود بعد: تجاهل مثل نسخة ويندوز.
        }
    }

    fun stop() {
        try {
            player?.let { if (it.isPlaying) it.stop(); it.release() }
        } catch (_: Exception) {
        }
        player = null
    }
}

// تشغيل تسجيل WAV محفوظ (زر «استمع إلى تسجيلك»).
object RecordingPlayer {
    private var player: MediaPlayer? = null

    fun play(path: String): Boolean {
        return try {
            stop()
            val p = MediaPlayer()
            p.setDataSource(path)
            p.setOnCompletionListener { it.release(); if (player === it) player = null }
            p.prepare()
            p.start()
            player = p
            true
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        try {
            player?.let { if (it.isPlaying) it.stop(); it.release() }
        } catch (_: Exception) {
        }
        player = null
    }
}
