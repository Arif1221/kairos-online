# Changelog

## Unreleased

## Online 0.9.4.0

- Now Playing: the first page is now exactly one screen tall and the Lyrics card starts at the screen edge, not above the gesture area. The tools dock is pinned to the bottom of any screen; spare room is shared between the seek bar and the buttons (40 %) and the buttons and the dock (60 %). The details line sits just above the gesture bar
- Now Playing: buttons moved to where the thumb is. The heart (and Download for online songs) sit beside the title. The top bar holds only Close, Playing from (or Song | Video) and More. Shuffle and Repeat flank the transport; Circle is the default button look, with a bigger play button and smaller previous / next in every look. The five-tool dock (Lyrics, Queue, Radio, Timer, Share) has larger icons and a milky glass look
- Now Playing: Shuffle now cycles on tap: Smart shuffle (dark button with a dot), normal shuffle, off. The long-press is gone. Track details under the dock are one line of plain centred text; Find video, Smart shuffle on and the speed show as tappable text on a second line only when they apply
- Now Playing: online songs with no real album ("YouTube") no longer show the Album label, a big "YouTube" title or Open album on the cover; only "Playing from ..." stays
- Fix: back gesture in the player. After opening a Settings page and then the player from the mini player, back went to Settings instead of closing the player. The player now registers its back handler each time it opens
- Settings: crowded pages are split into focused cards. Seekbar and player is five cards (Player look, Seekbar, Buttons and layout, Text and effects, Home card); Appearance separates Theme and colour from Background; Audio and playback separates Playback from Hidden songs and your taste
- Menu drawer: the plain theme colour replaces the moving cover backdrop behind it
- Onboarding: the Make it yours step adds Player look presets and, with album colours off, accent colour swatches; steps 2 and 3 have a Back button; the music step says no account is needed; the scan result handles zero songs and "1 song"

