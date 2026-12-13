# Performance Audit: Kairos Music (branch `downloads-and-online-only`, 0.9.4.20)

**Perspective**: Performance Engineer
**Date**: 2026-12-06
**Plan**: none — whole-app audit of the running code (no plan file)

## Plan Summary
Audit of the long-session behaviour of the Android player: audio thread, frame loops, the player→UI state bridge, periodic saves, the play log and the library scan. The question: what costs CPU, battery or flash during hours of playback, much of it with the screen off.

## Files Reviewed
| File | Performance Role | Risk |
|------|-----------------|------|
| playback/TapAudioSink.kt, SpectrumAnalyzer.kt, AudioLevels.kt | Audio-thread PCM tap + FFT | Low (gated, allocation-free) |
| playback/PlaybackService.kt | 15 s listen save, fade loop | Medium (drives the play-log churn) |
| playback/PlayerConnection.kt | Player → `now` / `position` flows | **Medium-high** (`publish()`) |
| ui/MainViewModel.kt | All derived flows, queue save, scan | Medium |
| ui/components/Backdrop.kt, SeekScenes.kt, AudioVisualizer.kt, Components.kt | Per-frame clocks | Low (throttled, stop when hidden/paused) |
| ui/screens/Common.kt (`rememberLivePosition`) | Per-frame position smoothing | Low (gated on visible + playing) |
| ui/player/PlayerSheet.kt | Vinyl spin loop, cover cache | Low (bounded) |
| data/MediaScanner.kt, data/db/Database.kt | Scan + Room | Low-medium |
| data/ArtworkRepository.kt, LyricsRepository.kt | Bitmap / lyrics caches | Low (LRU 32 MB / 30) |

## Verdict: APPROVE WITH CHANGES

No critical issue. The hot paths that usually go wrong (audio callback, frame loops, bitmap caches) are already done carefully. What is left is work that scales with **queue size** and **play-history size**, and both only ever grow.

## Critical Issues (Must Fix)
None.

## Recommendations
| # | Issue | File(s) | Why | Fix |
|---|-------|---------|-----|-----|
| 1 | `publish()` rebuilds the whole queue on every player event | `playback/PlayerConnection.kt:142`, `:537-569` | `onEvents` fires on play/pause, seek, buffering, loading, playWhenReady… Each call walks the full timeline, builds N `QueueEntry` (2 `toString()` each), runs `order.indexOf` (O(N)) and a full list `equals` — on the **main thread**. A 5,000-song shuffle = ~10k allocations per tap of Pause. During a queue fill every 250-item chunk triggers it again (≈N/250 full rebuilds while the user is already scrolling). | Rebuild `queue` only when `events` contains `EVENT_TIMELINE_CHANGED` or `EVENT_SHUFFLE_MODE_ENABLED_CHANGED` (or `extras` changed nothing about it); otherwise reuse `_state.value.queue`. Skip `publish()` while `_filling` except the one in `finally`. ~10 lines. |
| 2 | Whole play log is re-read and reprocessed every 15 s while playing | `PlaybackService.kt:385, 599-611` → `MainViewModel.kt:223, 236-241, 508` | Each 15 s `update()` invalidates `play_events`; `observeAll()` re-reads **every row** (unbounded, ~20-40 rows/day forever), and `historyFlow` (Eagerly, so also with the app in the background) re-partitions it, re-sums artist time and re-hashes it for `togetherFor`. `playCounts`, `lastPlayedAt`, `recap`, `stats` redo it too when on screen. Fine at 2k rows; a few-year library pays it 240×/hour. | Cheapest: once a play has passed the "counts as a play" mark (≥30 s), stop the 15 s DB writes and save only on pause / song end. Cost: a crash loses listened-minutes past 30 s for that one song. Alternative: keep the 15 s write but have observers ignore `listenedMs`-only changes. |
| 3 | Queue file rewritten in full every 10 s while playing | `MainViewModel.kt:927-944, 2221` | The id string is memoised, but the whole file (index, position, **all ids**) is written every 10 s. A 10k-song queue ≈ 70 KB × 360/h ≈ 25 MB/h of flash writes during playback. | Write the ids only when the queue object changes; keep index + position in a second tiny file (or the same file without ids). |

## Nice-to-Haves
| # | Suggestion | Rationale |
|---|------------|-----------|
| 1 | Stop the 200 ms position ticker when `_position.subscriptionCount` is 0 (`PlayerConnection.kt:575`) | It runs on the main looper for the whole screen-off session. Each tick is cheap (`currentPosition` is local), but it's 5 wakeups/s for hours. `saveQueue` would then need `controller.currentPosition` instead of `position.value`. |
| 2 | Cold-start scan upserts every song every launch (`MediaScanner.kt:135-141`) | StateFlow `equals` stops downstream recomputes, so the cost is one N-row write transaction + one full re-query + an O(N) list compare. Diff against existing rows and upsert only changes. |
| 3 | `legacyGenreMap` is N+1 queries (one per genre) | Only pre-Android 11; leave unless old devices complain. |

## Resource Budget
| Resource | Current | After Fixes | Concern? |
|----------|---------|-------------|----------|
| Main-thread work per player event | O(queue size) rebuild + equals | O(1) unless the queue changed | Yes (#1) |
| Binder/IPC per action | 1 command; position read local | same | No |
| Frame loops while playing, player open | Backdrop ≤30 fps, scene clock, live position, visualizer | same | No — all stop when hidden or paused |
| Audio-thread cost | FFT 1024/512 hop **only while a visualizer/reactive view is on screen** | same | No |
| DB reads while playing | full `play_events` table every 15 s | ~2 per song | Yes (#2), grows yearly |
| Flash writes while playing | queue file every 10 s (size ∝ queue) + play row every 15 s | few hundred bytes / 10 s | Yes (#3) for big queues |
| Memory growth per hour | flat: bitmaps LRU 32 MB, colours 400, lyrics 30, cover map ≤8 | same | No |
| Startup | Room + settings + full scan & upsert | scan without rewrite | Minor |

## Hot Path Analysis
- **Audio callback** (`TapAudioSink.handleBuffer`): returns after one volatile read unless `AudioLevels.wanted`. FFT uses preallocated arrays, ring buffer is lock-free. Good.
- **Every frame** (player open, playing): `rememberLivePosition`, scene clock, backdrop (throttled to ~30 fps, coasts to a stop when scrolling/paused), visualizer. All `produceState`/`LaunchedEffect` keyed on `playing`/`visible`, so they end when the sheet closes or music pauses; the frame clock stops in background. Good.
- **Every player event**: `publish()` — the one main-thread path that scales with data (#1).
- **Every 15 s / 10 s while playing**: play-log write → full-table re-read & history recompute (#2); queue file write (#3).
- **Every 250 ms while playing**: song-fade gain loop (cheap, stops when paused).

## Verdict Details
- Memory Management: PASS
- IPC Efficiency: PASS
- I/O Patterns: CONCERNS (#2, #3)
- Startup Impact: PASS (minor: rewrite-all scan)
- Long-Session Stability: CONCERNS (#1 main-thread jank with huge queues; #2 grows with history)

Not measured: no profiler/Perfetto trace or device run. Costs above are from reading the code; confirm #1 with a 5k-song shuffle + Perfetto before and after.
