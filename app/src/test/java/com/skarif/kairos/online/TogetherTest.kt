package com.skarif.kairos.online

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TogetherTest {
    // --- Invite and encryption ---

    @Test fun inviteRoundTrips() {
        val a = TogetherInvite.create()
        val b = TogetherInvite.parse(a.text())!!
        assertTrue(a.text().contains(" https://kairos-music.vercel.app/join#kairos-together:${a.room}."))
        assertEquals(a.room, b.room)
        assertArrayEquals(a.key, b.key)
        assertEquals("kairos-${a.room}", b.topic)
    }

    @Test fun parseFindsInviteInsideChatText() {
        val a = TogetherInvite.create()
        val token = a.text().substringAfter("Kairos Music: ")
        val b = TogetherInvite.parse("hey!\nListen with me on Kairos Music: $token.\nsee you")
        assertNotNull(b)
        assertEquals(a.room, b!!.room)
        assertArrayEquals(a.key, b.key)
    }

    @Test fun parseRejectsJunk() {
        assertNull(TogetherInvite.parse("hello"))
        assertNull(TogetherInvite.parse("kairos-together:abc"))
        val room = TogetherInvite.create().room
        assertNull(TogetherInvite.parse("kairos-together:$room.tooShortKey"))
    }

    @Test fun sealOpenRoundTrips() {
        val a = TogetherInvite.create()
        assertEquals("""{"x":"héllo"}""", a.open(a.seal("""{"x":"héllo"}""")))
    }

    @Test fun sealUsesFreshNonce() {
        val a = TogetherInvite.create()
        assertNotEquals(a.seal("same"), a.seal("same"))
    }

    @Test fun openWithWrongKeyIsNull() {
        val body = TogetherInvite.create().seal("secret")
        assertNull(TogetherInvite.create().open(body))
    }

    // --- Snapshot and sync decisions ---

    private val song = onlineSong("dQw4w9WgXcQ", "Title", "Artist", 212_000, "Album", "https://art.example/a.jpg")

    @Test fun snapshotJsonRoundTrips() {
        val s = Snapshot(seq = 42, at = 1_765_600_000_123, playing = true, pos = 83_400, song = song)
        // dateAddedSec is "when this phone first saw it", so it isn't carried.
        fun Snapshot.plain() = copy(song = song?.copy(dateAddedSec = 0))
        assertEquals(s.plain(), Snapshot.parse(s.json())!!.plain())
        val empty = Snapshot(seq = 1, at = 5, playing = false, pos = 0, song = null, end = true)
        assertEquals(empty, Snapshot.parse(empty.json()))
    }

    @Test fun snapshotOfLocalSongHasNullSong() {
        val local = song.copy(id = 7, volume = "external_primary", fileName = "a.mp3")
        assertNull(Snapshot.parse(Snapshot(1, 0, true, 0, local).json())!!.song)
    }

    @Test fun snapshotUnder4k() {
        val long = "x".repeat(200)
        val big = onlineSong("dQw4w9WgXcQ", long, long, 1, long, "https://a/$long")
        assertTrue(TogetherInvite.create().seal(Snapshot(Long.MAX_VALUE, Long.MAX_VALUE, true, Long.MAX_VALUE, big).json()).length < 4096)
    }

    @Test fun parseRejectsOtherVersion() {
        assertNull(Snapshot.parse("""{"v":2,"seq":1,"at":0,"playing":true,"pos":0,"song":null}"""))
        assertNull(Snapshot.parse("not json"))
    }

    @Test fun expectedPositionAdvancesOnlyWhenPlaying() {
        assertEquals(13_000, expectedPosition(Snapshot(1, 1_000, true, 10_000, song), 4_000))
        assertEquals(10_000, expectedPosition(Snapshot(1, 1_000, false, 10_000, song), 4_000))
        assertEquals(0, expectedPosition(Snapshot(1, 9_000, true, 0, song), 4_000))
    }

    @Test fun guestStepLoadsNewSong() {
        val step = guestStep(Snapshot(1, 1_000, true, 10_000, song), localSongId = 5, localPosMs = 0, localPlaying = false, nowMs = 2_000)
        assertEquals(GuestStep.Load(song, 11_000, true), step)
        assertEquals(GuestStep.Load(song, 10_000, false), guestStep(Snapshot(1, 1_000, false, 10_000, song), null, 0, false, 2_000))
    }

    @Test fun guestStepSeeksPastThreshold() {
        val s = Snapshot(1, 1_000, false, 10_000, song)
        assertEquals(GuestStep.Seek(10_000, false), guestStep(s, song.id, 11_501, false, 2_000))
        // Paused and moved in one message, while this phone plays: the seek must carry the pause.
        assertEquals(GuestStep.Seek(10_000, false), guestStep(s, song.id, 40_000, true, 2_000))
        assertEquals(GuestStep.None, guestStep(s, song.id, 11_499, false, 2_000))
    }

    @Test fun guestStepMatchesPlayPause() {
        assertEquals(GuestStep.Play, guestStep(Snapshot(1, 1_000, true, 10_000, song), song.id, 11_000, false, 2_000))
        assertEquals(GuestStep.Pause, guestStep(Snapshot(1, 1_000, false, 10_000, song), song.id, 10_000, true, 2_000))
    }

    @Test fun guestStepHostLocal() {
        assertEquals(GuestStep.HostLocal, guestStep(Snapshot(1, 0, true, 0, null), song.id, 0, true, 0))
    }

    @Test fun guestStepEnded() {
        assertEquals(GuestStep.Ended, guestStep(Snapshot(1, 0, true, 0, song, end = true), song.id, 0, true, 0))
    }

    @Test fun expectedPositionStopsAtSongEnd() {
        assertEquals(212_000, expectedPosition(Snapshot(1, 0, true, 200_000, song), 60_000))
    }

    @Test fun guestStepStaleHostIsAway() {
        // A host that died hours ago left its last snapshot on the relay: don't play from it.
        val old = Snapshot(1, 0, true, 10_000, song)
        assertEquals(GuestStep.HostAway, guestStep(old, null, 0, false, 13 * 60_000))
        assertEquals(GuestStep.Load(song, 10_000, false), guestStep(old.copy(playing = false), null, 0, false, 13 * 60_000))
    }

    @Test fun snapshotOfStreamHasNullSong() {
        val radio = song.copy(fileName = "https://radio.example/live")
        assertNull(Snapshot.parse(Snapshot(1, 0, true, 0, radio).json())!!.song)
    }

    @Test fun driftNeedsBiggerGapThanSongChange() {
        val s = Snapshot(1, 1_000, true, 10_000, song)
        assertEquals(null, driftSeek(s, song.id, 13_000, true, 2_000))
        assertEquals(11_000L, driftSeek(s, song.id, 14_500, true, 2_000))
        assertEquals(null, driftSeek(s, song.id, 14_500, false, 2_000)) // buffering or paused: leave it
    }

    // --- Shared control ---

    @Test fun snapshotCarriesSenderAndRole() {
        val s = Snapshot(3, 5, true, 0, song, from = "abc", host = false)
        val back = Snapshot.parse(s.json())!!
        assertEquals("abc", back.from)
        assertEquals(false, back.host)
        // Older messages had neither: they came from the host.
        assertEquals(true, Snapshot.parse("""{"v":1,"seq":1,"at":0,"playing":true,"pos":0,"song":null}""")!!.host)
    }

    @Test fun skipRoundTripsAndIsNotASnapshot() {
        val k = TogetherSkip(seq = 9, from = "g1", forward = false)
        assertEquals(k, TogetherSkip.parse(k.json()))
        assertNull(Snapshot.parse(k.json()))
        assertNull(TogetherSkip.parse(Snapshot(1, 0, true, 0, song).json()))
    }

    @Test fun latestActionWinsWithTieBreak() {
        assertTrue(isNewer(5, "a", 4, "z"))
        assertTrue(isNewer(5, "b", 5, "a"))
        assertTrue(!isNewer(5, "a", 5, "a")) // the same message again
        assertTrue(!isNewer(4, "z", 5, "a"))
    }

    @Test fun guestsFollowFriendsOnlyOnTheHostsSong() {
        val friend = Snapshot(7, 0, false, 30_000, song, from = "g2", host = false)
        assertTrue(followable(friend, hostSongId = song.id))
        assertTrue(!followable(friend, hostSongId = 123L)) // the host has moved on: a late pause for the old song
        assertTrue(!followable(friend.copy(song = null), hostSongId = song.id))
        assertTrue(followable(Snapshot(8, 0, true, 0, null), hostSongId = song.id)) // the host may say anything
    }

    @Test fun snapshotCarriesControlAndListeners() {
        val s = Snapshot(3, 5, true, 0, song, guestsControl = false, listeners = 2)
        val back = Snapshot.parse(s.json())!!
        assertEquals(false, back.guestsControl)
        assertEquals(2, back.listeners)
        // Older messages: friends could control, nobody counted.
        val old = Snapshot.parse("""{"v":1,"seq":1,"at":0,"playing":true,"pos":0,"song":null}""")!!
        assertEquals(true, old.guestsControl)
        assertEquals(0, old.listeners)
    }

    @Test fun snapshotCarriesAudioOrVideo() {
        assertEquals(true, Snapshot.parse(Snapshot(1, 0, true, 0, song, video = true).json())!!.video)
        assertEquals(false, Snapshot.parse(Snapshot(1, 0, true, 0, song).json())!!.video)
    }

    @Test fun presenceRoundTripsAndIsNothingElse() {
        val p = TogetherPresence(seq = 4, from = "g1", here = false)
        assertEquals(p, TogetherPresence.parse(p.json()))
        assertNull(Snapshot.parse(p.json()))
        assertNull(TogetherSkip.parse(p.json()))
        assertNull(TogetherPresence.parse(TogetherSkip(1, "g", true).json()))
    }

    @Test fun listenersCountsOnlyRecentHellos() {
        val seen = mapOf("a" to 1_000L, "b" to 600_000L, "c" to 700_000L)
        assertEquals(2, countListeners(seen, nowMs = 700_000L + 10 * 60_000L))
    }

    @Test fun ntpOffsetIsTheMiddleOfTheRoundTrip() {
        // This phone is 500 ms behind; 100 ms each way.
        assertEquals(500L, ntpOffset(t0 = 1_000, t1 = 1_600, t2 = 1_600, t3 = 1_200))
    }

    @Test fun ntpTimestampReadsSecondsAndFraction() {
        val b = ByteArray(48)
        val sec = 2_208_988_800L + 1_700_000_000L // 1900 → 1970 epoch, then a 2023 instant
        for (i in 0..3) b[40 + i] = (sec shr (24 - 8 * i)).toByte()
        b[44] = 0x80.toByte() // half a second
        assertEquals(1_700_000_000_500L, ntpMs(b, 40))
    }

    @Test fun syncRateNudgesGentlyTowardTheHost() {
        assertEquals(1f, syncRate(20))       // close enough
        assertTrue(syncRate(400) < 1f)       // ahead: slow down
        assertTrue(syncRate(-400) > 1f)      // behind: speed up
        assertEquals(0.94f, syncRate(10_000), 0.0001f) // never more than 6%
        assertEquals(1.06f, syncRate(-10_000), 0.0001f)
    }

    @Test fun hostNoticesItFellBehindWhatItSaid() {
        val sent = Snapshot(1, 1_000, true, 10_000, song)
        assertEquals(false, hostOffTrack(sent, song.id, posMs = 15_100, nowMs = 6_000)) // in step
        assertEquals(true, hostOffTrack(sent, song.id, posMs = 12_000, nowMs = 6_000))  // stalled 3 s buffering
        assertEquals(false, hostOffTrack(sent.copy(playing = false), song.id, 12_000, 6_000)) // paused: nothing moves
        assertEquals(false, hostOffTrack(sent, 999L, 12_000, 6_000)) // song changed: that sends anyway
    }

    @Test fun sendGateCollapsesScrubbing() {
        val gate = SendGate()
        var sends = 0
        var due = -1L
        for (t in 0L..3_000L step 100) {
            if (due in 0..t) { sends++; gate.sent(due); due = -1 }
            due = t + gate.offer(t)
        }
        if (due >= 0) sends++
        assertTrue("sends=$sends", sends <= 3)
        assertEquals(0, SendGate().offer(0))
    }

    // --- Relay ---

    @Test fun messageOfReadsMessageEvents() {
        assertEquals("abc==", NtfyRelay.messageOf("""{"id":"x","time":1,"event":"message","topic":"t","message":"abc=="}"""))
    }

    @Test fun messageOfSkipsKeepalive() {
        assertNull(NtfyRelay.messageOf("""{"id":"x","time":1,"event":"keepalive","topic":"t"}"""))
        assertNull(NtfyRelay.messageOf("""{"id":"x","time":1,"event":"open","topic":"t"}"""))
    }

    @Test fun messageOfSkipsJunk() {
        assertNull(NtfyRelay.messageOf(""))
        assertNull(NtfyRelay.messageOf("<html>"))
    }

    @Test fun sentOfMapsStatus() {
        assertEquals(NtfyRelay.Sent.OK, NtfyRelay.sentOf(200))
        assertEquals(NtfyRelay.Sent.LIMITED, NtfyRelay.sentOf(429))
        assertEquals(NtfyRelay.Sent.FAILED, NtfyRelay.sentOf(500))
    }

    @Test fun openGarbageIsNull() {
        val a = TogetherInvite.create()
        assertNull(a.open("not base64 !!"))
        assertNull(a.open("AAAA"))
        assertNull(a.open(""))
    }
}
