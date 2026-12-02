package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity

/** Library songs for the flow tests. */
internal fun song(id: Long, title: String = "Song $id", artist: String = "Artist") = SongEntity(
    id = id, title = title, artist = artist, album = "Album", albumId = 1, durationMs = 180_000L + id,
    track = id.toInt(), year = 2020, folder = "Music/", fileName = "song$id.mp3", volume = "external_primary",
    mimeType = "audio/mpeg", sizeBytes = 4_000_000, dateAddedSec = 1_700_000_000 + id, bitrate = 320,
)
