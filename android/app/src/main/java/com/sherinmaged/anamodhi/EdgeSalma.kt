// صوت عصبي عربي عالي الجودة (سلمى المصرية) عبر نقطة نهاية Edge Read Aloud —
// نفس الخدمة التي تستخدمها مكتبة edge-tts في بايثون على نسخة ويندوز.
// يحتاج إنترنت. عند أي فشل ترجع synthesize قيمة false ليستخدم التطبيق
// صوت الجهاز بدلاً منه تلقائياً.
package com.sherinmaged.anamodhi

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object EdgeSalma {
    private const val TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val BASE =
        "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1"
    private const val VOICE = "ar-EG-SalmaNeural"
    private const val OUT_FORMAT = "audio-24khz-48kbitrate-mono-mp3"
    private const val CHROMIUM_FULL_VERSION = "130.0.2849.68"
    private const val SEC_MS_GEC_VERSION = "1-$CHROMIUM_FULL_VERSION"
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36" +
        " (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36 Edg/130.0.0.0"

    // رمز الأمان الدوري للخدمة (مطابق لحساب مكتبة edge-tts):
    // SHA256 لتوقيت ويندوز مقرّب لأقرب 5 دقائق ملحقاً به رمز العميل.
    private fun secMsGec(): String {
        var ticks = System.currentTimeMillis() / 1000 + 11644473600L
        ticks -= ticks % 300
        val str = "${ticks}0000000$TOKEN"
        val digest = MessageDigest.getInstance("SHA-256").digest(str.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02X".format(it) }
    }

    private fun connId(): String = UUID.randomUUID().toString().replace("-", "")

    private fun timestamp(): String {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date())
    }

    private fun escapeSsml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&apos;")

    // ينطق النص بصوت سلمى ويكتب ملف MP3 في out. يرجع true عند النجاح فقط.
    // دالة حاجبة: تُستدعى من خيط عامل وليس من خيط الواجهة.
    fun synthesize(text: String, ratePercent: Int, out: File): Boolean {
        if (text.isBlank()) return false
        val latch = CountDownLatch(1)
        val audio = ByteArrayOutputStream()
        val ok = booleanArrayOf(false)
        val rate = (if (ratePercent >= 0) "+$ratePercent" else "$ratePercent") + "%"
        val reqId = connId()

        val client = OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
        val url = "$BASE?TrustedClientToken=$TOKEN&Sec-MS-GEC=${secMsGec()}" +
            "&Sec-MS-GEC-Version=$SEC_MS_GEC_VERSION&ConnectionId=${connId()}"
        val req = Request.Builder().url(url)
            .header("User-Agent", UA)
            .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfoldo")
            .header("Pragma", "no-cache")
            .header("Cache-Control", "no-cache")
            .build()

        var ws: WebSocket? = null
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val ts = timestamp()
                val cfg = "X-Timestamp:$ts\r\nContent-Type:application/json; charset=utf-8\r\n" +
                    "Path:speech.config\r\n\r\n" +
                    "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":" +
                    "{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"true\"}," +
                    "\"outputFormat\":\"$OUT_FORMAT\"}}}}"
                webSocket.send(cfg)
                val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' " +
                    "xmlns:mstts='https://www.w3.org/2001/mstts' xml:lang='en-US'>" +
                    "<voice name='$VOICE'><prosody pitch='+0Hz' rate='$rate' volume='+0%'>" +
                    escapeSsml(text) + "</prosody></voice></speak>"
                val msg = "X-RequestId:$reqId\r\nContent-Type:application/ssml+xml\r\n" +
                    "X-Timestamp:$ts\r\nPath:ssml\r\n\r\n$ssml"
                webSocket.send(msg)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val data = bytes.toByteArray()
                if (data.size < 2) return
                val hlen = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
                if (hlen + 2 > data.size) return
                val header = String(data, 2, hlen, Charsets.UTF_8)
                if (header.contains("Path:audio")) {
                    audio.write(data, hlen + 2, data.size - hlen - 2)
                }
            }

            override fun onMessage(webSocket: WebSocket, textMsg: String) {
                if (textMsg.contains("Path:turn.end")) {
                    ok[0] = audio.size() > 0
                    latch.countDown()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                latch.countDown()
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                latch.countDown()
            }
        })

        return try {
            latch.await(60, TimeUnit.SECONDS)
            if (ok[0] && audio.size() > 0) {
                out.writeBytes(audio.toByteArray())
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        } finally {
            try { ws?.close(1000, "done") } catch (_: Exception) {}
            client.dispatcher.executorService.shutdown()
        }
    }
}
