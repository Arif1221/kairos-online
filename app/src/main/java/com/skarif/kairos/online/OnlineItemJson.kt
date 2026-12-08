package com.skarif.kairos.online

import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import org.json.JSONObject

internal fun OnlineItem.toJson(): JSONObject = when (this) {
    is OnlineItem.Track -> JSONObject().put("t", "s").put("id", song.fileName).put("title", song.title).put("artist", song.artist)
        .put("album", song.album).put("ms", song.durationMs).put("art", song.artUrl)
    is OnlineItem.Artist -> JSONObject().put("t", "a").put("id", id).put("name", name).put("art", art).put("detail", detail)
    is OnlineItem.Collection -> JSONObject().put("t", "c").put("id", id).put("title", title).put("owner", owner).put("art", art)
        .put("album", isAlbum).put("n", count)
}

private fun JSONObject.str(k: String) = optString(k).takeIf { it.isNotEmpty() && it != "null" }

internal fun itemFromJson(o: JSONObject): OnlineItem? = when (o.optString("t")) {
    "s" -> {
        val vid = o.getString("id")
        OnlineItem.Track(
            // Same id as the source gives it, so a song saved from Explore is the same row as from search.
            SongEntity(
                id = onlineId(vid), title = o.getString("title"), artist = o.getString("artist"), album = o.optString("album"),
                albumId = 0, durationMs = o.optLong("ms"), track = 0, year = 0, folder = "", fileName = vid,
                volume = ONLINE_VOLUME, mimeType = "audio/opus", sizeBytes = 0, dateAddedSec = System.currentTimeMillis() / 1000,
                bitrate = 0, artUrl = o.str("art"),
            ),
        )
    }
    "a" -> OnlineItem.Artist(o.getString("id"), o.getString("name"), o.str("art"), o.str("detail"))
    "c" -> OnlineItem.Collection(o.getString("id"), o.getString("title"), o.str("owner"), o.str("art"), o.optBoolean("album"), o.optInt("n"))
    else -> null
}
