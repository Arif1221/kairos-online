package com.skarif.kairos.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import org.json.JSONObject

/**
 * The look you had before the last template change, so trying one never costs you your own.
 *
 * Kept as one json string in [Settings.previousLook]. Only what a template sets is remembered and put back:
 * anything else in [Look] (haptics, blocked screenshots, hidden tabs, sizes…) stays as it is now.
 */
object PreviousLook {
    /** Two crashes this soon after picking a template, and the look before it comes back by itself. */
    const val CRASHES = 2
    const val WATCH_MS = 30 * 60_000L

    /** [t] applied to [s], with the look being left remembered. The same look again changes nothing. */
    fun pick(t: AppTemplate, s: Settings, now: Long = System.currentTimeMillis()): Settings =
        t.applyTo(s).let { if (it == s) s else it.copy(previousLook = encode(s, now)) }

    /** Back to the remembered look; the one being left is remembered in its place, so this can be undone too. */
    fun restore(s: Settings, now: Long = System.currentTimeMillis(), afterCrash: Boolean = false): Settings {
        val o = parse(s.previousLook) ?: return s
        val l = Look.fromJson(o.optString("look"))
        return s.copy(
            themeMode = ThemeMode.entries.firstOrNull { it.name == o.optString("theme") } ?: s.themeMode,
            pureBlack = o.optBoolean("pureBlack", s.pureBlack),
            colorFromArt = o.optBoolean("colorFromArt", s.colorFromArt),
            blurBackground = o.optBoolean("blur", s.blurBackground),
            seekStyle = SeekStyle.fromName(o.optString("seekStyle")) ?: s.seekStyle,
            look = s.look.copy(
                template = l.template, background = l.background, layout = l.layout, coverShape = l.coverShape,
                controls = l.controls, font = l.font, colorStyle = l.colorStyle, frostedGlass = l.frostedGlass,
                knob = l.knob, lyricsAlign = l.lyricsAlign, visualizer = l.visualizer,
                bgVeil = l.bgVeil, bgBlur = l.bgBlur, blurEffect = l.blurEffect,
            ),
            previousLook = encode(s, now, afterCrash),
        )
    }

    /** [after] replaces [before] some other way (a restored backup): the look being left is remembered if it changes. */
    fun keep(before: Settings, after: Settings, now: Long = System.currentTimeMillis()): Settings =
        if (restore(after.copy(previousLook = encode(before, now)), now).copy(previousLook = after.previousLook) == after) after
        else after.copy(previousLook = encode(before, now))

    private fun encode(s: Settings, at: Long, afterCrash: Boolean = false): String = JSONObject()
        .put("at", at).put("theme", s.themeMode.name).put("pureBlack", s.pureBlack).put("colorFromArt", s.colorFromArt)
        .put("blur", s.blurBackground).put("seekStyle", s.seekStyle.name).put("look", s.look.toJson())
        .put("afterCrash", afterCrash).put("told", !afterCrash).toString()

    private fun parse(json: String?): JSONObject? =
        if (json.isNullOrBlank()) null else runCatching { JSONObject(json) }.getOrNull()?.takeIf { it.optString("look").isNotBlank() }

    /** The template of the remembered look, or null when there is none. */
    fun template(s: Settings): AppTemplate? = parse(s.previousLook)?.let { Look.fromJson(it.optString("look")).template }

    /** True when the current look is here because the remembered one kept crashing. */
    fun cameBackAfterCrash(s: Settings): Boolean = parse(s.previousLook)?.optBoolean("afterCrash") == true

    fun shouldTell(s: Settings): Boolean = parse(s.previousLook)?.let { !it.optBoolean("told", true) } == true
    fun told(s: Settings): Settings = parse(s.previousLook)?.let { s.copy(previousLook = it.put("told", true).toString()) } ?: s

    /** When the current template was picked by hand; null if it wasn't (or came back by itself: then nothing is watched). */
    fun pickedAt(s: Settings): Long? = parse(s.previousLook)?.takeIf { !it.optBoolean("afterCrash") }?.optLong("at")?.takeIf { it > 0 }

    fun keepsCrashing(pickedAt: Long?, crashes: List<Long>): Boolean =
        pickedAt != null && crashes.count { it in pickedAt..(pickedAt + WATCH_MS) } >= CRASHES

    /** When the app crashed lately, native crashes included. Android 11 and up; nothing on older versions. */
    fun recentCrashes(context: Context): List<Long> {
        if (Build.VERSION.SDK_INT < 30) return emptyList()
        return runCatching {
            context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(context.packageName, 0, 16)
                .filter { it.reason == ApplicationExitInfo.REASON_CRASH || it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE }
                .map { it.timestamp }
        }.getOrDefault(emptyList())
    }
}
