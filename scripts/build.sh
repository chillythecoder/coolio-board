#!/usr/bin/env bash
# Local debug build. Requires JDK 17, the Android SDK (ANDROID_HOME set) and Gradle 8.9+.
set -euo pipefail
cd "$(dirname "$0")/.."
gradle :app:assembleDebug
echo "APK: app/build/outputs/apk/debug/app-debug.apk"
