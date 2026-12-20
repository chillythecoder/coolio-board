# Audio routing: what is and is not possible

**Goal:** other players in a VR multiplayer session hear sounds played from Coolio Sound Board.

**Short answer:** an ordinary Android app on Quest cannot do this directly. Coolio Sound Board therefore plays through the headset's normal audio output and gives you a few real tools to make acoustic pickup work better. It does not claim more than that.

## Why direct injection is not available

- Android has no public API for one app to feed audio into another app's microphone input. The microphone stream belongs to the app that opened it (the game or Meta's party chat).
- Android's `AudioPlaybackCapture` (API 29+) lets an app *capture* other apps' playback with the user's consent. It is the opposite direction: it records audio, it cannot send it into a call.
- Creating a virtual microphone requires system-level access (root, a privileged audio HAL, or an OS feature Meta does not ship). Root and Shizuku are excluded by this project's requirements, and bypassing Android's protections would defeat the microphone privacy the project wants to preserve.
- I found no documented Meta Horizon OS feature that mixes an app's audio into voice chat. This is based on general knowledge of the platform, not a test on a headset; Meta changes Horizon OS often, so check current release notes.

## What Coolio Sound Board does

1. Plays sounds through the headset audio output (`USAGE_MEDIA`), mixing with other audio unless you enable audio focus.
2. **Boost (0-12 dB):** applies Android's `LoudnessEnhancer` so the speakers are louder, which can help the headset microphone pick the sound up. Too much boost distorts.
3. **Audio focus (off by default):** optionally requests transient focus so some apps lower their own volume while a sound plays. Off by default because it can quiet the game.
4. Master and per-sound volume, so you can balance against the game.

## What other players will actually hear (expectation)

Only what your microphone acoustically picks up from the headset speakers, after whatever noise suppression, echo cancellation and voice-activity detection the game or Meta applies. Those filters are designed to remove exactly this kind of speaker-to-mic leakage, so results vary from "faint and muffled" to "nothing", and differ per game and headset model. Test it in your game before relying on it.

## Running alongside a game

The soundboard is a 2D panel app. Whether you can keep it open and tap it while an immersive game is running depends on the current Horizon OS multitasking rules, and I could not verify this. Sounds only start while the app is in the foreground; the app has no background service by design (no unnecessary background processing).

## Options outside this app (not implemented, listed so you can evaluate them)

- **Hardware loopback:** a USB-C audio interface or adapter that can carry a microphone input from a separate audio source. Quest support for USB audio input differs by model and firmware and is untested here.
- **Using a PC or phone** as the sound source into a voice app. This violates the "no PC" goal, so the app does not do it.
- **Games or platforms with built-in soundboards** (some social VR apps allow audio sharing or music playback inside the game). Those work inside that game, not through this app.

## Privacy

The app has no microphone permission, no internet permission, and never records audio.
