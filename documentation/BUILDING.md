# Building

## With GitHub Actions (recommended)

1. Create a repository on GitHub and upload everything from this folder (drag the files into the web uploader, or use `git push`). `.github/workflows/build.yml` must end up at that exact path.
2. **Actions** tab -> **Build APK** -> **Run workflow**.
3. Download the `Coolio-Sound-Board-debug-apk` artifact from the finished run and unzip it.

The workflow uses JDK 17, the Android SDK (platform 34, fetched automatically), and Gradle 8.9 installed by `gradle/actions/setup-gradle`. No secrets are needed. The debug APK is signed with the automatic debug key, which is fine for sideloading.

The Gradle wrapper is deliberately not included; CI installs Gradle itself. To create one locally: `gradle wrapper --gradle-version 8.9`.

## Locally

Requirements: JDK 17, Android SDK with platform 34 (`ANDROID_HOME` set), Gradle 8.9+.

```
./scripts/build.sh
# -> app/build/outputs/apk/debug/app-debug.apk
```

Android Studio (Koala or newer) can also open the folder directly.

## If the build fails

This code has not been compiled by its author (no SDK was available). If the workflow fails, open the failed step; Kotlin errors name the file and line. Paste the log into a chat with Claude and the fix is usually a one-line change.

## Stack

Kotlin 1.9.24, AGP 8.5.2, compileSdk 34, minSdk 29, targetSdk 33. Dependencies: androidx core-ktx, appcompat, recyclerview, activity-ktx. Storage: SQLite (`SQLiteOpenHelper`), private files, SharedPreferences. Audio: `MediaPlayer` per playing sound. UI: programmatic Views.
