package com.skarif.kairos.data

import com.skarif.kairos.online.RadioLanguage
import com.skarif.kairos.online.RadioStations
import com.skarif.kairos.online.isRadio
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.Podcast
import com.skarif.kairos.online.Podcasts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioStationsTest {
    private fun station(name: String, url: String, tags: String = "", hls: Int = 0) =
        """{"stationuuid":"$name","name":"$name","url_resolved":"$url","tags":"$tags","hls":$hls,"codec":"MP3","country":"India","favicon":""}"""

    @Test fun keepsOnlyHttpsMusicStations() {
        val json = "[" + listOf(
            station("Bollywood Hits", "https://a.example/s", "bollywood,hindi"),
            station("Aaj Tak News", "https://b.example/s", "news"),
            station("Bhakti Bhajan", "https://c.example/s", "devotional"),
            station("Radio Udaan", "https://f.example/s", "bollywood,hindi,music,talk"),
            station("News Radio Hindi", "https://g.example/s", "hindi news,music"),
            station("Old Stream", "http://d.example/s", "retro"),
            station("HLS Stream", "https://e.example/s.m3u8", "pop", hls = 1),
        ).joinToString(",") + "]"
        val got = RadioStations.parse(json, RadioLanguage.HINDI)
        assertEquals(listOf("Bollywood Hits", "Radio Udaan"), got.map { it.title })
        val s = got.first()
        assertTrue(s.isRadio)
        assertEquals("https://a.example/s", s.fileName)
        assertTrue(s.id < 0)
        assertTrue(RadioStations.inGenre(s, "Bollywood"))
    }

    @Test fun parsesPodcastFeedNewestFirstOverHttps() {
        val xml = """<?xml version="1.0"?>
            <rss xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd"><channel><title>Show</title>
            <item><title>Ep 2</title><guid>g2</guid><pubDate>Wed, 03 Dec 2025 10:00:00 +0000</pubDate><description>&lt;p&gt;Hello &amp;amp; welcome&lt;/p&gt;</description><enclosure url="http://cdn.example/2.mp3"/><itunes:duration>1:02:03</itunes:duration></item>
            <item><title>Ep 1</title><guid>g1</guid><enclosure url="https://cdn.example/1.mp3"/><itunes:duration>95</itunes:duration></item>
            <item><title>No audio</title></item>
            </channel></rss>"""
        val eps = Podcasts.parseFeed(xml, Podcast("https://feed.example", "Show", "Host", null))
        assertEquals(listOf("Ep 2", "Ep 1"), eps.map { it.title })
        assertEquals("https://cdn.example/2.mp3", eps[0].fileName)
        assertEquals(3_723_000L, eps[0].durationMs)
        assertEquals(95_000L, eps[1].durationMs)
        assertTrue(eps.all { it.isStream && !it.isRadio })
        assertEquals(0L, Podcasts.durationMs("abc"))
        assertEquals(1_764_756_000L, eps[0].dateAddedSec)
        assertEquals("Hello & welcome", Podcasts.notes[eps[0].id])
    }
}
