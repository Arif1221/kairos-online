<div align="center">

<img src="docs/store/icon-512.png" width="112" alt="Kairos Music app icon" />

# Kairos Music

**Your music and YouTube Music in one player: the songs on your phone, streaming (audio, or video when a song has one), downloads and word-by-word synced lyrics. No account and no ads.**

[![Latest release](https://img.shields.io/github/v/release/Arif1221/kairos-online?label=release&color=8B6CFF)](https://github.com/Arif1221/kairos-online/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/Arif1221/kairos-online/build.yml?branch=main)](https://github.com/Arif1221/kairos-online/actions/workflows/build.yml)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

[Website](https://kairos-music.vercel.app/android) · [Download the APK](https://github.com/Arif1221/kairos-online/releases) · [Report a bug](https://github.com/Arif1221/kairos-online/issues/new?template=bug_report.yml) · [Request a feature](https://github.com/Arif1221/kairos-online/issues/new?template=feature_request.yml)

</div>

> **Kairos Music** used to be called **Kairos Online**; the repository, package (`com.skarif.kairos.online`) and `v*-online` release tags keep the old name, so updates install over it as before. The offline app (Play Store) is a separate project: [Arif1221/kairos](https://github.com/Arif1221/kairos).

Kairos Music plays the music already on your phone (MP3, FLAC, M4A/AAC, OGG, Opus, WAV) and streams audio, or video for songs that have one, from YouTube Music and YouTube. No account and no ads. It is built with Jetpack Compose and Media3 (ExoPlayer).

<p align="center">
  <img src="docs/screenshots/home.webp" width="23%" alt="Home in light mode: the page takes its colours from the cover that is playing, with Quick picks and the floating dock" />
  <img src="docs/screenshots/player.webp" width="23%" alt="Now playing: the cover, the Minimal Wave+ seek bar, controls and the Audio/Video switch" />
  <img src="docs/screenshots/lyrics.webp" width="23%" alt="Lyrics: word-by-word synced lyrics" />
  <img src="docs/screenshots/scene.webp" width="23%" alt="A drawn scene: sky lanterns over a lake, in the colours of the cover" />
</p>
<p align="center">
  <img src="docs/screenshots/templates.webp" width="23%" alt="Settings, Templates: a stack of looks to swipe through and use in one tap" />
  <img src="docs/screenshots/lime.webp" width="23%" alt="The Lime template: near-black with one lime accent, the cover round on its own blurred light" />
  <img src="docs/screenshots/midnight.webp" width="23%" alt="The Midnight template: a round cover inside a progress ring" />
  <img src="docs/screenshots/search.webp" width="23%" alt="Online search: YouTube Music results with the Offline/Online switch" />
</p>
<p align="center"><sub>Kairos Music on Android.</sub></p>

## Features

**Lyrics**
- Time-synced lyrics with a karaoke-style fill that moves line by line, start to finish
- Reads lyrics embedded in the file (MP3 `USLT`/`SYLT`, FLAC Vorbis comments, M4A `©lyr`) and `.lrc` files next to your songs
- Word-by-word sweep when the file has enhanced-LRC word times (`<00:12.30>`), done when the last word ends; `[offset]` tags and a per-song timing fix in 0.1 s steps
- Make it yours: system (Material You) colours, colour style (natural, vivid, soft, mono), cover shape (rounded, squircle, circle, cookie), interface size, solid and aurora backgrounds, and your own .ttf/.otf font
- Duets: lines tagged `v1:` / `v2:` put the second singer on the right. Backing vocals in brackets, "(oh oh)", are smaller and softer
- Tap a line to jump there
- Fetch missing lyrics (synced or plain, your pick), keep them in the app, or save them as `.lrc` next to the song. Sources, in the order you set: LRCLIB, NetEase Cloud Music, Kugou, lyrics.ovh, lrc.red and YouTube Music; all are on, and you can turn any of them off
- Word-by-word lyrics from NetEase and Kugou (the line fills as each word is sung), optionally replacing line-synced lyrics from your files; fetch on Wi-Fi only; choose how long a song with no lyrics is left before it is tried again
- Translate lyrics under the original (off by default; Google Translate) and show them in Latin letters for other scripts (on-device romanization)
- **Lyrics editor** with three modes: fix words and nudge times; **Sync lines**, where you tap as each line starts (turns plain lyrics into synced ones); and **Sync words**, where you tap each word as it's sung for the karaoke fill (saved as enhanced LRC)
- Two ways to show them: Lines, or Kinetic (big words on the beat, in five styles). Both can fill the whole screen
- **A background of its own for the lyrics**: the blurred album to begin with, or a scene that moves with the music, like a rainy window, a night drive, a campfire, northern lights or the deep sea, in the cover's colours. The picture button on the lyrics page and Settings › Scenes and moods choose it
- Share one or several lines as a quote card over the album cover, or as a 9:16 video with the song's audio

**Sound**
- Hi-res output (32-bit float) and bit-perfect USB output on Android 14+
- Its own sound engine: 10-band equalizer that matches the curve you draw, bass and treble, 26 presets, a separate EQ per output, bass enhancer, loudness, stereo width, balance, crossfeed and room reverb
- **Moods**: real recordings to play under your music (rain on a window or a tent, waves, a stream, birds, pines in the wind, a fire, a café and more), as one-tap moods or your own mix, where every sound is a tile you tap to add and slide across for its volume. They are in the app, so there is nothing to download, and they stay under the song: a quiet one gets a quieter rain. Each mood also makes the song sound as if it played there: underwater in Deep sea, on an old radio in Farm at dusk, across a valley in Cliff house. Off brings your own sound back, a switch keeps only the sounds, Blend sets how loud they are against the song, and the tones (Warm, Lofi, Old radio, Next room, Underwater) and reverbs can be used by themselves
- **Zen**: the whole app gives way to one of 22 places with its sounds, some with a soft piano, a guitar or lofi beats, and a clock, with a ring of light to breathe with and a timer that fades sound and picture out. The music waits and comes back afterwards; Zen keeps playing with the phone locked
- A control panel over the player: equalizer, effects, space, background, lyrics and sleep timer in one place; moods have a panel of their own
- ReplayGain (track and album), gapless playback
- Sleep timer that can fade out or stop at the end of the song

**Library**
- Songs, albums, artists and genres, with an A–Z fast scroller
- Songs with several artists ("A feat. B") show under each of them
- Choose which folders to scan; skip short clips
- Playlists, favourites, and auto playlists: Most played, On repeat, Recently added, Forgotten gems, genre mixes and more
- Listening stats: time listened, top songs and artists, streaks, and a year-in-review story
- Song radio and Smart Shuffle built from what you play together, with artists and albums spread out
- Drag to reorder the queue; shake to reshuffle what's coming up
- Playlist menu: sort (title, artist, album, newest, oldest, shuffle order), duplicate, and remove duplicate songs, all with undo
- Scrobbling to [ListenBrainz](https://listenbrainz.org): paste your token once; a song counts after half of it or four minutes, and listens made offline wait and go out later. Off until you connect, never sent in Offline mode
- **Listen together** with friends anywhere: tap the people button in the player and share the link, or let a friend beside you scan the code. Everyone hears the same song, audio or video, kept in step by gently speeding up or slowing down. Anyone can play, pause, seek or skip, or the host can keep control. The button pulses and shows how many friends are listening. No account: messages go through the free [ntfy.sh](https://ntfy.sh) relay, end-to-end encrypted so it can't read them; its free daily limit is about 250 messages per phone, roughly 10–12 hours of hosting a day
- **My devices**: scan a code in Kairos for Windows once, and the phone is its remote and the music moves between the two, straight over your own Wi-Fi, encrypted, without an account
- Backup and restore of favourites, playlists (with their covers), history, lyrics edits, online songs and settings to one file, with what you marked "Not for me" and your own background picture, font and GIFs (up to 12 MB together). Restore lets you pick what comes back (library, history, settings), only adds, and tells you which songs aren't on the phone. Automatic weekly backups to a folder you choose; older backups still restore

**Design**
- The whole app takes its accent colour from the cover that is playing
- One player surface: swipe the mini player up into the full player and back down
- Swipe the cover to change song; swipe rows to play next or remove
- A living background: the album art drifts and breathes behind every screen while music plays
- Vinyl mode for the player, an edge glow with each new song, and a "Kairos moment" when the chorus hits
- Light, dark and pure-black themes
- Frosted-glass dock, mini player and title bar that blur the page under them (real blur on Android 12+; older versions get a plain, more opaque bar)
- Five templates, each a whole look in one tap: Kairos, Lime, Midnight, Mono and Stage; then every part tunable on its own. Trying one is safe: undo it, or go back to your previous look with all your changes
- A Downloads page with pause and resume, Wi-Fi only, retry, search, sorting, sizes, multi-select and a "Free up space" helper
- The Seekbar Collection: 7 animated, hand-drawn seek bar scenes (Sakura Flow, Aurora Drift, Starry Horizon, Minimal Wave+, Firefly Grove, Desert Dunes, Winter Snow), 4 simple ones (Ribbon, Strings, Melody, Pulse), 6 playful ones that react to how you drag (Balloon, Liquid, Yarn, Vine, Comet, Dominoes), a plain Line and the original Classic Bars, plus an Animation setting (Still, Calm, Normal, Lively)
- Backgrounds: the blurred album (Soft, Fractal glass, Frosted, Textured glass, Rain or Smoke), Gradient, Artwork, your own image, Aurora, Live or Solid
- **Backgrounds that move** while music plays: 17 live ones, nine of them silks (satin, velvet, smoke, northern lights, liquid) and the others pictures in motion (hologram, light sweep, butterfly, ember, tunnel, coils), in the colours of each cover or in their own. Choose one, or let each song have its own. The light theme lays frosted white cards and bars on them. Places like a gramophone that plays petals, whales over the clouds, a lantern stag or a windy meadow are under the lyrics and in Zen, where there are also three pixel-art loops. A slider sets how soft they are; they slow down when you pause and stand still in battery saver. They are in Settings › Backgrounds, and the moods and Zen in Settings › Moods and Zen and in the menu
- Five resizable home-screen widgets: Now playing, Music controls, Lyrics and Vinyl, with a seek bar you tap to jump (Android doesn't let widgets be dragged), and Zen, which starts its sounds and moves to the next place
- Picked for you on Home: new songs as a row of records, each with the artist of yours it goes with. It chooses by all your listening so far: what you play now and what you have loved for months, likes and playlists, minus what you skip or keep passing over. All of it happens on the phone, from songs YouTube has already sent for your searches, radios and pages, so it asks for nothing itself. Explore beside it has only artists you have never played

## Download

Get `Kairos-Music-<version>.apk` from the latest `v*-online` release on [Releases](https://github.com/Arif1221/kairos-online/releases). Kairos Music is not on the Play Store and never will be (it streams through an unofficial YouTube API). It installs next to offline Kairos (`com.skarif.kairos.online`).

> Builds up to 0.7.5.2-online were signed with a retired key. If one is installed, uninstall it once before installing 0.7.6.1-online or later.

### Requirements
Android 9 (API 28) or newer. Bit-perfect USB output needs Android 14.

## Known issues

- **Streaming can break without warning.** Kairos Music reads YouTube through NewPipe Extractor, an unofficial API. When YouTube changes, search or playback can stop until the extractor is updated and a new Kairos Music build ships.
- **Some folders can't be added.** A folder with a `.nomedia` file is never indexed by Android, so Add a folder can't bring it in.
- **Automatic backup runs only when you open the app.** It doesn't run in the background.
- **Download speed depends on YouTube.** Files are fetched in parallel pieces; when YouTube doesn't report a file's size, that file falls back to a single, slower request.
- **Bit-perfect USB output** needs Android 14 or newer and a DAC that supports it.

Found something else? [Open an issue](https://github.com/Arif1221/kairos-online/issues).

## Privacy

Kairos Music collects nothing about you or your music and has no account. Once a day it opens a tiny page on its own site, so the site can count how many people use it; no ID goes along, and you can turn it off. To stream, it talks to YouTube (search, stream URLs, audio; and, for Home, the titles and artists of the songs you play most) and to [LRCLIB](https://lrclib.net) (lyrics) and, unless you turn them off, NetEase, Kugou, lyrics.ovh, lrc.red and YouTube Music for lyrics; those services see your IP address and what you search or play, as with any client. Your library, playlists, history and the stream cache stay on your phone. Read the full [privacy policy](PRIVACY.md).

## Online

### Online features

- **Same dock as offline Kairos**: Home · Library · ▶ Now playing · Stats · Search.
- **Home** (streaming and your phone together): **Jump back in** (streamed and local), **Quick picks** woven from YouTube mixes of the songs you play most, **Your downloads**, **Made for you** mixes, then **Your artists**, **Playlists for you**, **New releases** and **Charts**. Mood chips (Chill, Party, Focus, Bollywood, Lo-fi...) switch Home to playlists and songs for that mood. Online shelves are saved on the phone, so Home opens instantly and refreshes every 6 hours.
- **Library**: tiles for **Favourites, Playlists, liked Artists, liked Albums, Downloads and Recently played** (streamed or not) above the music files on this phone.
- **Artist pages** list all the songs YouTube Music has for an artist, best known first (up to about 150), with their albums.
- **Like** online artists, albums and playlists from their pages; liked artists lead Home's "Your artists".
- **Search**: one box for YouTube Music and this phone. Matches on this phone come first; chips filter **Songs, Videos, Artists, Albums & playlists** or **On this phone**. Suggestions as you type, more results as you scroll. Where YouTube Music's song search comes back empty, music videos are ranked instead (official audio first; covers, reactions, mashups and jukeboxes last) and their titles tidied ("Artist - Song (Official Video)" becomes "Song" by "Artist").
- **Import a playlist**: paste a public playlist or album link from Spotify, YouTube Music, Apple Music or Deezer (Playlists > From another app), choose a .csv or .m3u file, or paste a list with one "Artist - Title" on each line. No login. Songs are looked up on YouTube Music, then on this phone; the playlist keeps its cover, and any song it can't find you can match by hand. Importing the same link again adds only what's new. Spotify gives its first 100 songs for sure, more when its web player allows.
- **Open links**: share a song, album, playlist or artist from YouTube, Spotify, Apple Music or Deezer to Kairos. Songs play at once. On Android 12+ you can also let Kairos open tapped links (Settings > Online).
- **Tips** on Home, Library and Search explain what each part does; close them once, or bring them back in Settings.
- **In-app updates**: when a new version is out, a popup shows what's new; **Update now** downloads it and installs it over the current version. On Android 12+ that needs no confirmation once you've let Kairos install updates (asked the first time). Android only installs it if it's signed with the same key.
- **Album, playlist and artist pages** for online results, with Play, Shuffle, Radio and **Save** (as one of your playlists).
- **Online radio**: tapping an online song plays it with its YouTube mix after it, and autoplay continues an online queue with the mixes of its last three songs. Both are put in order by your taste: artists you finish come sooner, songs you skip or just heard later, and at least one song in five is by someone new to you. Local songs keep the library radio.
- **Video**: a **Song | Video** switch at the top of the player for online songs. The video fits the cover (double-tap to fill), starts at the same second and goes back to the song's sound when you close the player or change song. Songs with no matching video stay on audio and the queue keeps going; **Find video** and **Pick a video** let you search by hand. Lyrics can show as subtitles over the picture. While a video plays, the buttons over it fade after a few seconds; tap the video to bring them back (or turn that off with the eye button). Video quality: Auto, 360p, 480p, 720p or 1080p (data saver on mobile data caps it at 360p). Shorts are skipped.
- **Waiting note**: a song or video that keeps loading says what it waits for: YouTube's answer, the sound itself, or a slow download (or "You're offline"). A song YouTube doesn't answer for is tried again and then skipped, in well under a minute; a video that stays stuck retries once, then falls back to the sound.
- **Settings > Streaming**: Data saver (~50 kbps), Normal (~128 kbps) or High (~160 kbps Opus), plus "Data saver on mobile data" (default on), and an **Online check** that tries search, radio and playback once and shows what works on your network.
- **Save to phone**: online songs, albums and playlists as **M4A files in Music/Kairos**, tagged with title, artist and cover, so any app can play them.
- **Downloads**: tap the download button on any online song (or in the player), or hold a song and tap **Download**, or use **Download all** on an album, playlist or artist page. The download button offers **Audio + video**, **Audio only** or **Save audio to phone (M4A)**. Downloads are kept until you remove them (separate from the stream cache) and live under Library > Downloads and on Home.
- **Works offline after streaming**: played songs are kept in a 1 GB stream cache (oldest go first) and replay with no connection. Home shows them when you're offline. Video has its own 128 MB cache, so it never pushes audio out.
- **Synced lyrics** for online songs from [LRCLIB](https://lrclib.net) (free, no key) and the other sources you turn on, with the same download panel as local songs.
- **Reliability**: YouTube requests are retried once; a song that fails to load is skipped (up to 3 in a row) instead of stopping playback. Search and Home show an offline state and reload when the connection returns.
- **Welcome screens** for Kairos Music: streaming in the tour, and **Just stream from YouTube Music**, which needs no music permission.
- Sharing an online song shares its YouTube Music link.
- Online songs can be favourited, added to playlists, queued, and count in Stats. No ReplayGain for them (no file to read).

### How it is wired

- `main/.../online/OnlineMusic.kt` is the only thing the rest of the app knows about; `Flavor.online` is the `YouTubeMusic` behind it. `online` is the only Gradle flavor, kept because the app id, task names and release tags use it.
- Online songs are normal `songs` rows with a **negative id** and `volume = "online"`, so favourites, playlists, stats and the queue need no special cases. They are saved only once played, favourited or added to a playlist, and never appear in the Library.
- Online state that isn't playback (Home shelves, online search, network, cache) lives in `ui/OnlineFeatures.kt`, not `MainViewModel`.
- Playback goes through `RoutingDataSource`: local Uris go straight to the file, and `kairos-yt:` Uris go through `CacheDataSource` and then `ResolvingDataSource` (the stream URL is only fetched for bytes not in the cache). Each song's quality is pinned the first time it's opened, because seeking reopens the stream at a byte offset and a quality change mid-song would corrupt it.
- Quality is read each time a stream opens (`dataSourceFactory(context, quality)`), so the setting and Wi-Fi/mobile changes apply from the next song. Resolved URLs are cached per song and quality for 3 hours.
- Stream URLs expire, so the player gets `kairos-yt:<videoId>` and a `ResolvingDataSource` swaps in a fresh URL when the song is opened.
- YouTube access goes through [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (unofficial). When streaming breaks, bump `newpipeExtractor` in `gradle/libs.versions.toml` first.

> NewPipeExtractor is GPL-3.0, so the online APK must be distributed under the GPL-3.0.

## Build from source

You need JDK 17 and the Android SDK (compile SDK 37), or an Android Studio version that supports Android Gradle Plugin 9.5.

```bash
git clone https://github.com/Arif1221/kairos-online.git
cd kairos-online
./gradlew assembleOnlineDebug        # debug APK in app/build/outputs/apk/online/debug/
./gradlew testOnlineDebugUnitTest    # unit tests (lyrics, scenes, library index, song and video matching, playlist import, content filters)
```

Release builds are signed in CI with a key stored in GitHub secrets. Local release builds without that key are signed with your debug key, so they install on your own phone.

## How it is built

| Part | What it uses |
|---|---|
| UI | Jetpack Compose, Material 3, one `MainViewModel` exposing `StateFlow`s |
| Playback | Media3 ExoPlayer in a `MediaSessionService` (notification, lock screen, headset buttons) |
| Library | MediaStore scan into Room; settings in DataStore |
| Lyrics | A tag reader and LRC parser in plain Java, with no Android imports, so they run in unit tests |
| Colour | Palette API: the accent is the colour that covers the most of the cover |
| Audio | Kairos's own DSP engine (EQ, effects, reverb, look-ahead limiter) in front of the audio sink, float output, `AudioManager` mixer attributes for bit-perfect USB |
| Online | NewPipeExtractor for YouTube, OkHttp, a 1 GB audio and 128 MB video cache on Media3 `CacheDataSource` |
| Performance | Baseline profile, JankStats-based on-device performance log, cover cache on disk |

```
app/src/main/java/com/skarif/kairos/
├── ui/          screens, player layer (PlayerSheet, VideoLayer), scenes, theme, motion tokens, components
├── playback/    PlaybackService, PlayerConnection, AudioEffects, BitPerfect, SleepTimer
├── data/        Room database, MediaScanner, SettingsStore, Lyrics and Artwork repositories, Backup
├── online/      shared online code: song and video matching, playlist import (Spotify, Deezer, links), content filters, self-update
├── perf/        PerfLog (dropped-frame log)
├── widget/      home-screen widgets (Now playing, Music controls, Lyrics, Vinyl, Zen)
└── lyrics/      TagReader and LrcParser (pure Java)

app/src/online/  YouTubeMusic, StreamCache, NewPipeDownloader
```

### Performance notes
- The live background and the scene behind the lyrics share one painter, and only the one that is seen runs. It is painted 480 rows high and blurred (more by day, when dark words lie on bright strokes), 30 times a second, off the main thread. The still ones (Satin, Petals…) are painted once, sharp, and cost nothing after that. In Zen a live scene has 300,000 dots at most, and fewer on a phone that can't keep up. One picture is shared by every page; paused music asks for only a few slow frames.
- When the phone reports that it is hot, scenes go on slowly, at a third of the pictures. In its battery saver the wallpaper, scenes and seek bars are still pictures, the glass is plain and the screen is asked for 60 Hz. Zen goes on, slowly.
- A mood's sound is made once, in a few seconds, and kept in `cacheDir/sounds`.
- The living background is drawn from one pre-blurred 64 px cover (no live blur), on a ~30 fps clock that pauses while anything scrolls.
- Frosted glass blurs only the rectangle of the bar it sits on, so its cost is the size of the bar, not the screen. It is skipped while the bar is moving.
- Covers: list rows ask for a small image and decode it at reduced size; full-size art is only fetched for the player. Downloaded covers are kept in a 48 MB disk cache (`cacheDir/art`), so Home does not re-download them on every launch.
- Video: the player buffer is capped at 48 MB, codecs queue asynchronously and a failing decoder falls back to the next one; the glow behind a fitted picture is sampled every 2.5 s.
- **Settings > Performance log** lists every dropped frame with what the app was doing at the time, and can be shared with a bug report.
- To measure a change, compare the dropped-frame percentage in that log before and after, on the same phone doing the same thing.

## Developer

<img src="docs/developer.jpg" width="96" align="left" alt="SK Arif Hossain" />

**SK Arif Hossain** builds Kairos on his own: design, code and releases. B.Tech IT student from West Bengal, India.

[Instagram](https://www.instagram.com/seeking.starlight) · [GitHub](https://github.com/Arif1221) · [LinkedIn](https://www.linkedin.com/in/skarifhossain-it)

<br clear="left" />

## Contributing

Bug reports, ideas and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first; coding agents also read [AGENTS.md](AGENTS.md). For security issues, see [SECURITY.md](SECURITY.md).

## Credits

Kairos Music is built with these, and thanks everyone behind them:

| Project | By | Licence |
|---|---|---|
| [Kotlin](https://kotlinlang.org) and kotlinx.coroutines | JetBrains | Apache 2.0 |
| [Jetpack Compose](https://developer.android.com/jetpack/compose), Material 3, AndroidX (Core, Activity, Lifecycle, Navigation) | Google, Android Open Source Project | Apache 2.0 |
| [Media3](https://developer.android.com/media/media3): ExoPlayer, MediaSession, cache | Google, Android Open Source Project | Apache 2.0 |
| Room, DataStore, Palette | Google, Android Open Source Project | Apache 2.0 |
| [Guava](https://github.com/google/guava) | Google | Apache 2.0 |
| [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) | Team NewPipe | GPL 3.0 |
| [OkHttp](https://square.github.io/okhttp/) and Okio | Square | Apache 2.0 |
| [Rhino](https://github.com/mozilla/rhino) | Mozilla | MPL 2.0 |
| [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) and ZXing | JourneyApps and the ZXing authors | Apache 2.0 |
| [jsoup](https://jsoup.org) | Jonathan Hedley | MIT |
| [nanojson](https://github.com/mmastrac/nanojson) | Matt Mastracci | MIT / Apache 2.0 |
| [Protocol Buffers Lite](https://protobuf.dev) | Google | BSD 3-Clause |
| [desugar_jdk_libs](https://github.com/google/desugar_jdk_libs) | Google | GPL 2.0 with Classpath Exception |
| [Urbanist](https://github.com/coreyhu/Urbanist) font | Corey Hu | SIL OFL 1.1 |
| Inter, Outfit, Manrope, Rubik and Plus Jakarta Sans fonts | Their authors | SIL OFL 1.1 |
| [LRCLIB](https://lrclib.net) lyrics | LRCLIB | Free public API |
| [ntfy.sh](https://ntfy.sh) relay for Listen together | Philipp C. Heckel and the ntfy project | Free public service |
| time.android.com time server for Listen together | Google | Public SNTP service |
| NetEase Cloud Music, Kugou, lyrics.ovh and lrc.red lyrics | Their owners (Kairos is not affiliated) | Public web endpoints, optional |
| [Radio Browser](https://www.radio-browser.info) stations | The Radio Browser community | Free public API |
| Apple Podcasts directory | Apple (Kairos is not affiliated) | Free public API |
| [ListenBrainz](https://listenbrainz.org) | MetaBrainz Foundation | Free public API, optional |
| Google Translate for lyrics | Google (Kairos is not affiliated) | Public web endpoint, optional |
| Spotify, Apple Music and Deezer: song names of imported playlists and opened links | Their owners (Kairos is not affiliated) | Public web pages and APIs |
| YouTube Music and YouTube | Google (Kairos is not affiliated) | Content source |

The sounds in Moods and Zen are recordings by many people: each is named, with its licence, in [CREDITS.md](CREDITS.md). The same lists are in the app under Settings > Credits.

## License

Copyright © 2026 SK Arif Hossain. Kairos Music is free software under the [GNU General Public License v3.0](LICENSE) (it has to be: NewPipe Extractor is GPL-3.0). **Use it, change it, share it, but credit it:** under the extra terms in [NOTICE](NOTICE), anything based on this code must keep that file and show "Based on Kairos by SK Arif Hossain" in its credits, and may not use the Kairos name or icon.

The Urbanist font is under the [SIL Open Font License](app/src/main/assets/licenses/urbanist-OFL.txt).
