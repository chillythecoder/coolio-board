# Installing on a Meta Quest

1. Build the APK (see BUILDING.md) and download `app-debug.apk`.
2. Enable **Developer Mode** for your Meta account (Meta Horizon phone app -> Devices -> Headset settings -> Developer Mode). Meta may ask you to create a developer organization.
3. Get the APK onto the headset. Installing a non-store APK needs a sideloading tool once. Options:
   - **SideQuest** or **Meta Quest Developer Hub** on a PC or Mac, with the headset connected over USB-C or Wi-Fi.
   - `adb install app-debug.apk` from a PC.
   - Sideloading apps that run on the headset itself exist, but their availability changes and I could not verify any of them, so I do not recommend a specific one.
4. Start the app from **Library -> Unknown Sources** in the headset's app list.

A PC is only needed for this one-time install. Using the soundboard needs no PC, ADB or cable.

## First use

1. Open **+ Add Sound** and choose audio files in the file picker (multi-select works). A single file opens a dialog to name, categorize and preview it.
2. Point at a sound and pull the trigger to play it. Use the **⋮** button (or hold the trigger) for per-sound options.
3. Your sounds are stored privately on the headset and survive restarts. Uninstalling the app deletes them.

If the file picker does not show your audio, copy the files to the headset's **Downloads** or **Music** folder (USB, or the Quest browser download) and pick them from there.
