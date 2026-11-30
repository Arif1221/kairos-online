package com.skarif.kairos.data

import android.content.Context
import android.util.Log
import com.skarif.kairos.lyrics.TranslationChunks
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Translation of lyric lines, through Google Translate's free endpoint (no account, no key,
 * the same endpoint many free clients use). Off by default and only when the user turns it
 * on in Settings > Lyrics: turning it on sends the song's words to Google, which the
 * settings page says plainly. Each song is translated once per language and kept in the
 * app, so replaying it costs nothing.
 *
 * A translation is a list the same length as the original lines, so line i translated is
 * always line i sung. When the service says the lyrics are already in the target language,
 * there is nothing to show and [translate] returns null.
 *
 * Blocking calls: run on Dispatchers.IO.
 */
class LyricsTranslation(context: Context, private val userAgent: String) {
    data class Result(val lines: List<String>, val detectedLang: String?)

    private val dir = File(context.filesDir, "lyrics_translation").apply { mkdirs() }

    /**
     * The translation of this song's lines into [targetLang] (an ISO 639-1 code like "en"),
     * or null when there is nothing to translate, it is already in that language, or the
     * service failed. [sourceKey] must change when the lyrics change (the caller passes a
     * hash of the lines), so a re-downloaded lyric is translated again.
     */
    fun translate(songId: Long, sourceKey: String, lines: List<String>, targetLang: String): Result? {
        if (lines.isEmpty() || targetLang.isBlank()) return null
        val file = File(dir, "${songId}_$targetLang.json")
        readCache(file, sourceKey)?.let { return it.takeUnless { r -> r.detectedLang?.equals(targetLang, ignoreCase = true) == true } }
        val result = try {
            fetch(lines, targetLang)
        } catch (e: Exception) {
            Log.w(TAG, "Translation failed for $songId", e)
            null
        } ?: return null
        writeCache(file, sourceKey, result)
        return result.takeUnless { it.detectedLang?.equals(targetLang, ignoreCase = true) == true }
    }

    /** Forgets every saved translation (Settings > Lyrics > Clear). */
    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun fetch(lines: List<String>, targetLang: String): Result? {
        var detected: String? = null
        val translated = TranslationChunks.translateAll(lines) { batch ->
            val body = request(batch, targetLang) ?: return@translateAll null
            detected = body.second
            body.first
        } ?: return null
        return Result(translated, detected)
    }

    /**
     * One batch through the endpoint. Returns the translated lines and the language the
     * service detected, or null on failure. The endpoint takes several q= values and gives
     * the translations back in order, one block; the batch is sent joined with newlines and
     * split the same way, so a mismatch is visible to the caller.
     */
    private fun request(batch: List<String>, targetLang: String): Pair<List<String>, String?>? {
        val url = StringBuilder("$BASE?client=gtx&sl=auto&tl=${URLEncoder.encode(targetLang, "UTF-8")}&dt=t")
        for (line in batch) url.append("&q=").append(URLEncoder.encode(line, "UTF-8"))
        val c = URL(url.toString()).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            c.setRequestProperty("User-Agent", userAgent)
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) return null
            val arr = JSONArray(c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
            if (arr.length() == 0) return null
            val segments = arr.optJSONArray(0) ?: return null
            val text = StringBuilder()
            for (i in 0 until segments.length()) {
                text.append(segments.optJSONArray(i)?.optString(0) ?: "")
            }
            val detected = arr.optString(2).takeIf { it.isNotBlank() }
            // The service usually keeps the newlines; if it did not, the caller retries line by line.
            val lines = text.toString().split('\n')
            if (lines.size != batch.size) return null
            return lines to detected
        } finally {
            c.disconnect()
        }
    }

    private fun readCache(file: File, sourceKey: String): Result? {
        if (!file.exists()) return null
        return runCatching {
            val o = JSONObject(file.readText())
            if (o.optString("key") != sourceKey) return null
            val arr = o.optJSONArray("lines") ?: return null
            Result((0 until arr.length()).map { arr.optString(it) }, o.optString("detected").ifEmpty { null })
        }.getOrNull()
    }

    private fun writeCache(file: File, sourceKey: String, result: Result) {
        runCatching {
            val o = JSONObject().put("key", sourceKey).put("detected", result.detectedLang ?: "")
            val arr = JSONArray()
            result.lines.forEach { arr.put(it) }
            o.put("lines", arr)
            file.writeText(o.toString())
        }
    }

    private companion object {
        const val TAG = "LyricsTranslation"
        const val BASE = "https://translate.googleapis.com/translate_a/single"
    }
}
