// تسجيل WAV من الميكروفون: يعادل ana_recorder.py في نسخة ويندوز.
// نفس المواصفات: 16000 هرتز، قناة واحدة، 16 بت، وسقف أمان 30 ثانية.
package com.sherinmaged.anamodhi

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs

const val SAMPLE_RATE = 16000
const val MAX_SECONDS = 30

class WavRecorder(
    private val maxSeconds: Int = MAX_SECONDS,
    private val onAutoStop: (() -> Unit)? = null,
) {
    val name = "AudioRecord"
    @Volatile private var recording = false
    @Volatile private var pcmLen = 0
    private var thread: Thread? = null
    private var outFile: File? = null
    private var startNanos = 0L

    fun isRecording() = recording

    fun elapsed(): Double {
        if (!recording) return seconds()
        return (System.nanoTime() - startNanos) / 1_000_000_000.0
    }

    fun seconds(): Double {
        val f = outFile
        return if (f != null && f.exists()) wavSeconds(f) else pcmLen / (SAMPLE_RATE * 2.0)
    }

    @SuppressLint("MissingPermission")
    fun start(path: String): Pair<Boolean, String> {
        stop(join = true)
        val f = File(path)
        f.parentFile?.mkdirs()
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false to "الميكروفون غير متاح على هذا الجهاز"
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, SAMPLE_RATE * 2))
        } catch (e: Exception) {
            return false to "تعذّر فتح الميكروفون: ${e.message ?: ""}"
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            return false to "الميكروفون مرفوض أو غير متاح"
        }
        outFile = f
        pcmLen = 0
        recording = true
        startNanos = System.nanoTime()
        val t = Thread({
            val buf = ByteArray(4096)
            val bos = ByteArrayOutputStream()
            try {
                rec.startRecording()
                while (recording) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n > 0) {
                        bos.write(buf, 0, n)
                        pcmLen += n
                        if (pcmLen >= maxSeconds * SAMPLE_RATE * 2) break
                    } else if (n < 0) {
                        break
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { rec.stop() } catch (_: Exception) {}
                try { rec.release() } catch (_: Exception) {}
            }
            val pcm = bos.toByteArray()
            normalizePcm(pcm)
            try {
                writeWav(f, pcm)
            } catch (_: Exception) {
            }
            recording = false
            onAutoStop?.let { it() }
        }, "ana-recorder")
        t.isDaemon = true
        t.start()
        thread = t
        return true to ""
    }

    fun stop(join: Boolean = false) {
        recording = false
        if (join) {
            try { thread?.join(4000) } catch (_: Exception) {}
            thread = null
        }
    }

    fun cancel() {
        stop(join = true)
        try { outFile?.delete() } catch (_: Exception) {}
    }

    companion object {
        // تطبيع بسيط لشدة الصوت مثل normalize_pcm في نسخة ويندوز.
        fun normalizePcm(pcm: ByteArray) {
            var peak = 0
            var i = 0
            while (i + 1 < pcm.size) {
                val s = (pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)
                val a = abs(s.toShort().toInt())
                if (a > peak) peak = a
                i += 2
            }
            if (peak <= 0) return
            val target = (Short.MAX_VALUE * 0.92).toInt()
            if (peak >= target) return
            val gain = target.toDouble() / peak
            i = 0
            while (i + 1 < pcm.size) {
                var s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toInt()
                s = (s * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                pcm[i] = (s and 0xFF).toByte()
                pcm[i + 1] = ((s shr 8) and 0xFF).toByte()
                i += 2
            }
        }

        fun writeWav(f: File, pcm: ByteArray) {
            RandomAccessFile(f, "rw").use { raf ->
                val totalLen = pcm.size + 36
                raf.writeBytes("RIFF")
                raf.writeIntLE(totalLen)
                raf.writeBytes("WAVEfmt ")
                raf.writeIntLE(16)
                raf.writeShortLE(1)              // PCM
                raf.writeShortLE(1)              // قناة واحدة
                raf.writeIntLE(SAMPLE_RATE)
                raf.writeIntLE(SAMPLE_RATE * 2)  // بايت/ثانية
                raf.writeShortLE(2)              // محاذاة الكتلة
                raf.writeShortLE(16)             // بت لكل عينة
                raf.writeBytes("data")
                raf.writeIntLE(pcm.size)
                raf.write(pcm)
            }
        }

        fun wavSeconds(f: File): Double {
            return try {
                RandomAccessFile(f, "r").use { raf ->
                    raf.seek(40)
                    val dataLen = raf.readIntLE()
                    dataLen / (SAMPLE_RATE * 2.0)
                }
            } catch (_: Exception) {
                0.0
            }
        }

        fun wavIsValid(f: File): Boolean {
            return try {
                RandomAccessFile(f, "r").use { raf ->
                    if (raf.length() < 44) return false
                    val hdr = ByteArray(4)
                    raf.read(hdr)
                    String(hdr) == "RIFF"
                }
            } catch (_: Exception) {
                false
            }
        }

        fun recordingDir(ctx: android.content.Context): File =
            File(ctx.filesDir, "recordings")

        fun newPath(ctx: android.content.Context, prefix: String): String {
            val dir = recordingDir(ctx)
            dir.mkdirs()
            return File(dir, "%s%d.wav".format(prefix, System.currentTimeMillis())).absolutePath
        }

        // يحتفظ بأحدث 10 تسجيلات لكل بادئة مثل keep_recent في ويندوز.
        fun keepRecent(ctx: android.content.Context, prefix: String, keep: Int = 10) {
            try {
                val files = recordingDir(ctx).listFiles { f ->
                    f.name.startsWith(prefix) && f.name.endsWith(".wav")
                }?.sortedByDescending { it.lastModified() } ?: return
                files.drop(keep).forEach { it.delete() }
            } catch (_: Exception) {
            }
        }

        fun latestFor(ctx: android.content.Context, prefix: String): String? {
            return try {
                recordingDir(ctx).listFiles { f ->
                    f.name.startsWith(prefix) && f.name.endsWith(".wav")
                }?.filter { wavIsValid(it) }
                    ?.maxByOrNull { it.lastModified() }?.absolutePath
            } catch (_: Exception) {
                null
            }
        }
    }
}

// امتدادات مساعدة لكتابة/قراءة أعداد little-endian في ترويسة WAV.
private fun RandomAccessFile.writeIntLE(v: Int) {
    write(byteArrayOf(
        (v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte()))
}

private fun RandomAccessFile.writeShortLE(v: Int) {
    write(byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte()))
}

private fun RandomAccessFile.readIntLE(): Int {
    val b = ByteArray(4)
    readFully(b)
    return (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8) or
        ((b[2].toInt() and 0xFF) shl 16) or ((b[3].toInt() and 0xFF) shl 24)
}