- Onboarding and permissions: every step scrolls (Welcome and Scan did not, so content clipped on short screens and big fonts; the record and the count scale to the room), with the button kept inside the safe area. Audio access is asked on its own: notifications are no longer asked here. Skip is real: it leaves setup without firing the system prompt, so the one ask is not spent. A refusal is never a dead end: "Continue without local music" (or "Just stream from ..." on the online build) always leaves, and "Open Android settings" shows after a refusal. The progress dots and "Step 4 of 4" stay visible during the scan. The update dialog waits until onboarding is finished
- Library: if local access is off, the Songs tab says "Local music is off" with "Turn on local access", which asks again; after two refusals (Android stops showing its dialog) it becomes "Open settings". Streaming keeps working. The filter box says "Filter this list" (it only searches the open tab). The tab segments are all 42 dp, and the A-Z scroller is 30 dp wide with 11 sp letters
- Browse: no more cap of 60 albums and 60 artists, and the new-playlist picker no longer stops at 300 songs
- Search (online build): one search, one scroll, with scope pills All, Online and On this phone. All shows every match on this phone first (artists, albums, genres, songs), then the streaming results, each under its own heading
- Sizes and small fixes: the mini player's heart, play and next are all 48 dp (were 42, 46, 42). Close buttons on sheets and tips are 48 dp (were 36), and the Statistics range pills have a 48 dp tap area. Dialogs scroll when their text is long, and fit short screens. The Equalizer's selected bar uses the on-accent colour (it was near-black, invisible on a dark accent). The Home greeting re-reads the hour when you come back to the app
- Now Playing: dynamic scaling for every screen size. The first page always holds the cover, title, seek bar, controls and tools dock without scrolling; scrolling only reveals the track details and the cards below. Nothing is a fixed share of the screen or switches between a few sizes: one scale factor (0.70 to 1.15), worked out smoothly from the screen's height and width, sizes the gaps, title, heart and Download, visualizer, seek bar, transport buttons (all five control looks), Shuffle and Repeat and the dock together, and the cover takes whatever is left (200 to 520 dp). Big system fonts and the navigation bar are allowed for. The maths is `CoverLayout.fit` (ui/player/CoverLayout.kt), shared by the sheet and the page
- Seek bar: colour in. Ahead of the knob the scene is muted (about half its colour, a little darker, eased in so there is no hard edge); the played part is the full-colour scene with a more solid wave and a brighter line. In light mode the scene is no longer mixed 42 % toward white (now 22 %), which is what made the bars look faded and pale regardless of the album. Android 9 can't desaturate, so there the part ahead gets a light grey veil. The strengths are two constants (MUTE_AHEAD, AHEAD_DIM) in SeekThemes.kt
- Onboarding: redesigned and brought up to date. The tour is a headline card and six tiles (synced lyrics, made for you, your look with the Seekbar Collection and fonts, hi-fi sound, listening stats, queue tools; streaming and Spotify import first on the online build) instead of five stacked cards. "Make it yours" adds a font picker (each name in its own typeface) and the Classic or Card player layout, all applied live. The music step is a short checklist of what the permission is for, and if access is refused it shows a card and an "Open Android settings" button (the main button becomes "Try again"). The last items of a step now finish fully visible (they used to stop at about 70 % opacity)
- Now Playing layout (Settings > Player look): Classic (as before) or Card, where the cover is an inset rounded square floating above the page, the buttons sit on the page, and the album is under the title. The cover still glides between the mini player and the full player, and swiping to change song, vinyl mode and video work in both. The card's size is in ui/player/CoverLayout.kt, shared by the sheet and the page so they always agree
- Reactive motion and Visualizer (Phase 3): Settings > Seekbar > Animation has a new Reactive option, and Settings > Player look has a Visualizer (Bars, Mirror, Curve) above the seek bar in the full player. Both follow the real music through a listener on the audio sink (playback/TapAudioSink.kt): it only reads the PCM, never changes it, and it works in Hi-Res and Bit-perfect too because it sits in front of the sink. Nothing is analysed unless one of the two is on screen and playing. Compressed pass-through and offload can't be read, so Reactive keeps the steady pulse and the visualizer stays flat there. The analysis is a 1024-point FFT in 20 pitch bands (playback/SpectrumAnalyzer.kt), shifted back 120 ms to match what is heard
- Fonts (Settings > Player look): Urbanist (as before), Inter, Outfit, Manrope, Rubik and Plus Jakarta. The whole app switches at once. The fonts are bundled, subset to Latin (about 600 KB in all); Hindi, Bengali, Japanese and other scripts keep using the phone's own font. Credits lists them
- Background style (Settings > Appearance): Blur (as before), Gradient (the cover's colours, still), Artwork (the cover, lightly softened, still) and Image (a picture you choose; a copy is kept inside the app and is not part of backups). The still looks don't run the drifting animation, so they use less battery. If the picture is missing the background falls back to Blur
- Colour: four more swatches (Violet, Orange, Green, Cyan) and a Custom picker with hue, saturation and brightness sliders
- Player look (Settings > Player look): the seek bar knob has five shapes (Glow, Ring, Dot, Crystal, Pill), the seek bar height (56 to 110 dp) and the width of the played edge line are adjustable, and the previous / play / next buttons have five looks (Rounded, Circle, Outline, Glyph, Minimal). Six presets (Sakura, Aurora, Night Drive, Forest, Ocean, Space) set the seekbar, motion, knob and buttons in one tap and leave your theme, colours and switches alone. Edge lighting and Frosted glass each have a switch. The defaults are the old look
- Code: the new options live in one `Look` value (data/Look.kt) saved as a single json setting and included in backups; a backup from before this build restores without touching it
- Seek bar: the Seekbar Collection. 18 animated scenes, drawn after the design sheet, each with its own palette: Sakura Flow, Aurora Drift, Starry Horizon, Cosmic Orbit, Minimal Wave+, Mountain Dawn, Riverside, Firefly Grove, Lantern Festival, Coastal Tide, Desert Dunes, Ancient Ruins, Neon Highway, Rainy Window, Winter Snow, Autumn Leaves, Festival Fireworks and Dreamscape. The five older styles are redrawn to match. Each has a glowing outline in its own colour, the played part is a glowing wave and the knob rides its crest. The album's colour only tints the glow a little (ACCENT_MIX in SeekThemes.kt). Classic Bars is still there
- Settings: the Seekbar card names the chosen style and shows its category (Japanese, Arctic, Space...). The Home card in "Match seekbar" mode draws the 13 new scenes too

## Online 0.9.3.7

- Spotify import: pasting a playlist link now reads the whole playlist, not just the first 100 songs. It uses the anonymous token on Spotify's embed page and pages through the web player's playlist query; if any step fails it falls back to the first 100 and says so. Unofficial, and Spotify can change it
- Video: when a song has no video, the cover now shows a "No video for this song" card with Find video (and Retry after a failed lookup). It stays until the song changes, a video turns up, or you switch to Audio (it was a 6 s toast)
- Light theme: the seek bar scenes are easier to see. The sky is darker than the page behind it, hills, pines and branches use a deeper tint, the moon and stars are deeper, the unplayed part is dimmed and the outline is stronger. Dark theme is unchanged
- Seek bar: a little taller in the full player (84 dp, was 72 dp)
- Smoother video: the seek bar scene redraws at about 30 fps while a video plays, and the glow behind a fitted picture reads the video every 8 s (was 2.5 s)
- Diagnostics: the log (tag KairosVideo) now shows download speed, buffer ahead, stalls and dropped frames while video plays

## Online 0.9.3.6

- Smoother video: the player's buffer is capped at 48 MB (it was sized for about 125 MB of video), which means less memory use and fewer garbage-collection pauses during video; playback starts after 1.5 s of data and resumes after a stall at 3.5 s
- Smoother video: asynchronous codec queueing for fewer dropped frames, and decoder fallback so a phone whose first video decoder fails to start tries the next one instead of dropping to audio
- Smoother video: the soft glow behind a fitted picture reads the video every 2.5 s (was 1.2 s) into one reused bitmap, so the UI thread does less work while video plays
- Fix: in the light theme the seek bar looked faded. The waves, the played part, its edge line, the outline and the knob were tuned for a dark sky and nearly vanished on the pale daytime one. They are stronger now (denser waves, a solid played fill with a 2 dp edge, a clearer outline, a knob with a ring and soft shadow, and deeper stars and petals); the dark theme is unchanged
- Fix: the update popup with a long "What's new" list no longer pushes the download progress bar and status out of view; the notes scroll in their own box (up to 320 dp) and the progress stays below them
- Smoother: list covers from YouTube are fetched at the small size (not maxres or a 1080 px square) and decoded at reduced size, which cuts download and memory use while scrolling long lists. Full-size art for the player is unchanged
- Smoother: downloaded covers are kept in a 48 MB disk cache, so Home's shelves and queue covers don't download again on every launch
- Docs: README now covers video, the slow-connection note, seek bar scenes, frosted glass, playlist tools, current build and test commands, and a performance section

## Online 0.9.3.5

- Playback: a streamed song or video that keeps buffering for 5 seconds now shows a "Slow connection" note (or "You're offline" when there is no connection). Songs and videos are watched the same way, the note stays up while it lasts and goes away as soon as playback runs again, and it shows at most once every 30 seconds. A video that is still stuck after 15 seconds takes the usual path: one quiet retry, then back to the sound
- Playback: failure messages read the same for audio and video ("Couldn't play ...: reason · Skipping" / "· Playing audio instead")
- Look: one set of design values for the whole app. Cards, tiles and rows share one hairline outline, one card fill and the same corner radii, Settings and Music folders use the same back header as the other pages, and page margins are 18 dp everywhere
- Home: a new install with no music shows a "No music yet" card with an Open library button; the Continue listening progress no longer overflows on albums longer than 12 songs; Rediscover ends in a round play button
- Library: Play by colour has full-size tap targets and its label on its own line
- Search: tap anywhere on the search box to type, the keyboard has a Search key, and the box has a hairline outline. "No results" and "No genres" are proper cards
- Statistics: an Overview label, share bars under Top songs (like Top artists), and a friendly card instead of a grid of zeros when nothing was played in the period
- Side menu: the page you are on is highlighted, and rows are a little taller
- Playlists, album, artist and genre pages: hairline outlines on playlist tiles, a stronger gradient behind the title on bright covers, the smart shuffle button matches the pills, and empty playlists and genres show a hint
- Settings: switches are visible when off (they were a white thumb on a faint track), option cards show a clear selected state, and cards have the same hairline as the rest of the app
- Onboarding: cards have the hairline outline, Skip has a bigger tap area, and the step dots are announced to screen readers
- Player: the mini player's heart and next buttons are bigger (42 dp)
- Code: shared building blocks (`cardSurface`, `SectionTitle`, `ShareBar`, `EmptyState`, `OnTabReselected`) replace copies in many screens

## Online 0.9.3.4

- Queue: autoplay tops up two songs before the end (no gap), 15 at a time; radio no longer repeats songs already queued or played; shake/reshuffle spreads artists instead of pure random.
- Video: with Video chosen, a song that has no video (or whose check failed) no longer sits on an empty picture. The player goes back to the sound right away, the toggle returns to Audio with Video dimmed, and a small note fades in ("No video for this song" with a Find video button) and fades out after a few seconds. Your Video choice is kept, so the next song with a video plays as video again, and finding or retrying a video for this song brings it back
- Updater: the download shows a smooth progress bar (it glides instead of stepping in 20 blocks) with the percentage and "12.4 of 41.0 MB", a sweeping bar while it installs, and a tidier popup with an icon and bullet points
- Popups have the same hairline outline as cards and buttons, and a button whose label changes (such as "Scan again" to "Scanning…") fades between the two
- Look: the seek bar's borders are quieter in both themes: a hairline pill outline instead of a bright ring, a thinner and softer line along the played wave, and a fainter ring on the knob
- Player: the cards under the controls are redesigned. Each has an icon badge and a small "Show all / Open queue" button, a thin outline that matches the buttons, Up next has dividers, and Song info is a tidy table (and hides "0.0 MB" for streamed songs)
- Player: the lyrics card is animated. When the song reaches the next line the block rolls up (and down if you seek back), the line being sung is big and bold, and the lines after it fade with distance. The card has a soft tint of the album colour
- Look: dark-mode buttons. Round buttons, pills and the Segmented track sit one step above the card (they used to melt into it), the selected pill, the dock's active button and the player's big buttons use a soft stone instead of near-white glare, and the equalizer and sleep timer buttons follow the theme
- Look: dark mode matches the light one across the app. The living background brings a bright cover down to a deep, rich tone (no neon) the way light mode lifts a dark one to a pastel, the cover colour boost and the colour glows are a little gentler, the veil a little lighter, and the dark greys carry the same slight warmth as the light theme
- Look: dark-mode seek bars match the light ones: a dark, muted tint of the cover's colour blended into the dark surface, softer waves and a soft light line on the played part (no more saturated dark blocks)
- Playlists: the playlist menu has Sort by (title, artist, album, newest, oldest, reverse, shuffle order), Duplicate playlist and Remove duplicate songs (shown when there are any). Sorting and removing duplicates can be undone
- Backup: playlist covers you set are saved in the backup and come back on restore. Backups are now version 2 (older backups still restore; a backup from a newer Kairos is refused with a clear message instead of half-restoring)
- Look: seek bars follow the theme. Light mode gets a bright daytime sky (a light, clear tint of the cover's colour, paler at the horizon, waves that differ in lightness as well as hue, and a deeper line on the played part); dark mode keeps the night sky
- Look: the seek bar scenes are lighter and quieter. The sky is a soft tint of the cover's colour (less saturated, less dark) blended towards the page colour, so the bar sits in the app instead of being a dark coloured block
- Fix: build error on newer Compose (`BlurEffect.radiusX` is private); the glass blur tracks its own radius
- Look: calmer colours. Seek bar scenes (aurora bands, the planet and its ring, wave layers) now stay close to the cover's colour instead of fanning out into a rainbow. The album colour favours the most vivid family over a larger dull one, and the second background glow only appears when that hue really shows on the cover
- Smoother: opening and minimising the player no longer measures the mini player's row again on every frame, and its progress line stops redrawing once the player is open
- Smoother: the side menu and the song menus (including the player's three dots) rebuild only when something they show changes, not on every play/pause, queue change or download tick, and covers in them show on the first frame
- Look: the background glow is back to two colours (top and bottom corners), a calmer page and a little less to draw
- Fix: a quick double tap no longer opens a page twice or goes back two pages (a short pause after each page change, so deliberate quick taps still work), runs a menu action twice, or closes a sheet twice
- Smoother: tapping the dock's play button or the mini player again while the player is already opening no longer restarts the opening spring

## Online 0.9.3.0
- Look: frosted glass. The dock, the mini player and the small title bar now blur the page under them, and the header panel is see-through. Their tint follows the album: lavender glass over a purple cover, more opaque where text needs it (real blur needs Android 12+; older versions get a plain, more opaque bar)
- Look: in light mode a dark cover now gives a bright pastel background instead of muddy grey, with the same readable text
- Look: the mini player floats a little higher, with a soft light on top and a fine edge
- Look: the side menu is built like the pages (living background, rounded header panel, same cards)
- Player: the ⋯ button at the top is a three-dot icon now (it was the menu icon); the queue's options button too
- Smoother: opening the player no longer hitches, the hidden title bar no longer costs a layer per frame, and the lyrics preview on the player page only redraws when the line changes
- Look: the seek bar is now an animated scene, tinted by the album: Minimal Wave+ (a fluid wave that pulses with the beat), Sakura Flow (petals on waves), Starry Horizon (parallax stars and shooting stars), Aurora Drift and Cosmic Orbit (a ringed planet, dust and a comet). The played part is a glowing wave with a knob riding its crest; drag to scrub as before. The old bars are still there as Classic Bars
- Look: the big card at the top of Home is alive too. It follows the time of day (petals in the morning, waves in the afternoon, a ringed planet in the evening, stars at night), or matches your seek bar, and takes the album's colour. It pauses while you scroll or while the player covers it
- Look: livelier, truer background colours. The glows now come from the cover's three most vivid, different hues (the old version averaged two halves, which turned colourful covers brown), and with no cover the page is tinted with your accent colour instead of plain grey
- Settings: a Seekbar card with a live preview, a style picker, an Animation setting (Still, Calm, Normal, Lively) and a choice for the Home card. The page is grouped into Appearance, Music, Library and data, and About. Backups keep the new settings

## Online 0.9.2.2
- Fix: lyrics subtitles over a video froze on one line; they now follow the song
- Video: when no video is found for a song, "Pick a video" on the no-video dialog searches YouTube right in the player and remembers your choice for that song
- Video: the soft blurred backdrop behind a fitted video now grabs its frames the supported way (the old way may have returned nothing); it is skipped in Fill mode, where it can't be seen
- Smoother: the living background redraws about 30 times a second instead of at the screen's rate, its colour boost is computed once per song, and it is cached as one picture, to cut GPU work while lists and the player page scroll
- Smoother: the living background holds still while you scroll, and carries on a moment after you stop

## Online 0.9.2.1
- Fix: the fit/fill and lyrics-subtitle buttons on a video did nothing when tapped (the cover's swipe layer sat on top of them); they work now, and subtitles no longer slide under the download and heart buttons
- Video: when no video is found for a song, a "Find video" chip on the player offers to search again or search by hand
- Player menu (the three dots): a Quality entry for audio and video quality, same settings as Settings > Streaming
- Fix: Backup and restore left out online songs' details, so on a new phone or after reinstalling their favourites, playlists and history did not come back; they do now. Backups also keep the background glow, video quality, subtitles and mini-player lyrics settings
- Look: a slightly heavier default veil over the background (your own Background glow setting is unchanged), and soft colour glows from the cover drift behind the player
- Video: more songs find their video (a looser second search pass; covers, live takes and remixes are still ignored). Video has a dot on the switch when one is ready, and "Find music video" is in the player and mini-player menus
- Video: your Song / Video choice is kept when you leave the app and come back, and a video that fails gets one quiet retry with a fresh address before falling back to the song's sound
- Video: minimising the player or leaving the app no longer swaps the video back to the song's sound after a few seconds (that paused and rebuffered the song); the picture just stops drawing and comes back when you return
- Video: "Retry video search" on the no-video dialog searches again (a "no video" answer was remembered for a day), and Retry after a network error now really retries
- Settings > Background glow: a slider for how much of the cover's colour shows through the background
- Video quality: Auto, 360p, 480p, 720p or 1080p in Settings > Streaming (Auto keeps the old behaviour; data saver on mobile data still caps at 360p). Downloaded videos are unaffected
- Lyrics as subtitles over videos with synced lyrics, with an on/off button on the video and in Settings
- Mini player: the current synced lyric line replaces the artist name while the song plays (can be turned off in Settings)
- Mini player: a heart button for favourites, and a taller player (76 dp) with a bigger cover (60 dp)
- Look: a thinner veil over the living background so the cover's colour blooms through (edges stay darker for readability)

## Online 0.9.2.0
- Video: a Song | Video switch at the top of the player for online songs, like YouTube Music. Video fits the cover whole (double-tap to fill it); it starts at the same second and goes back to the song's sound when you close the player, leave the app or swap song
- Fix: a stream address that stopped working (the phone changed from Wi-Fi to mobile data, say) made the song skip; it now gets one retry with a fresh address first
- Fix: swapping a song's stream no longer counts as a second play in Stats
- Fix: a lookup that timed out or was cancelled kept retrying in the background

## Online 0.9.1.8
- Fix: a crash during the back gesture on Android 16+ ("This input is not added to any dispatcher")

## Online 0.9.1.7
- Import from Spotify: paste a public playlist or album link (no login); songs are matched on this phone first, then on YouTube Music
- Library's Songs and Artists include songs downloaded in the app, alongside the files on this phone
- Download buttons in the queue too
- New playlist: the song search finds YouTube Music songs too, under your own
- Fix: saving the queue as a playlist left out online songs

## Online 0.9.1.6
- Home-screen widget: the song's cover blurred behind it, with play, previous and next
- See all on every Home shelf; Refresh moved to the top of Home
- Download buttons on Quick picks and on song cards
- Sharper covers on the player (YouTube thumbnails at their largest, without black bars)
- Artist pages load faster and never hang: they show what they found, or a Try again
- Smaller side menu, with a Light / Dark / Auto switch
- Save the queue as a playlist from a button on the queue screen
- A light tap feel on buttons, and a short message for play next, favourites and new playlists
- Living background: more of the cover's colour in dark and pure-black themes
- Songs saved to the phone now show up in Library a few seconds later

## Online 0.9.1.5
- Like artists, albums and playlists; find them under Library > Artists and Albums
- Liked artists lead Home's "Your artists"
- Fix: Library's Shuffle button was drawn over the Favourites tile

## Online 0.9.1.4
- One Home for streaming and your phone: Quick picks, Jump back in, downloads, your mixes and online shelves together
- Same dock as offline Kairos: Home, Library, Now playing, Stats, Search
- Library: Favourites, Playlists, Downloads and Recently played tiles
- Search: one box for YouTube Music and this phone, with filter chips
- Artist names in the player and song menu open the artist's online page
- In-app updates: a popup shows what's new and installs the update in place
- Tips that explain each screen, and Show tips again in Settings
- Settings > Credits lists every project Kairos Online is built with

## Online 0.9.1.3
- Save to phone: online songs, albums and playlists as M4A files in Music/Kairos, tagged with title, artist and cover
- Download buttons on every online song row and in the player, with progress
- Settings > Downloads & storage: choose what the Download button does, and how much room recently streamed songs may take (256 MB to 4 GB)

## Online 0.9.1.2
- Download online songs (hold a song, then Download) and whole albums, playlists and artists (Download all); downloads play offline and are never evicted
- Downloads page (menu and Explore), with storage and Remove all in Settings > Streaming
- "Made by" card in Settings and on the welcome screen
- Welcome screens updated for streaming

## Online 0.9.1.1
- Everything from offline Kairos 0.9.1: living album-art background, new menus, lyrics download and share cards, vinyl player, queue dragging, smarter shuffle and radio, new welcome screens and icon
- New Explore: Quick picks from mixes of what you play, Jump back in, your artists, playlists, new releases, charts and mood pages; opens instantly from the last visit
- New online search: suggestions, Songs / Videos / Artists / Albums & playlists, more results as you scroll, better ranked songs with tidy titles
- Album, playlist and artist pages for online results; save any of them as a playlist
- Online radio and autoplay from YouTube mixes
- Settings > Streaming > Online check shows what works on your network
- Sharing an online song shares its link

## Online 0.7.6.2
- Kairos Online moved to its own repository, Arif1221/kairos-online
- Update check and all links now point to the new repository

Entries below are the offline app's history, merged in from Arif1221/kairos.

## 0.7.6
- New app icon, with a themed icon on Android 13+
- Releases signed with a private key; a Play Store bundle (.aab) with every release
- Privacy policy, contributing guide and security policy

## 0.7.5
- Bigger cards on Home and a richer Continue card

## 0.7.4
- The fade behind the mini player follows it and fades as the player opens

## 0.7.3
- Fixed a crash when leaving the queue
- One shared background behind all pages, for smoother transitions
- If the app crashes, the next launch offers a report you can copy

## 0.7.2
- New Home: greeting, quick picks, Jump back in, your mixes, fresh albums
- New seek bar animation; lyrics fill moves smoothly; bigger current lyric line
- Favourites pinned in Playlists; favourite button in the accent colour

## 0.7.0
- One connected player: swipe the mini player up into the full player and back
- Lyrics and queue open inside the player, with the cover moving between them
- Sleep timer, sort and equalizer are bottom sheets

## 0.6.x
- Welcome screen, queue options and swipes, live stats, genres, multi-artist songs, auto playlists, line-by-line karaoke lyrics

## Video startup prefetch
- Added a separate 128 MiB LRU video cache so video startup ranges never evict streamed audio.
- When Video is enabled, Kairos resolves the video URL and prefetches the first 768 KiB while audio continues, then switches to the prepared stream. If prefetch fails, playback falls back to normal streaming.
- The next queued online song gets metadata/stream URL preparation only; no next-track video bytes are downloaded.
- Stream cache usage now includes the separate video cache, and Clear Cache clears both streamed audio and video cache entries (downloaded files remain untouched).

### Video availability fallback
- Songs with no suitable matching video stay in audio-only playback without interrupting the queue.
- Temporary video-search failures are represented separately from confirmed no-match results, so they are not cached as negative matches.
- The Video preference is retained across tracks: unavailable tracks play audio, and video can resume automatically on the next track with a valid match.


### Ambient video mode
- Added a soft, video-colour ambient glow behind the playing video in the Now Playing cover.
- Samples a 32×32 thumbnail about every 1.2 seconds and uses Palette to find dominant colours; animated gradients transition smoothly between scenes.
- Keeps processing off the video frame path and pauses sampling when video playback is paused or inactive.

### Download choices and offline video
- The Download button now offers Audio + video, Audio only, and Save audio to phone (M4A).
- Audio + video stores the song audio plus the matched video's picture and matching audio in persistent app storage, allowing the video player to use those cached streams offline.
- Added a per-dialog “Remember my choice” checkbox and Settings > Downloads & storage controls for the remembered default.
- Video downloads live outside the evictable stream cache; Clear Cache does not remove explicit downloads. Removing a download removes its video companion too.
- If a song has no suitable video, Audio + video still completes the audio download and reports that the video was unavailable.

## v18 – video framing, queue identity, and live video blur
- Replaced the sampled-palette radial Ambient Mode with a low-resolution live video-frame blur behind the video surface.
- Kept Fill/Fit sizing explicit and clipped oversized video content to the cover; raised the framing control above the video layer.
- Queue rows now resolve streamed-only songs from the ViewModel's session cache before falling back to an unavailable-track label.
