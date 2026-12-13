# Listen together: design

Date: 2026-12-13. Status: approved decisions folded in (2026-12-13).

## Intent

Two or more friends in **different places** listen to the same song at the same time on Kairos Music. One person
(the host) picks and controls what plays; the others (guests) follow along. It must keep the app's promise: no account,
no Kairos server, no tracking.

## Goals

- The host shares an invite from the player; a friend opens it in Kairos and starts hearing the same song at roughly the
  same spot (within a few seconds).
- The guest follows the host's song changes, pause/play and seeks.
- The relay in the middle can't read what anyone is listening to (end-to-end encrypted).
- Works on mobile data and Wi-Fi, no sign-in.

## Non-goals (for now)

- Guests adding songs, voting, chat, reactions, a list of who is listening.
- Sharing the host's **local files** (the guest doesn't have them; we never upload audio).
- Same-room / same-Wi-Fi mode, sample-accurate sync.
- Running our own relay (possible later: only the relay address changes).

## Anti-goals (a failure even if it "works")

- Anything that needs an account, a Kairos server, or sends readable listening data to a third party.
- Spamming the relay: the free relay allows ~250 messages a day per sender; going over it, or working around rate
  limits, breaks its terms.

## Constraints found

- **Relay: ntfy.sh, free and anonymous.** Publish = HTTP POST to `https://ntfy.sh/<topic>`; subscribe = streaming GET
  `https://ntfy.sh/<topic>/json` (OkHttp, already a dependency). Limits (docs, re-check before building): 4,096-byte
  messages, ~250 messages/day per sender IP, burst 60 then 1 per 5 s, cached messages kept ~12 h, best-effort delivery
  (may be late, duplicated, out of order or lost). Topic names are public: the name works as the password.
- **Songs travel as YouTube ids.** An online song's `fileName` is its YouTube id and `onlineId(videoId)` gives the same
  row id on every phone; `Backup.kt` already rebuilds a `SongEntity` from `[videoId, title, artist, durationMs, album,
  artUrl]`. Reuse that shape.
- **Player control** is `PlayerConnection` (`play(songs, index)`, `seekTo`, `pause`, `toggle`, `state` flow,
  `livePositionMs()`, `livePlaying()`).
- The app handles no incoming links today (manifest has only the launcher intent filter).
- `PRIVACY.md` lists every third party; ntfy.sh must be added.

## Approaches considered

1. **Free public relay (ntfy.sh) with end-to-end encryption.** Chosen by the project owner. No server to run or pay for, uses
   existing OkHttp; relay sees only ciphertext and IP addresses. Depends on a third party's free service.
2. Own relay on a free tier (e.g. Cloudflare Workers). Full control, but introduces a "Kairos server" to maintain and
   breaks the README promise. Kept as the fallback; swapping is a URL change.
3. Direct phone-to-phone (WebRTC). Still needs a signaling server, adds a large library, unreliable on mobile NATs
   without a paid TURN relay. Rejected.

## Design

### What people see (proposed)

- **Host:** player overflow menu → **Listen together** → **Start**. Android's share sheet opens with an invite text,
  e.g. `Listen with me on Kairos Music: kairos-together:<room>.<key>`. A small chip on the player shows
  "Listening together" with **Stop**.
- **Guest:** player overflow menu → **Listen together** → **Join**, a field pre-filled from the clipboard when it holds an
  invite, **Join**. The guest's queue is replaced with the host's song and playback jumps to the host's spot. The chip
  shows "Following <host song>" with **Leave**.
- Invite is pasted, not tapped: messaging apps don't make `kairos-together:` clickable and there is no web domain to
  host an https link. (A tappable link is a later add-on.)
