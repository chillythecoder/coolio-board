# Coolio Sound Board

A standalone soundboard for Meta Quest 2, Quest 3 and Quest 3S. It runs as a 2D panel app on the headset, with large controller-friendly buttons, and needs no PC, root, Shizuku, account or server while you use it. It requests no Android permissions and has no internet access.

> **Read this first: audio routing.** Quest does not let a normal app inject sound into another app's microphone, and this app does not pretend to. Sounds play through the headset's audio output. Other players hear them only if your headset microphone picks them up from the speakers (acoustic pickup). Details and the full list of options are in [documentation/AUDIO_ROUTING.md](documentation/AUDIO_ROUTING.md).

## Features

- Sound grid with names and custom images (PNG, JPG, WEBP; auto-resized to 512 px)
- Import WAV, MP3, OGG and M4A (also AAC/FLAC/Opus when the device can decode them) with the native file picker; files are copied into private app storage and checked for validity; preview before adding; multi-select import
- Per-sound menu: play, individual volume, rename, change/preview/remove image, replace audio, move category, delete
- Categories (create, rename, delete, move sounds); "All Sounds" is built in; search across all categories
- Master volume, per-sound volume, Stop All, up to 24 simultaneous sounds
- Optional loudness boost (0-12 dB) and optional audio-focus request
- Everything persists locally (SQLite + private files + SharedPreferences)
- Black / dark-gray UI with a selectable accent colour

## Build (no local setup)

1. Upload the contents of this folder to a new GitHub repository (the `.github` folder must be at the repository root).
2. Open the **Actions** tab, choose **Build APK**, and click **Run workflow** (it also runs on every push).
3. When it finishes, open the run and download the artifact **Coolio-Sound-Board-debug-apk**. It contains `app-debug.apk`.

See [documentation/BUILDING.md](documentation/BUILDING.md) and [documentation/INSTALLATION.md](documentation/INSTALLATION.md).

## Project status

The source was written without access to the Android SDK, so **it has not been compiled or run on a headset by the author**. The first GitHub Actions build is the real test. If it fails, the log names the file and line; see "If the build fails" in BUILDING.md.

## Layout

```
app/                  Android app (Kotlin, no third-party libraries beyond AndroidX)
.github/workflows/    GitHub Actions build
documentation/        Installation, building, audio routing
scripts/build.sh      Local build helper
```

## License

MIT, see [LICENSE](LICENSE).
