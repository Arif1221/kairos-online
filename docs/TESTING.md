# Testing Kairos Music

## Automated (runs on every push, in CI)

`./gradlew testOnlineDebugUnitTest` runs on the JVM. No emulator is needed: Robolectric provides Android, and the Compose UI tests run on it too.

| Flow | Test | What it checks |
|---|---|---|
| Add to playlist | `PlaylistOpsTest` | Ticks (all, some, none), what Save adds and removes, never a duplicate |
| Add to playlist | `PlaylistFlowTest` | The same against the real database: pick twice, untick, select-and-remove, Undo |
| Add to playlist (UI) | `PickRowUiTest` | A picker row on screen: name, count, ticks on tap, "has some of these" |
| Backup and restore | `BackupFlowTest` | Back up one phone, restore onto another with different song ids: favourites, playlists, plays land on the right songs; a non-backup is refused; own pictures come along, too big ones and unknown file names don't |
| Download | `DownloadPlanTest` | File size from the URL, pieces that cover the file exactly once, quality never below the setting |
| Play (queue) | `QueueOpsTest` | Removing several queue rows, stable keys |
| Asking YouTube | `RequestCountTest`, `PaceTest` | How many requests each action costs, counted with the real extractor and a made-up YouTube; taps go first, the rest keep their gaps, and a refusal pauses only the network it came on |
| Widgets | `WidgetLayoutTest` | Widget layouts use only views Android allows; anything else shows "Can't load widget" |
| Scenes | `ScenesTest` | Which scene a song gets, when a song counts as having no lyrics, and that every scene draws at any size, by day and by night. Live wallpapers need a real graphics chip: look at them on a phone |
| Moods and Zen | `AmbientSoundsTest`, `EffectsTest` | Every sound is in the app and credited, no two moods read the same, mixes survive saving, tones cut the highs, and Zen's timer keeps its time while paused. That a sound loops without a gap: listen on a phone |
| Listen together | `TogetherTest` | Invite in chat text, encryption (wrong key, garbage), snapshot under 4 KB, guest load/seek/play/pause decisions, send throttle, relay lines and status codes |
| Equalizer | `EqPresetsTest`, `KairosDspTest`, `EffectsTest` | Saved curves and per-output EQ; the played curve matches the drawn one, boosts never clip, flat is exact; reverb rooms, bass enhancer, loudness, crossfeed, width and balance |

Playback itself (the media service, ExoPlayer, the notification) is not covered: it needs a real device or an emulator.

## On the phone, before each release

Tick these on a real phone. Each was added recently, and code checks alone don't prove it works on a phone.

**Library and playlists**
- [ ] Hold a song › Add to playlist: the picker shows ticks for playlists that already have it; Save adds; Undo works
- [ ] Hold a song › Select songs: tick several, use Play, Add to…, Like, Remove (in a playlist)
- [ ] Playlist with 12+ songs: Find in playlist filters; removing while filtered removes the right song
- [ ] Playlists page: Pin to top, change the order, find by name
- [ ] Library › Music folders › Add a folder: pick a folder copied over USB; its songs appear

**Listen together** (two phones, the guest on mobile data)
- [ ] Host: player ⋮ › Listen together › Start; send the invite. Guest: ⋮ › Listen together › Join, invite already filled in from the clipboard; the host's song starts at the host's spot
- [ ] Host pauses, plays, seeks, skips: the guest follows within a few seconds
- [ ] Guest pauses, plays, seeks: the host (and other guests) follow, with "A friend paused" / "A friend pressed play"
- [ ] Guest taps Next or Previous: the host's phone skips ("A friend skipped") and everyone gets the new song
- [ ] Both tap play/pause at nearly the same time: everyone ends up in the same state
- [ ] Host turns off "Friends can control" in the sheet: guest's taps say "The host is controlling the music" and change nothing; on again: they work
- [ ] Guest joins: host sees "A friend joined" and a 1 on the top-bar button, which pulses while the session is on; guest leaves: "A friend left", count drops
- [ ] Host plays a song from their phone: guest pauses, "Host is playing a song from their phone"; host goes back to an online song: guest follows again
- [ ] Guest picks another song or list: "Stopped listening together"; a phone call on the guest pauses only the guest
- [ ] Guest airplane mode on, then off: "Reconnecting…", then back in step
- [ ] Host: top-bar button › Stop: guest sees "Session ended"; nothing about the session shows on the cover
- [ ] Screen off on the host for a few songs: guest keeps following