- **Guest controls:** stay usable; if the guest plays, pauses, seeks or skips themselves, they leave the session with a
  short "Stopped listening together" message. Simplest rule, no locked UI. *(Builder's call:)* only taps in Kairos's
  own UI count (commands sent through `PlayerConnection` while following). System pauses (phone call, headphones
  unplugged, Bluetooth/lock-screen buttons) don't leave; the next snapshot or resume re-syncs.
- **Host's song won't play for the guest** (region-blocked, age-gated, stream error): *(builder's call)* guest pauses,
  shows "Can't play this one here", stays in the session and picks up the host's next song.
- Host plays a **local file** or something with no YouTube id: guests pause and see "Host is playing a song from their
  phone".
- Host stops: guests get "Session ended" and keep whatever is loaded, paused.

### Room and encryption

- Invite carries `room` (random 128-bit, base64url, used as the ntfy topic, prefixed `kairos-`) and `key` (random
  256-bit). Generated with `SecureRandom`.
- Every message body is AES-256-GCM with a fresh 12-byte nonce, `nonce || ciphertext`, base64. `javax.crypto`, no new
  dependency. Decrypt failures are dropped silently (that is also what wrong keys and foreign posts look like).

### Messages (host → guests only; guests never publish)

One JSON state snapshot, so any single message is enough to catch up:

```json
{"v":1,"seq":42,"at":1765600000123,"playing":true,"pos":83400,
 "song":{"id":"dQw4w9WgXcQ","t":"Title","a":"Artist","d":212000,"al":"Album","art":"https://..."}}
```

- `at` = host wall clock (ms) when `pos` was read; `song` is `null` for a local file.
- Sent when the song changes, on play/pause, on a seek, and every **2 min while playing** as a heartbeat. That is a few
  messages per song: roughly 30–60 per hour, so a few hours a day fit in the 250 limit. Burst-collapse: at most one
  send per 2 s (trailing edge wins), so scrubbing doesn't burn the budget.
- **Relay limit hit** (HTTP 429, decided by the owner): the host sees "Listen together paused: the free relay's daily
  limit was reached. Try on Wi-Fi or tomorrow." and the session ends cleanly; guests get "Session ended". Accepted:
  a host gets a few hours a day, less on carrier networks where many phones share one address.
- Guests ignore any `seq` lower than the last one seen (out-of-order / duplicates).

### Guest sync

- On join: subscribe with `?since=latest` to get the last cached snapshot at once, then keep streaming.
- Expected position = `pos + (now - at)` if playing, else `pos`. Uses phone clocks as they are; **within a few seconds
  is the target** (decided by the owner): good for listening while texting, not for being on a call together. No clock
  offset estimation.
- New song id → `play(listOf(song), 0)` then seek to expected position once ready. Same song → if local position is
  off by more than 1.5 s, seek; match play/pause.
- Stream drops: reconnect with backoff (2 s, 5 s, 15 s, then every 30 s) using `since=latest`; the chip says
  "Reconnecting…". No heartbeat for 6 min while host was playing → "Host seems to be away" (guest keeps playing).

### Code shape (proposed)

- `online/ListenTogether.kt`: invite parse/format, crypto, message encode/decode, ntfy publish + subscribe.
- Session lives app-wide in `PlayerApp` (same scope as `SleepTimer`), *(builder's call)* not in `MainViewModel`, so it
  keeps going with the screen off or the app swiped away while the service plays. `MainViewModel` only exposes it.
  Host side watches `PlayerConnection.state`/position events and publishes; guest side applies
  snapshots via `PlayerConnection`. Session state as a `StateFlow` for the chip and menu.
- UI: menu entries and chip in the existing player screen, using the house glass components.
- Session isn't persisted: process death ends it (host's guests then see "Host seems to be away").
- `PRIVACY.md` and `README.md`: add ntfy.sh, what it sees (encrypted messages, IP addresses, timing), that it is only
  contacted while a session is on.

### Tests

- Unit: invite round trip and rejection of junk; encrypt/decrypt round trip, wrong key fails; snapshot JSON round trip;
  expected-position math; `seq` ordering; send throttle.
- Device test (QA build on two phones, one on mobile data): join mid-song, pause, seek, skip, host local file,
  host stops, guest leaves by tapping a control, airplane mode on/off on the guest.

## Left to the builder

- Exact wording, icons and placement inside the player menu, following existing screens.
- How the host side observes seeks (Media3 position-discontinuity events vs. comparing positions).
- Reconnect/backoff details within the shape above.

## Addendum (2026-12-13): shared control

Decided by the owner after the first build: everyone in a session can control playback.

- Play, pause and seek from any phone go to everyone; the latest action wins. Messages carry a Lamport clock (`seq`)
  and a random per-session sender id (`from`); ties break on the id, so every phone picks the same winner.
- Snapshots carry `h:false` when a guest sent them. Only the host's snapshots may change the song or end the session;
  a guest's play/pause/seek counts only for the song the host is on (`followable`).
- A guest's Next/Previous is sent as `{"skip":"next"|"previous"}`; the host does it (it has the queue) and its new
  song reaches everyone. A guest picking other music still leaves.
- A guest sends only what its listener tapped (within 2 s of a tap), never a phone call's or headphones' pause.
  Changes made while applying someone else's action are not sent back (2.5 s quiet window).
- Each phone spends its own relay allowance. A guest over the limit keeps following and is told its taps can't
  reach the others; a host over the limit ends the session as before.
- Friends' actions show a short note: "A friend paused", "A friend pressed play", "A friend skipped".

## Addendum (2026-12-13): host's switch, listeners, status in the button

- "Friends can control" (host, in the Listen together sheet, on by default). Sent as `ctl:false` in the host's
  snapshots. Off: guests' play/pause/seek/skip do nothing and say "The host is controlling the music"; the host also
  ignores friends' messages.
- Guests send `{"presence":"here"}` on joining and every 5 min, `"gone"` on leaving. The host counts check-ins from the
  last 12 min, notes "A friend joined" / "A friend left", and passes the count to guests as `n`.
- No status pill on the cover. The top-bar button carries it: album colour, a slow breathing ring and a listener count
  while a session is on; the sheet shows the status, the count and the switch.
- Review fixes: a tie lost locally re-applies our own winning message; a seek message also carries play/pause; quiet
  mutes only changes from applying a friend's action, never a later tap or the host's skip; a guest joining after a
  friend's tap takes that message's song as the host's; any decrypted message clears "Reconnecting".

## Addendum (2026-12-13): tighter sync, same audio/video

- Clock: each phone asks time.android.com (SNTP, best of 3) at session start; message times and position maths use
  that corrected time, so a phone whose clock is off no longer plays that far off.
- Drift: guests check every second. Gaps over 2 s jump (at most twice per message); smaller ones slide back with a
  speed change of up to 6% (pitch kept), back to 1x once within 40 ms. The player hides the speed label while following.
- Audio/Video: snapshots carry `vid`; everyone plays the same one (a music video's intro and length often differ from
  the audio track). A guest whose host keeps control can't switch to video on its own.

## Addendum (2026-12-14): host self-check, rarer keep-alive

- The host checks every second whether it is still where its last message says (a buffering stall, a slip). Off by more
  than 0.4 s while playing: it sends its real spot at once. Guests no longer run ahead of a stalled host until the next
  keep-alive.
- With that, the keep-alive only says "still here": every 5 min of quiet instead of 2; a playing host unheard for 12 min
  (was 6) counts as away. A host sends roughly 15-20 messages an hour, about 10-12 hours a day on the free relay.
