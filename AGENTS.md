# Working on Kairos Music

Notes for coding agents and new contributors. [README.md](README.md) says what the app does and how it is wired, [CONTRIBUTING.md](CONTRIBUTING.md) has the code style, [docs/TESTING.md](docs/TESTING.md) the checks.

## What this repo is
- The **online** app only. The offline app is a separate repo; don't add or plan for it here. Home is `ExploreScreen`.
- Kotlin and Jetpack Compose, one module (`app`), one flavor (`online`).

## Build and test
- `./gradlew assembleOnlineDebug testOnlineDebugUnitTest` (JDK 17, compile SDK 37). Run it before you push.
- A debug build can't install over the released app (different key). Never uninstall the released app to make room: that erases the listener's data. Give the debug build its own id with an init script that sets `android.buildTypes.debug.applicationIdSuffix = ".qa"`.

## Release
- CI publishes `v<versionName>-online` when a push to `main` has a `versionName` with no release yet. So raising the version and pushing **is** releasing: do it only when asked.
- Raise `versionName` and `versionCode` together in `app/build.gradle.kts`, and add the version to `CHANGELOG.md` and `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.

## Design
- Five templates (Kairos, Lime, Midnight, Mono, Stage), light and dark (Lime and Midnight are dark only). Look at a visual change in all of them.
- Use the tokens (`P.colors`, `P.style`, `T`, `Shapes`) and the shared parts in `ui/components` (`cardSurface`, `frosted`, `glassBar`, `depth`, `EmptyState`) before writing new ones.
- Glass is clear: the cover's colours and shapes show through. No milky or muddy veils, and no shadow or glow on text. The light theme stays light with dark text.
- Scenes (`ui/scenes`) take the cover's colour (`LocalCoverColor`), not the theme's accent, and must ask for no frames in battery saver.
- Touch targets are at least 48 dp, and icons have a screen-reader label.

## Traps
- **Widgets** are RemoteViews: only some views are allowed (no plain `View`, no `SeekBar`), and one wrong view makes the whole widget fail to load. `WidgetLayoutTest` guards this.
- A widget's seek bar moves by partial updates, and those are ignored when a widget was sent several layouts at once. Send one layout per widget.
- A widget's receiver can't bind to the player with its own context: use `applicationContext`.
- A new setting goes in `Settings`, in both the read and the write in `SettingsStore`, and in both directions in `Backup`. Look options are the exception: one field in `Look`.
- Sound runs in Kairos's own engine (`KairosDsp`, through `DspAudioSink` in front of the audio sink), not Android's audio effects: ExoPlayer skips its own audio processors for Hi-Res output. `REVERBS` indexes the rooms in `Reverb.kt`.
- `Modifier.frosted` is only for things outside the page (the dock, the drawer, the message bar): it blurs the app's layer, so inside a page it draws itself without end and crashes natively.
- Apply a template with `vm.pickTemplate`, not `applyTo`, outside setup: it remembers the look being left (`PreviousLook`) for Undo, "Go back" and the crash guard. A new field that a template sets must be added to `PreviousLook.restore`; `PreviousLookTest` catches a missing one.
- Sound effects are bypassed in bit-perfect mode.
