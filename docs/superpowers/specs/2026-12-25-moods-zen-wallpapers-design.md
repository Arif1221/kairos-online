# Moods, Zen mode, live wallpapers and the control panel

The features of Kairos Music for desktop 0.9.0, brought to Android. Approved on 2026-12-25; everything goes in one release.

## Why
The desktop app can mix rain or a fire under a song, turn into a quiet scene with its sounds, and draw living backgrounds. Listeners want the same on the phone.

## Goals
- **Moods:** 12 sounds (rain, thunder, waves, wind, fire, crickets, train, vinyl crackle, soft noise, forest rain, storm, stream) made on the phone, each with a slider, and one-tap moods. They play, pause and fade with the song and stay under a quiet one.
- **Song tones:** Normal, Lofi (an old tape) and Next room, in Kairos's own sound engine.
- **Zen mode:** a full-screen scene, a clock, its sounds, a volume and a timer. It pauses the music, plays on with the phone locked, and gives the music back when it closes. Opened from the side menu and the player.
- **Wallpapers:** 9 of the desktop backgrounds (6 live, 3 crayon) behind or instead of lyrics, in Zen and behind the app. The five pixel-art loops, twice as fine as on desktop and with soft light, only in Zen, by its mood (user, 2026-12-26).
- **Control panel:** one sheet with moods, equalizer, effects, space, lyrics, timer and look.

## Rules
- Bit-perfect output plays no moods and no tones.
- A picture draws no frames while the music is paused.
- Pictures take the album's two colours (the one that fills most of the cover, and its second), lamps and flowers too. Behind the app they have a daytime version for the light theme. Outside Zen they are blurred. Zen shows them sharp and in their own colours, as no song plays there.
- Pausing Zen keeps the time left on its timer.
- Starting music, from anywhere, ends Zen.
- "By song" still picks from the six music scenes, so songs keep the scene they have.

## Not in this
Editing sounds, adding your own sound files, and a Zen widget.

## Approaches
**Sounds**
1. *Generated on the phone, kept as files in the cache (picked).* Nothing added to the download; the first use of a sound takes a few seconds.
2. *Recorded files in the app.* Instant, but about 5 MB more to download, and a different sound from the desktop's.

**Playing them**
1. *A small mixer with its own audio track (picked).* The song isn't touched, and Zen can play without one.
2. *Mixed into the song's audio.* One track less, but the equalizer would colour the rain, and Zen would need a silent song.

**Live wallpapers**
1. *The desktop's OpenGL shaders on a thread of their own, handed over as small pictures (picked).* Works on every Android version Kairos supports, and draws anywhere a picture can.
2. *Android's own shaders (AGSL).* No copy per frame, but only from Android 13, and all six would have to be rewritten.

## Left to the builder
Sizes, frame rates, and wording.
