package com.skarif.kairos.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.PlayEventEntity
import com.skarif.kairos.data.db.PlayerDatabase
import com.skarif.kairos.playback.AmbientSound
import com.skarif.kairos.playback.SongTone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Backup and restore, end to end: back up one phone's favourites, playlists and plays, restore onto
 * an empty one whose songs have different ids, and check everything comes back on the right songs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupFlowTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private lateinit var oldPhone: PlayerDatabase
    private lateinit var newPhone: PlayerDatabase
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Before fun open() {
        oldPhone = Room.inMemoryDatabaseBuilder(ctx, PlayerDatabase::class.java).allowMainThreadQueries().build()
        newPhone = Room.inMemoryDatabaseBuilder(ctx, PlayerDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() { oldPhone.close(); newPhone.close(); scope.cancel() }

    @Test fun restoreBringsFavouritesPlaylistsAndPlaysBackOnTheSameSongs() = runTest {
        val settings = SettingsStore(ctx, scope)
        val oldSongs = (1L..4L).map { song(it, title = "Track $it") }
        oldPhone.songs().upsertAll(oldSongs)
        oldPhone.favorites().add(FavoriteEntity(2, 1_000))
        oldPhone.playlists().create("Evening", listOf(3L, 1L))
        oldPhone.playEvents().insert(PlayEventEntity(songId = 3, startedAt = 5_000, listenedMs = 120_000, completed = true))

        val json = Backup(oldPhone, settings).export(oldSongs, appVersion = "test")
        val preview = Backup(oldPhone, settings).preview(json)
        assertEquals(1, preview.favourites)
        assertEquals(1, preview.playlists)
        assertEquals(1, preview.plays)

        // The same files on the new phone get new MediaStore ids; one song is missing there.
        val newSongs = oldSongs.filter { it.id != 4L }.map { it.copy(id = it.id + 100) }
        newPhone.songs().upsertAll(newSongs)
        val result = Backup(newPhone, settings).restore(json, newSongs, parts = Backup.Parts(settings = false))

        assertEquals(1, result.favourites)
        assertEquals(1, result.playlists)
        assertEquals(listOf(102L), newPhone.favorites().all().map { it.songId })
        val list = newPhone.playlists().allLists().single()
        assertEquals("Evening", list.name)
        assertEquals(listOf(103L, 101L), newPhone.playlists().allItems().sortedBy { it.position }.map { it.songId })
        assertTrue(result.plays >= 1)
    }

    @Test fun pinsPlaylistOrderAndLikesComeBack() = runTest {
        val settings = SettingsStore(ctx, scope)
        val oldId = oldPhone.playlists().create("Evening", emptyList())
        settings.update { it.copy(pinnedPlaylists = setOf("$oldId"), playlistsOrder = PlaylistsOrder.entries.last()) }
        val likes = JSONObject().put("artists", JSONArray().put(JSONObject().put("t", "a").put("id", "x").put("name", "X")))
        val json = Backup(oldPhone, settings).export(emptyList(), likes = likes)

        settings.update { it.copy(pinnedPlaylists = emptySet(), playlistsOrder = PlaylistsOrder.entries.first()) }
        newPhone.playlists().create("Other", emptyList()) // so the restored playlist gets another id
        var restored: JSONObject? = null
        Backup(newPhone, settings).restore(json, emptyList(), mergeLikes = { restored = it })

        val newId = newPhone.playlists().allLists().single { it.name == "Evening" }.id
        assertEquals(setOf("$newId"), settings.load().pinnedPlaylists)
        assertEquals(PlaylistsOrder.entries.last(), settings.load().playlistsOrder)
        assertEquals(likes.toString(), restored.toString())
    }

    @Test fun moodsAndZenComeAlongAndADamagedMixIsCleaned() = runTest {
        val settings = SettingsStore(ctx, scope)
        val rain = mapOf(AmbientSound.RAIN to 60, AmbientSound.FIRE to 5)
        settings.update { it.copy(songTone = SongTone.LOFI, moodMix = rain, zenMood = "Storm", zenMix = rain, zenVolume = 0.25f, moodBlend = 70, moodFeel = false, moodOwn = com.skarif.kairos.playback.Air(SongTone.SEA, 8, 3)) }
        val json = Backup(oldPhone, settings).export(emptyList(), appVersion = "test")
        settings.update { it.copy(songTone = SongTone.NORMAL, moodMix = emptyMap(), zenMood = "Lofi", zenMix = emptyMap(), zenVolume = 1f, moodBlend = 50, moodFeel = true, moodOwn = null) }
        Backup(newPhone, settings).restore(json, emptyList())
        settings.settings.value.let {
            assertEquals(SongTone.LOFI, it.songTone)
            assertEquals(rain, it.moodMix)
            assertEquals("Storm", it.zenMood)
            assertEquals(rain, it.zenMix)
            assertEquals(0.25f, it.zenVolume)
            assertEquals(listOf(70, false, com.skarif.kairos.playback.Air(SongTone.SEA, 8, 3)), listOf(it.moodBlend, it.moodFeel, it.moodOwn))
        }
        // From a newer app, or damaged: what isn't known is left out, the rest stays.
        val odd = json.replace("RAIN:60,FIRE:5", "RAIN:900,WHALES:40,FIRE:-3").replace("\"Storm\"", "\"Moon base\"")
        Backup(newPhone, settings).restore(odd, emptyList())
        assertEquals(mapOf(AmbientSound.RAIN to 100), settings.settings.value.moodMix)
        assertEquals("Storm", settings.settings.value.zenMood)
    }

    @Test fun ownPicturesComeAlongButNotTooBigOnesNorOtherNames() = runTest {
        val dir = java.io.File(ctx.cacheDir, "own").apply { mkdirs() }
        java.io.File(dir, BACKGROUND_IMAGE_FILE).writeBytes(byteArrayOf(1, 2, 3))
        java.io.RandomAccessFile(java.io.File(dir, "own_app.gif"), "rw").use { it.setLength(Backup.MOST_OWN_BYTES) }
        java.io.File(dir, "own_zen.gif").writeBytes(byteArrayOf(4))
        val (along, big) = Backup.ownFiles(dir)
        assertEquals(listOf(BACKGROUND_IMAGE_FILE, "own_zen.gif"), along.map { it.name })
        assertEquals(listOf("own_app.gif"), big.map { it.name })

        val settings = SettingsStore(ctx, scope)
        val json = Backup(oldPhone, settings).export(emptyList(), extras = Backup.Extras(files = along))
        assertEquals(2, Backup(oldPhone, settings).preview(json).files)
        // Not one of ours: a damaged or made-up file can't write anywhere else.
        val odd = JSONObject(json).apply { getJSONObject("files").put("../databases/kairos.db", "AAAA") }.toString()
        val saved = HashMap<String, List<Byte>>()
        Backup(newPhone, settings).restore(odd, emptyList(), saveFile = { n, b -> saved[n] = b.toList() })
        assertEquals(mapOf(BACKGROUND_IMAGE_FILE to listOf<Byte>(1, 2, 3), "own_zen.gif" to listOf<Byte>(4)), saved)
        saved.clear()
        Backup(newPhone, settings).restore(json, emptyList(), parts = Backup.Parts(settings = false), saveFile = { n, b -> saved[n] = b.toList() })
        assertTrue(saved.isEmpty())
        dir.deleteRecursively()
    }

    @Test fun notABackupIsRefused() = runTest {
        val settings = SettingsStore(ctx, scope)
        val failed = runCatching { Backup(newPhone, settings).restore("""{"app":"Other"}""", emptyList()) }
        assertTrue(failed.isFailure)
    }

    @Test fun whatYouTurnedDownComesAlongAndAnOldLookGetsTheNewDefaults() = runTest {
        val settings = SettingsStore(ctx, scope)
        settings.update { it.copy(homeCardStyle = HomeCardStyle.MATCH_SEEKBAR, lyricsProviders = listOf(LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB), look = it.look.copy(seekHeightDp = 28, news = 1)) }
        val json = Backup(oldPhone, settings).export(emptyList(), extras = Backup.Extras(notForMe = listOf(-5L to "anna", 7L to "ben")))
        settings.update { it.copy(homeCardStyle = HomeCardStyle.TIME_OF_DAY, look = it.look.copy(seekHeightDp = 70, news = NEWS)) }
        var no = emptyList<Pair<Long, String>>()
        Backup(newPhone, settings).restore(json, emptyList(), mergeNotForMe = { no = it })
        // A song of the old phone's own has another number here: only its artist counts.
        assertEquals(listOf(-5L to "anna", 0L to "ben"), no)
        assertEquals(28, settings.load().look.seekHeightDp) // chosen, not an old default
        assertEquals(listOf(LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB), settings.load().lyricsProviders)
        assertEquals(NEWS, settings.load().look.news)
        assertEquals(HomeCardStyle.MATCH_SEEKBAR, settings.load().homeCardStyle)

        val older = JSONObject(json).apply { getJSONObject("settings").remove("defaultsRound"); remove("notForMe") }.toString()
        Backup(newPhone, settings).restore(older, emptyList())
        assertEquals(Look.DEFAULT_SEEK_HEIGHT, settings.load().look.seekHeightDp)
        assertEquals(listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU), settings.load().lyricsProviders)
    }

    @Test fun downloadsPodcastsAndImportLinksComeAlong() = runTest {
        val settings = SettingsStore(ctx, scope)
        val online = com.skarif.kairos.online.onlineSong("vid1", "Perfect", "Ed Sheeran", 263_000, "", null)
        oldPhone.songs().upsertAll(listOf(online))
        val listId = oldPhone.playlists().create("Road trip", listOf(online.id))
        val podcasts = PodcastProgress(ctx).apply { savePosition(-7, 90_000); addMark(-7, 5_000); setPlayed(-8, true) }

        val json = Backup(oldPhone, settings).export(
            listOf(online), extras = Backup.Extras(mapOf(online.id to true), podcasts.toJson(), mapOf(listId to "Spotify(kind=playlist, id=x)")),
        )
        assertEquals(1, Backup(oldPhone, settings).preview(json).downloads)

        ctx.getSharedPreferences("podcasts", Context.MODE_PRIVATE).edit().clear().commit()
        val fresh = PodcastProgress(ctx)
        val links = HashMap<Long, String>()
        val r = Backup(newPhone, settings).restore(json, emptyList(), parts = Backup.Parts(settings = false), mergePodcasts = fresh::merge, setImportedFrom = { id, l -> links[id] = l })

        assertEquals(listOf(online.id), r.downloads.map { it.id })
        assertEquals(setOf(online.id), r.downloadsWithVideo)
        assertEquals("Spotify(kind=playlist, id=x)", links[newPhone.playlists().allLists().single().id])
        assertEquals(90_000L, fresh.position(-7))
        assertEquals(setOf(-8L), fresh.played.value)
        fresh.loadMarks(-7)
        assertEquals(listOf(5_000L), fresh.marks.value[-7L])
    }
}
