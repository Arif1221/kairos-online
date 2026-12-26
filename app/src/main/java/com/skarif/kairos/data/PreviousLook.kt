package com.skarif.kairos.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import org.json.JSONObject

/**
 * The look you had before the last template change, so trying one never costs you your own. Power saving and a restored
 * backup keep it too, and so does [calm]: when the app keeps closing, whatever moves is switched off and this is the way back.
 *
 * Kept as one json string in [Settings.previousLook]. Only what those change is put back:
 * anything else in [Look] (haptics, blocked screenshots, hidden tabs, sizes…) stays as it is now.
 */
object PreviousLook {
    /** Two crashes this soon after picking a template, and the look before it comes back by itself. */
    const val CRASHES = 2
    const val WATCH_MS = 30 * 60_000L
    /** Two crashes this close together, with no new template to blame, and the app starts calm (see [calm]). */
    const val LOOP_MS = 10 * 60_000L

    /** [t] applied to [s], with the look being left remembered. The same look again changes nothing. */
    fun pick(t: AppTemplate, s: Settings, now: Long = System.currentTimeMillis()): Settings =
        t.applyTo(s).let { if (it == s) s else it.copy(previousLook = encode(s, now)) }

    /** Back to the remembered look; the one being left is remembered in its place, so this can be undone too. */
    fun restore(s: Settings, now: Long = System.currentTimeMillis(), afterCrash: Boolean = false): Settings {
        val o = parse(s.previousLook) ?: return s
        val l = Look.fromJson(o.optString("look"))
        // One saved by an older Kairos doesn't know of the scenes, so they stay as they are.
        val scenes = if (!JSONObject(o.optString("look")).has("wallpaper")) s.look else s.look.copy(
            wallpaper = l.wallpaper, scene = l.scene, sceneMode = l.sceneMode, sceneNoLyrics = l.sceneNoLyrics, zenGif = l.zenGif, wallBlur = l.wallBlur, sceneBlur = l.sceneBlur,
            reactiveGlow = l.reactiveGlow, edgeDp = l.edgeDp, seekHeightDp = l.seekHeightDp,
        )
        return s.copy(
            seekMotion = SeekMotion.entries.firstOrNull { it.name == o.optString("motion") } ?: s.seekMotion,
            themeMode = ThemeMode.entries.firstOrNull { it.name == o.optString("theme") } ?: s.themeMode,
            pureBlack = o.optBoolean("pureBlack", s.pureBlack),
            colorFromArt = o.optBoolean("colorFromArt", s.colorFromArt),
            blurBackground = o.optBoolean("blur", s.blurBackground),
            seekStyle = SeekStyle.fromName(o.optString("seekStyle")) ?: s.seekStyle,
            look = scenes.copy(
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

    /** Everything that is drawn and moves is off, and the plain blur is behind the pages: what is left if one of them keeps closing the app. */
    fun calm(s: Settings, now: Long = System.currentTimeMillis()): Settings {
        val l = s.look
        val quiet = l.copy(
            background = if (l.background in listOf(BackgroundMode.SCENE, BackgroundMode.AURORA, BackgroundMode.IMAGE)) BackgroundMode.BLUR else l.background,
            sceneMode = SceneMode.LYRICS, sceneNoLyrics = false, zenGif = false, visualizer = VisualizerStyle.OFF, frostedGlass = false,
        )
        return if (quiet == l) s else s.copy(look = quiet, previousLook = encode(s, now, afterCrash = true, calm = true))
    }

    /** The app closed itself again and again just now. Crashes from before the last change of look don't count against this one. */
    fun keepsClosing(s: Settings, crashes: List<Long>, now: Long = System.currentTimeMillis()): Boolean =
        crashes.count { it in maxOf(now - LOOP_MS, parse(s.previousLook)?.optLong("at") ?: 0L)..now } >= CRASHES

    private fun encode(s: Settings, at: Long, afterCrash: Boolean = false, calm: Boolean = false): String = JSONObject()
        .put("at", at).put("theme", s.themeMode.name).put("pureBlack", s.pureBlack).put("colorFromArt", s.colorFromArt)
        .put("blur", s.blurBackground).put("seekStyle", s.seekStyle.name).put("motion", s.seekMotion.name).put("look", s.look.toJson())
        .put("afterCrash", afterCrash).put("calm", calm).put("told", !afterCrash).toString()

    private fun parse(json: String?): JSONObject? =
        if (json.isNullOrBlank()) null else runCatching { JSONObject(json) }.getOrNull()?.takeIf { it.optString("look").isNotBlank() }

    /** The template of the remembered look, or null when there is none. */
    fun template(s: Settings): AppTemplate? = parse(s.previousLook)?.let { Look.fromJson(it.optString("look")).template }

    /** True when the current look is here because the remembered one kept crashing. */
    fun cameBackAfterCrash(s: Settings): Boolean = parse(s.previousLook)?.optBoolean("afterCrash") == true

    /** True when that was [calm]'s doing, and not a template's. */
    fun wentCalm(s: Settings): Boolean = parse(s.previousLook)?.optBoolean("calm") == true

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