**Online**
- [ ] Download 3–5 songs: noticeably faster than 0.9.4.14; the progress bar moves smoothly
- [ ] Settings › Online › Download quality: Data saver vs High give different file sizes
- [ ] Save to phone: the song shows under Downloads › Saved to phone
- [ ] Import a Spotify playlist of 100+ songs: all come in, or the reason shows in brackets
- [ ] Check for updates (Settings main page) reports the state

**Look**
- [ ] Each template (Kairos, Lime, Midnight, Mono, Stage): Home, a playlist, the player, the side menu, a pop-up
- [ ] Lyrics › the picture button: Same as app shows the app's background; a scene moves smoothly behind the words from the first second, also right after picking another; it slows down when you pause. A song with no lyrics says so, on the same background
- [ ] Clear what is playing › menu › Watch a scene: arrows switch scenes; Play something for me starts music
- [ ] Blur background, light and dark: the cover's shapes and colours show, nothing milky
- [ ] Share one lyric line and several: the cover fills the card, no border
- [ ] Fresh install (or clear data): onboarding is three steps (Welcome, Your style, Your music), pick a template, scan
- [ ] Launcher icon is the record; Android 13+ themed icon

**Sound**
- [ ] Equalizer › Reverb: Large hall is clearly heard with the equalizer off; Off removes it; it survives a restart
- [ ] Player › Moods (the moon) › Rainy day: rain under the song; it stops with the song. Each mood changes the song too (Deep sea: underwater; Farm at dusk: an old radio), with no click; Off brings back the tone and reverb from before, and so does turning off "Scenes change the song". Blend at 10 and at 100: the song first, the sounds first
- [ ] Menu › Zen, or the lotus on Home: it goes dark, a lotus of light breathes in and the place opens out of it, then the clock, then the buttons (with the phone's animations off it is simply there). The music pauses and the sounds play, also with the phone locked; a call pauses them; Close gives the music back. Timer 15 min, pause and play: the minutes left are kept

**Wallpapers**
- [ ] Settings › Scenes and moods › Backgrounds › Live, each of the live ones: it moves while music plays and stands still when paused, in the light theme too (the same picture as in the dark one); silk, sky, sea and glass take the album's colours, places keep their own

**Light theme**
- [ ] Settings › Appearance › Light: the background is the dark theme's, brighter, with white titles that read on it also with a very pale cover; headers, cards, dock, mini player, menu and sheets are frosted white with dark words, all in one shade. No white words on white and no dark ones on the background. The phone's clock is dark over a white header and white over the background, the player and album pictures

**Battery saver**
- [ ] Turn on the phone's battery saver with Kairos open: a message says so once, the wallpaper, lyrics scenes and seek bar stand still, the dock and small title bar are plain and readable. Zen still moves. Turn it off: a message, and everything moves again

**Glass**
- [ ] Moods › Mix your own: a tap turns a sound on at 50 and off again, sliding across a tile changes its number, Clear silences all. The same in Zen › Sounds, where what is on comes first
- [ ] An artist with many songs: "Show all" counts well past 20
- [ ] Player › •••: Sound, Music video and Mixes and recommendations open a page inside the menu, a quality picked there gets its tick at once. An online song has a small Download beside the heart; it shows a ring, then a tick
- [ ] Song menu, Sleep timer and any dialog: the page behind is blurred through them; in battery saver they are solid and still readable
- [ ] After Kairos has closed by itself twice within ten minutes it opens with plain backgrounds, and Settings › Templates offers to turn them on again

**Widgets**
- [ ] Add Now playing, Music controls, Lyrics and Vinyl: each loads, and its seek bar moves while a song plays
- [ ] Tap the seek bar: the song jumps there. Shuffle, repeat and the heart work with the app closed
- [ ] Pause, go to another app and back: the widget's time has not moved
- [ ] Add Zen: play starts the sounds with the app closed and pauses the music, the arrow goes to the next place, the picture opens Zen

**Backup**
- [ ] Back up, uninstall, reinstall, restore: favourites, playlists, stats and settings come back
- [ ] Choose a background picture and a GIF, back up, change both, restore with Settings on: both are back
- [ ] Automatic backup to a folder; the folder's list shows it; Restore from the list works

Report anything that fails with a screenshot and the version (Settings › About).
