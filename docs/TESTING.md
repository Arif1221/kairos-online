# Testing Kairos Music

## Automated (runs on every push, in CI)

`./gradlew testOnlineDebugUnitTest` runs on the JVM. No emulator is needed: Robolectric provides Android, and the Compose UI tests run on it too.

| Flow | Test | What it checks |
|---|---|---|
| Add to playlist | `PlaylistOpsTest` | Ticks (all, some, none), what Save adds and removes, never a duplicate |
| Add to playlist | `PlaylistFlowTest` | The same against the real database: pick twice, untick, select-and-remove, Undo |
| Add to playlist (UI) | `PickRowUiTest` | A picker row on screen: name, count, ticks on tap, "has some of these" |
| Backup and restore | `BackupFlowTest` | Back up one phone, restore onto another with different song ids: favourites, playlists, plays land on the right songs; a non-backup is refused |
| Download | `DownloadPlanTest` | File size from the URL, pieces that cover the file exactly once, quality never below the setting |
| Play (queue) | `QueueOpsTest` | Removing several queue rows, stable keys |

Playback itself (the media service, ExoPlayer, the notification) is not covered: it needs a real device or an emulator.

## On the phone, before each release

Tick these on a real phone. Each was added recently, and code checks alone don't prove it works on a phone.

**Library and playlists**
- [ ] Hold a song › Add to playlist: the picker shows ticks for playlists that already have it; Save adds; Undo works
- [ ] Hold a song › Select songs: tick several, use Play, Add to…, Like, Remove (in a playlist)
- [ ] Playlist with 12+ songs: Find in playlist filters; removing while filtered removes the right song
- [ ] Playlists page: Pin to top, change the order, find by name
- [ ] Library › Music folders › Add a folder: pick a folder copied over USB; its songs appear

**Online**
- [ ] Download 3–5 songs: noticeably faster than 0.9.4.14; the progress bar moves smoothly
- [ ] Settings › Online › Download quality: Data saver vs High give different file sizes
- [ ] Save to phone: the song shows under Downloads › Saved to phone
- [ ] Import a Spotify playlist of 100+ songs: all come in, or the reason shows in brackets
- [ ] Check for updates (Settings main page) reports the state

**Look**
- [ ] Each template (Kairos, Meadow, Midnight): Home, a playlist, the player, the side menu, a pop-up
- [ ] Blur background in dark mode looks like the lyrics share card
- [ ] Share a lyric card: soft blur, no panel
- [ ] Fresh install (or clear data): onboarding, pick a template, scan
- [ ] Launcher icon is the record; Android 13+ themed icon

**Backup**
- [ ] Back up, uninstall, reinstall, restore: favourites, playlists, stats and settings come back
- [ ] Automatic backup to a folder; the folder's list shows it; Restore from the list works

Report anything that fails with a screenshot and the version (Settings › About).
