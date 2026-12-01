package com.skarif.kairos.lyrics

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import java.util.Locale
import java.util.zip.DataFormatException
import java.util.zip.Deflater

/**
 * Word-by-word lyric formats used by online services, turned into enhanced LRC
 * ("[00:12.340]<00:12.340>Hel<00:12.640>lo<00:13.100>") so the rest of the app, which already reads
 * enhanced LRC ([WordTags], [LrcParser]), needs nothing new. Pure Kotlin: tested without Android.
 */
object EnhancedLrc {
    /** "[mm:ss.xxx]" / "<mm:ss.xxx>" body for a time in ms. */
    fun stamp(ms: Long): String {
        val t = ms.coerceAtLeast(0)
        val m = t / 60_000
        val s = (t / 1000) % 60
        val f = t % 1000
        return String.format(Locale.ROOT, "%02d:%02d.%03d", m, s, f)
    }

    /** One timed word of a line: [startMs] is absolute (from the start of the song). */
    class Word(val startMs: Long, val text: String)

    /**
     * A line with its words. The last word ends at [endMs] (a closing tag), when that is known.
     * Words with no text are dropped, and a start that goes backwards is lifted to the one before,
     * so a slightly broken source still gives a usable line.
     */
    fun line(startMs: Long, words: List<Word>, endMs: Long): String {
        val kept = words.filter { it.text.isNotEmpty() }
        val sb = StringBuilder("[").append(stamp(startMs)).append(']')
        var last = Long.MIN_VALUE
        for (w in kept) {
            val t = maxOf(w.startMs, last).also { last = it }
            sb.append('<').append(stamp(t)).append('>').append(w.text.replace('<', '‹').replace('\n', ' '))
        }
        if (kept.isNotEmpty() && endMs > last) sb.append('<').append(stamp(endMs)).append('>')
        return sb.toString()
    }

    private val WORD_TAG = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")

    /** The same lyrics without word timing: only the line stamps stay. */
    fun stripWords(lrc: String): String = if ('<' in lrc) WORD_TAG.replace(lrc, "") else lrc

    /** True when at least [share] of the timed lines carry word times. */
    fun isWordLevel(lrc: String, share: Double = 0.5): Boolean {
        var lines = 0
        var withWords = 0
        for (row in lrc.lineSequence()) {
            if (!row.startsWith("[") || row.length < 3 || !row[1].isDigit()) continue
            lines++
            if (WORD_TAG.containsMatchIn(row)) withWords++
        }
        return withWords > 0 && withWords >= lines * share
    }
}

/** NetEase Cloud Music "yrc": "[12340,3450](12340,300,0)Hel(12640,200,0)lo" with absolute word starts. */
object YrcFormat {
    private val LINE = Regex("^\\[(\\d+),(\\d+)](.*)$")
    private val WORD = Regex("\\((\\d+),(\\d+),-?\\d+\\)")

    /** Enhanced LRC, or null when the text holds no timed line. */
    fun toEnhancedLrc(yrc: String): String? {
        val out = ArrayList<String>()
        for (raw in yrc.lineSequence()) {
            val row = raw.trim()
            if (row.isEmpty() || row.startsWith("{")) continue // credits come as JSON lines
            val m = LINE.matchEntire(row) ?: continue
            val start = m.groupValues[1].toLong()
            val body = m.groupValues[3]
            val tags = WORD.findAll(body).toList()
            if (tags.isEmpty()) {
                if (body.isNotBlank()) out.add("[${EnhancedLrc.stamp(start)}]${body.trim()}")
                continue
            }
            val words = ArrayList<EnhancedLrc.Word>(tags.size)
            var end = -1L
            for ((i, t) in tags.withIndex()) {
                val textEnd = if (i + 1 < tags.size) tags[i + 1].range.first else body.length
                val text = body.substring(t.range.last + 1, textEnd)
                val ws = t.groupValues[1].toLong()
                words.add(EnhancedLrc.Word(ws, text))
                if (text.isNotEmpty()) end = ws + t.groupValues[2].toLong()
            }
            if (words.all { it.text.isBlank() }) continue
            out.add(EnhancedLrc.line(start, words, end))
        }
        return if (out.isEmpty()) null else out.joinToString("\n")
    }
}

/**
 * Kugou "krc". The download is base64 of "krc1" + the lyrics, XOR-ed with a 16-byte key, then
 * zlib-compressed. Decrypted, a line is "[3500,2200]<0,300,0>Hel<300,200,0>lo", where each word's
 * start is counted from the start of its line.
 */
object KrcFormat {
    private val KEY = intArrayOf(64, 71, 97, 119, 94, 50, 116, 71, 81, 54, 49, 45, 206, 210, 110, 105)
    private val LINE = Regex("^\\[(\\d+),(\\d+)](.*)$")
    private val WORD = Regex("<(\\d+),(\\d+),-?\\d+>")

    /** The text inside a downloaded krc blob (the bytes after base64), or null if it isn't one. */
    fun decrypt(blob: ByteArray): String? {
        if (blob.size <= 4) return null
        val packed = ByteArray(blob.size - 4) { (blob[it + 4].toInt() xor KEY[it % KEY.size]).toByte() }
        return try {
            val inf = Inflater()
            inf.setInput(packed)
            val out = ByteArrayOutputStream(packed.size * 3)
            val buf = ByteArray(8192)
            while (!inf.finished()) {
                val n = inf.inflate(buf)
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                out.write(buf, 0, n)
                if (out.size() > MAX_BYTES) return null // not lyrics
            }
            inf.end()
            if (out.size() == 0) null else out.toByteArray().toString(Charsets.UTF_8).removePrefix("﻿")
        } catch (e: DataFormatException) {
            null
        }
    }

    /** Test helper and the inverse of [decrypt]: what Kugou would send for this text. */
    fun encrypt(text: String): ByteArray {
        val d = Deflater()
        d.setInput(text.toByteArray(Charsets.UTF_8)); d.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        val z = out.toByteArray()
        return "krc1".toByteArray() + ByteArray(z.size) { (z[it].toInt() xor KEY[it % KEY.size]).toByte() }
    }

    /** Enhanced LRC, or null when the text holds no timed line. */
    fun toEnhancedLrc(krc: String): String? {
        val out = ArrayList<String>()
        for (raw in krc.lineSequence()) {
            val row = raw.trim()
            val m = LINE.matchEntire(row) ?: continue // [id:..], [ar:..], [language:..] and so on
            val start = m.groupValues[1].toLong()
            val body = m.groupValues[3]
            val tags = WORD.findAll(body).toList()
            if (tags.isEmpty()) {
                if (body.isNotBlank()) out.add("[${EnhancedLrc.stamp(start)}]${body.trim()}")
                continue
            }
            val words = ArrayList<EnhancedLrc.Word>(tags.size)
            var end = -1L
            for ((i, t) in tags.withIndex()) {
                val textEnd = if (i + 1 < tags.size) tags[i + 1].range.first else body.length
                val text = body.substring(t.range.last + 1, textEnd)
                val ws = start + t.groupValues[1].toLong()
                words.add(EnhancedLrc.Word(ws, text))
                if (text.isNotEmpty()) end = ws + t.groupValues[2].toLong()
            }
            if (words.all { it.text.isBlank() }) continue
            out.add(EnhancedLrc.line(start, words, end))
        }
        return if (out.isEmpty()) null else out.joinToString("\n")
    }

    private const val MAX_BYTES = 2 * 1024 * 1024
}
