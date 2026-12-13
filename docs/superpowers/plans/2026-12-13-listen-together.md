# Listen Together Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A host shares an invite; guests anywhere follow the host's song, play/pause and seeks through an encrypted ntfy.sh relay.

**Architecture:** Pure logic (invite, AES-GCM, snapshot JSON, sync decisions, send throttle) in one file under `online/`, unit-tested on the JVM. A small HTTP relay client on `HttpURLConnection` (the style `Scrobbler` uses; OkHttp is online-flavor only). An app-wide `ListenTogether` session in `AppContainer` next to `SleepTimer`, driving `PlayerConnection`; `MainViewModel` only exposes it to the player menu and a chip.

**Tech Stack:** Kotlin, coroutines/Flow, Media3 `MediaController` via `PlayerConnection`, `javax.crypto`, `org.json`, JUnit 4 (+ real `org.json` in tests), Compose.

**Spec:** `docs/superpowers/specs/2026-12-13-listen-together-design.md`

## Global Constraints

- Relay: `https://ntfy.sh`. Topic = `kairos-` + room. Publish `POST https://ntfy.sh/<topic>`; subscribe `GET https://ntfy.sh/<topic>/json?since=latest`.
- Room: 128-bit `SecureRandom`, base64url no padding. Key: 256-bit `SecureRandom`, base64url no padding.
- Invite text: `Listen with me on Kairos Music: kairos-together:<room>.<key>`.
- Body: AES-256-GCM, fresh 12-byte nonce, `base64(nonce || ciphertext)`. Undecryptable bodies dropped silently.
- Snapshot JSON: `{"v":1,"seq":…,"at":…,"playing":…,"pos":…,"song":{"id","t","a","d","al","art"}|null,"end":true?}` (`end` only on the host's last message). Must stay under 4,096 bytes.
- Host sends on song change, play/pause, seek, and every 2 min while playing; at most one send per 2 s, trailing edge wins.
- Guest: seek when off by more than 1,500 ms; ignore `seq` ≤ last seen; reconnect backoff 2 s, 5 s, 15 s, then every 30 s; "Host seems to be away" after 6 min without a message while host was playing.
- HTTP 429 on publish: host notice `Listen together paused: the free relay's daily limit was reached. Try on Wi-Fi or tomorrow.` and the session ends. The relay refuses further sends, so guests can't be told: they see `Host seems to be away` via the 6-min rule (the spec's "guests get Session ended" isn't possible here).
- Only taps in Kairos's own UI make a guest leave (notice `Stopped listening together`). System pauses never do.
- No new dependencies. No commits unless the owner asks (they commit and release themselves).
- Unit tests: `./gradlew testOnlineDebugUnitTest` from the repo root.

## Review Focus

- Invite pasted with surrounding chat text, line breaks or a trailing period → still parses; random text → "That isn't a Listen together invite".
- Guest joins while the host is paused, or before the host has sent anything → no crash, waits; plays when the first snapshot arrives.
- Host scrubs the seek bar for several seconds → one or two sends, not dozens (throttle test).
- Host plays a local file, then an online song → guest pauses with the message, then resumes following.
- Relay replays an old cached message after reconnect → ignored by `seq`, no jump backwards.

---

### Task 1: Invite and encryption

**Files:**
- Create: `app/src/main/java/com/skarif/kairos/online/Together.kt`
- Test: `app/src/test/java/com/skarif/kairos/online/TogetherTest.kt`

**Interfaces:**
- Produces: `data class TogetherInvite(val room: String, val key: ByteArray)` with `val topic: String` (`"kairos-$room"`), `fun text(): String`, `fun seal(plain: String): String`, `fun open(body: String): String?`; `companion fun create(): TogetherInvite`, `companion fun parse(text: String): TogetherInvite?`.

- [ ] **Step 1: Write failing tests** `inviteRoundTrips` (`parse(create().text())` has equal room and key bytes), `parseFindsInviteInsideChatText` (`"hey!\nListen with me on Kairos Music: kairos-together:<room>.<key>.\nsee you"` parses), `parseRejectsJunk` (`null` for `"hello"`, `"kairos-together:abc"`, wrong key length), `sealOpenRoundTrips`, `sealUsesFreshNonce` (two seals of the same text differ), `openWithWrongKeyIsNull`, `openGarbageIsNull`.
- [ ] **Step 2: Run** `./gradlew testOnlineDebugUnitTest --tests "*TogetherTest*"` → FAIL (unresolved reference).
- [ ] **Step 3: Implement** per Global Constraints. `parse` uses regex `kairos-together:([A-Za-z0-9_-]{22})\.([A-Za-z0-9_-]{43})`; key must decode to 32 bytes. `java.util.Base64.getUrlEncoder().withoutPadding()` for room/key, plain `Base64` for bodies. `open` catches all exceptions → `null`.
- [ ] **Step 4: Run** the same command → PASS.

### Task 2: Snapshot and sync decisions

**Files:**
- Modify: `app/src/main/java/com/skarif/kairos/online/Together.kt`
- Modify: `app/src/main/java/com/skarif/kairos/online/OnlineMusic.kt` (add `onlineSong`), `app/src/main/java/com/skarif/kairos/data/Backup.kt` (use it)
- Test: `TogetherTest.kt`, existing `BackupFlowTest` must stay green

**Interfaces:**
- Produces:
  - `fun onlineSong(videoId: String, title: String, artist: String, durationMs: Long, album: String, artUrl: String?): SongEntity` in `OnlineMusic.kt`, the exact row `Backup.kt` builds today (Backup switches to calling it).
  - `data class Snapshot(val seq: Long, val at: Long, val playing: Boolean, val pos: Long, val song: SongEntity?, val end: Boolean = false)` with `fun json(): String` and `companion fun parse(json: String): Snapshot?` (`null` for `v != 1` or bad JSON; `song` written only when `isOnline`, else `null`).
  - `fun expectedPosition(s: Snapshot, nowMs: Long): Long` (`pos + (now - at)` when playing, else `pos`; never negative).
  - `sealed interface GuestStep { data class Load(val song: SongEntity, val posMs: Long, val play: Boolean); data class Seek(val posMs: Long); data object Play; data object Pause; data object HostLocal; data object Ended; data object None }`
  - `fun guestStep(s: Snapshot, localSongId: Long?, localPosMs: Long, localPlaying: Boolean, nowMs: Long): GuestStep` (end → `Ended`; null song → `HostLocal`; different id → `Load`; off by > 1,500 ms → `Seek`; else play/pause mismatch → `Play`/`Pause`; else `None`).
  - `class SendGate(val minGapMs: Long = 2_000)` with `fun offer(nowMs: Long): Long` returning the delay to wait before sending (0 = now); a later offer inside the gap replaces the pending one.

- [ ] **Step 1: Write failing tests** `snapshotJsonRoundTrips` (with and without song), `snapshotOfLocalSongHasNullSong`, `snapshotUnder4k` (200-char title/artist/album/art URL → `json()` sealed is < 4,096 bytes), `parseRejectsOtherVersion`, `expectedPositionAdvancesOnlyWhenPlaying`, `guestStepLoadsNewSong`, `guestStepSeeksPastThreshold` (1,501 ms off → Seek, 1,499 → None), `guestStepMatchesPlayPause`, `guestStepHostLocal`, `guestStepEnded`, `sendGateCollapsesScrubbing` (offers at 0, 100, …, 3,000 ms → sends no more than 2 over the run).
- [ ] **Step 2: Run** `--tests "*TogetherTest*"` → FAIL.
- [ ] **Step 3: Implement** the above. Snapshot keys exactly as Global Constraints.
- [ ] **Step 4: Run** `./gradlew testOnlineDebugUnitTest` → all PASS (BackupFlowTest included).

### Task 3: Relay client

**Files:**
- Create: `app/src/main/java/com/skarif/kairos/online/NtfyRelay.kt`
- Test: `TogetherTest.kt`

**Interfaces:**
- Produces: `class NtfyRelay(private val userAgent: String, private val base: String = "https://ntfy.sh")` with
  - `enum class Sent { OK, LIMITED, FAILED }`
  - `suspend fun publish(topic: String, body: String): Sent` (IO dispatcher; 2xx → OK, 429 → LIMITED, else/exception → FAILED; 10 s timeouts)
  - `fun subscribe(topic: String): Flow<String>` emitting each message body; completes or throws when the stream drops (caller reconnects); read timeout 90 s (ntfy sends keepalives every ~45 s)
  - `internal fun messageOf(line: String): String?` (body when `event == "message"`, else `null`; `keepalive`/`open` lines → `null`)
  - `internal fun sentOf(code: Int): Sent`

- [ ] **Step 1: Write failing tests** `messageOfReadsMessageEvents`, `messageOfSkipsKeepalive`, `messageOfSkipsJunk`, `sentOfMapsStatus` (200 OK, 429 LIMITED, 500 FAILED).
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** with `HttpURLConnection`, `User-Agent` header from the constructor, `bufferedReader().lineSequence()` inside `flow { }.flowOn(Dispatchers.IO)`.
- [ ] **Step 4: Run** → PASS.

### Task 4: Player hooks for "guest tapped a control"

**Files:**
- Modify: `app/src/main/java/com/skarif/kairos/playback/PlayerConnection.kt`

**Interfaces:**
- Produces: `var onUserControl: (() -> Unit)?` and `fun <T> remote(block: () -> T): T` (runs `block` with the hook muted). `val seeks: SharedFlow<Unit>` emitted from `onPositionDiscontinuity` when reason is `Player.DISCONTINUITY_REASON_SEEK`.

- [ ] **Step 1:** Call `onUserControl` (unless muted) at the start of `play`, `toggle`, `pause`, `next`, `previous`, `previousTrack`, `seekTo`, `playQueueItem`. MediaSession/notification/headset commands don't pass through these, so system pauses never trigger it (spec rule).
- [ ] **Step 2:** Add the `seeks` flow in the existing `Player.Listener`.
- [ ] **Step 3: Run** `./gradlew testOnlineDebugUnitTest` → PASS (no behaviour change for callers).

### Task 5: The session

**Files:**
- Create: `app/src/main/java/com/skarif/kairos/online/ListenTogether.kt`
- Modify: `app/src/main/java/com/skarif/kairos/PlayerApp.kt` (`val together = ListenTogether(player, db, NtfyRelay(userAgent), scope)` after `sleep`)

**Interfaces:**
- Consumes: Tasks 1–4.
- Produces: `class ListenTogether` with
  - `sealed interface Mode { data object Off; data class Hosting(val invite: TogetherInvite); data class Following(val title: String?, val status: Status) }`, `enum class Status { CONNECTING, LIVE, RECONNECTING, AWAY, HOST_LOCAL, CANT_PLAY }`
  - `val mode: StateFlow<Mode>`, `val notices: SharedFlow<String>`
  - `fun host(): TogetherInvite`, `fun join(text: String): Boolean` (false if `parse` fails), `fun stop()`

- [ ] **Step 1: Host.** Combine `player.state` (song id, `isPlaying`) changes and `player.seeks` into sends through `SendGate`; plus a 2-min ticker while playing. Each send builds a `Snapshot` (`seq` = increasing counter, `at = System.currentTimeMillis()`, `pos = player.livePositionMs()`, song from `db.songs().observe(id).first()`). `LIMITED` → notice from Global Constraints, `stop()`. `stop()` while hosting publishes `Snapshot(end = true)` once.
- [ ] **Step 2: Guest.** Loop: `relay.subscribe(topic)` → `open` → `Snapshot.parse` → drop if `seq` ≤ last → `guestStep` → apply inside `player.remote { }`. `Load`: upsert the song like the existing online-play path, `play(listOf(song), 0)`, then seek to `expectedPosition` once ready (re-run `guestStep` on the next state change). `HostLocal` → pause, status HOST_LOCAL, notice `Host is playing a song from their phone`. `Ended` → notice `Session ended`, `stop()`. Playback error while following → pause, status CANT_PLAY, notice `Can't play this one here`. On drop: status RECONNECTING, backoff per Global Constraints. 6-min silence after a playing snapshot → status AWAY, notice `Host seems to be away`.
- [ ] **Step 3: Leave rule.** While following set `player.onUserControl = { stop(); notice("Stopped listening together") }`; clear it in `stop()`. Starting `host()` or `join()` stops any current session first.
- [ ] **Step 4: Run** `./gradlew testOnlineDebugUnitTest` and `./gradlew assembleOnlineDebug` → PASS / BUILD SUCCESSFUL.

### Task 6: Player menu, join dialog, chip

**Files:**
- Modify: `app/src/main/java/com/skarif/kairos/ui/MainViewModel.kt` (expose `together.mode`; forward `together.notices` to `notify`; `fun hostTogether(): String` returns invite text; `fun joinTogether(text: String): Boolean`; `fun stopTogether()`)
- Modify: `app/src/main/java/com/skarif/kairos/ui/screens/NowPlayingExtras.kt` (`PlayerMenu`)
- Modify: `app/src/main/java/com/skarif/kairos/ui/screens/NowPlayingScreen.kt` (chip)

- [ ] **Step 1: Menu.** In `PlayerMenu`'s `extra`, after "Start song radio", add `SheetAction("Listen together", <closest existing Ic>, submenu = …)`: when Off → "Start" (calls `hostTogether()`, opens `ACTION_SEND` text like the share action at `NowPlayingExtras.kt:105`) and "Join" (`keepOpen = true`, opens the join dialog); when Hosting → "Share invite again" and "Stop"; when Following → "Leave". Only shown when `vm.onlineName != null`.
- [ ] **Step 2: Join dialog** in the style of the other dialogs in that file: one text field pre-filled from the clipboard when `TogetherInvite.parse` accepts it, Join button; on `false` show `That isn't a Listen together invite`.
- [ ] **Step 3: Chip** on the player using the house glass components: Hosting → "Listening together · Stop"; Following → "Following · Leave" plus status text (`Connecting…`, `Reconnecting…`, `Host seems to be away`, `Host is playing a song from their phone`, `Can't play this one here`).
- [ ] **Step 4: Run** `./gradlew assembleOnlineDebug` → BUILD SUCCESSFUL; install the QA build (`.qa`, side by side, never the release app).

### Task 7: Docs and device checklist

**Files:**
- Modify: `PRIVACY.md` (ntfy.sh entry in the third-party list: contacted only while a Listen together session is on; sees encrypted messages it can't read, IP addresses and timing; topic name is random)
- Modify: `README.md` (one Features line; note the free relay's daily limit)
- Modify: `docs/TESTING.md` (Automated table row `Listen together | TogetherTest | invite, encryption, snapshots, sync decisions, send throttle`; On-the-phone items from the spec's device test list)

- [ ] **Step 1:** Write the three edits.
- [ ] **Step 2: Device test (owner):** two phones, one on mobile data: join mid-song, pause, seek, skip, host local file, host stops, guest leaves by tapping a control, phone call on the guest doesn't leave, airplane mode on/off on the guest.
