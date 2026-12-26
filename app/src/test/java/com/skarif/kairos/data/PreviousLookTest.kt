package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviousLookTest {
    /** Kairos with changes of your own. */
    private val mine = AppTemplate.KAIROS.applyTo(Settings()).let {
        it.copy(themeMode = ThemeMode.LIGHT, seekStyle = SeekStyle.YARN, look = it.look.copy(font = AppFont.RUBIK, coverShape = CoverShape.COOKIE, bgBlur = 0.2f))
    }

    @Test fun everyTemplateCanBeUndoneExactly() = AppTemplate.entries.filter { it != AppTemplate.KAIROS }.forEach { t ->
        val on = PreviousLook.pick(t, mine, 1L)
        assertEquals(t, on.look.template)
        assertEquals(AppTemplate.KAIROS, PreviousLook.template(on))
        assertEquals(mine, PreviousLook.restore(on, 2L).copy(previousLook = null))
    }

    @Test fun goingBackCanBeUndoneToo() {
        val on = PreviousLook.pick(AppTemplate.LIME, mine, 1L)
        val again = PreviousLook.restore(PreviousLook.restore(on, 2L), 3L)
        assertEquals(on.copy(previousLook = null), again.copy(previousLook = null))
    }

    @Test fun whatTemplatesDontSetIsLeftAlone() {
        val on = PreviousLook.pick(AppTemplate.MONO, mine, 1L).let {
            it.copy(offlineMode = true, look = it.look.copy(blockScreenshots = true, haptics = false, uiScale = 1.2f))
        }
        val back = PreviousLook.restore(on, 2L)
        assertTrue(back.offlineMode && back.look.blockScreenshots && !back.look.haptics)
        assertEquals(1.2f, back.look.uiScale)
    }

    @Test fun pickingTheSameLookForgetsNothing() {
        val on = PreviousLook.pick(AppTemplate.LIME, mine, 1L)
        assertSame(on, PreviousLook.pick(AppTemplate.LIME, on, 2L))
    }

    @Test fun nothingOrDamagedJsonIsHarmless() {
        assertSame(mine, PreviousLook.restore(mine))
        val bad = mine.copy(previousLook = "{oops")
        assertSame(bad, PreviousLook.restore(bad))
        assertNull(PreviousLook.template(bad))
        assertFalse(PreviousLook.shouldTell(bad))
    }

    @Test fun twoCrashesSoonAfterPickingAreTheTemplatesFault() {
        val at = 1_000_000L
        assertTrue(PreviousLook.keepsCrashing(at, listOf(at + 5, at + 60_000)))
        assertFalse(PreviousLook.keepsCrashing(at, listOf(at + 5)))
        assertFalse(PreviousLook.keepsCrashing(at, listOf(at - 9, at - 5, at + 5)))
        assertFalse(PreviousLook.keepsCrashing(at, listOf(at + 5, at + PreviousLook.WATCH_MS + 1)))
        assertFalse(PreviousLook.keepsCrashing(null, listOf(1, 2, 3)))
    }

    @Test fun aLookThatCameBackByItselfIsToldOnceAndNotWatched() {
        val back = PreviousLook.restore(PreviousLook.pick(AppTemplate.LIME, mine, 1L), 2L, afterCrash = true)
        assertTrue(PreviousLook.cameBackAfterCrash(back) && PreviousLook.shouldTell(back))
        assertNull(PreviousLook.pickedAt(back)) // or the two looks could take turns
        val told = PreviousLook.told(back)
        assertFalse(PreviousLook.shouldTell(told))
        assertTrue(PreviousLook.cameBackAfterCrash(told))
    }

    @Test fun anAppThatKeepsClosingStartsCalmOnceAndCanGoBack() {
        val busy = mine.copy(look = mine.look.copy(background = BackgroundMode.SCENE, wallpaper = SceneId.OWN_APP, sceneMode = SceneMode.BEHIND, visualizer = VisualizerStyle.BARS))
        val now = 10_000_000L
        assertFalse(PreviousLook.keepsClosing(busy, listOf(now - 5), now))
        assertFalse(PreviousLook.keepsClosing(busy, listOf(now - 5, now - PreviousLook.LOOP_MS - 1), now))
        assertTrue(PreviousLook.keepsClosing(busy, listOf(now - 5, now - 9), now))
        val calm = PreviousLook.calm(busy, now)
        assertEquals(BackgroundMode.BLUR, calm.look.background)
        assertTrue(PreviousLook.wentCalm(calm) && PreviousLook.shouldTell(calm))
        assertSame(calm, PreviousLook.calm(calm, now + 1)) // nothing left to switch off
        val back = PreviousLook.restore(calm, now + 60)
        assertEquals(busy, back.copy(previousLook = null))
        // The same crashes don't take it away again.
        assertFalse(PreviousLook.wentCalm(back) || PreviousLook.keepsClosing(back, listOf(now - 5, now - 9), now + 90))
    }

    @Test fun powerSavingCanBeUndoneExactly() {
        val saving = PreviousLook.keep(mine, LookPreset.POWER_SAVING.applyTo(mine), 1L)
        assertEquals(mine, PreviousLook.restore(saving, 2L).copy(previousLook = null))
    }

    @Test fun aLookSavedBeforeThereWereScenesLeavesThemAlone() {
        val on = PreviousLook.pick(AppTemplate.LIME, mine, 1L)
        val json = org.json.JSONObject(on.previousLook!!)
        val old = org.json.JSONObject(json.getString("look")).apply { remove("wallpaper") }
        val s = on.copy(previousLook = json.put("look", old.toString()).toString(), look = on.look.copy(wallpaper = SceneId.OWN_APP))
        assertEquals(SceneId.OWN_APP, PreviousLook.restore(s, 2L).look.wallpaper)
    }

    @Test fun aRestoredBackupKeepsTheWayBackOnlyWhenTheLookChanges() {
        val mine = AppTemplate.MONO.applyTo(Settings())
        val same = mine.copy(autoplay = !mine.autoplay)
        assertEquals(same, PreviousLook.keep(mine, same))
        val other = AppTemplate.STAGE.applyTo(mine)
        val kept = PreviousLook.keep(mine, other)
        assertEquals(AppTemplate.STAGE, kept.look.template)
        assertEquals(mine.look, PreviousLook.restore(kept).look)
    }
}
