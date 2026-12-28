# ArtVideo for Android TV

Shows video and image artwork on a TV: a library stored on the TV, copying from a USB drive, and
per-artwork brightness, warmth and mat. Kotlin and Jetpack Compose, Android 8.0 (API 26) and up.

## Build and install

Open the folder in Android Studio, or with the Android SDK installed:

```bash
./gradlew installDebug
```

Tests run without a device. The second command also saves screenshots to `app/build/screens`:

```bash
./gradlew testDebugUnitTest
./gradlew testDebugUnitTest -Proborazzi.test.record=true
```

## Where things are

| | |
|---|---|
| `ui/` | One file per screen, plus shared pieces in `Components.kt` and colours and type in `Theme.kt` |
| `data/` | The library (`LibraryStore`), drives (`UsbDrives`), copying (`UsbCopier`) and the art settings' choices (`ArtSettings`) |
| `AppViewModel.kt` | Which screen is showing, and everything the screens can do |

`TvStage` scales a 1920 × 1080 stage to the TV, so `1.dp` in the UI code is one pixel of the design.

## Good to know

- "Turn off after" blacks out the screen, stops playback and lets the TV go to sleep. Android
  doesn't let an ordinary app switch the TV off. It counts from the last button press.
- Slideshow and panel timings are the constants at the top of `ShowingScreen.kt`.
- Which video formats play depends on the TV. Most can't decode ProRes; the app says so on screen.
- The sample artworks in `assets/samples` are copied into the library on first launch.

## Licence

MIT, see [LICENSE](LICENSE). The Hanken Grotesk font has its own licence, the SIL Open Font License,
in [`licenses/`](licenses/HankenGrotesk-OFL.txt).
