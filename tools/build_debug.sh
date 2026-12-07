#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
command -v java >/dev/null || { echo 'Install JDK 17 or 21'; exit 1; }
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -f "$ANDROID_HOME/platforms/android-35/android.jar" ]] || { echo 'Install Android SDK Platform 35 and set ANDROID_HOME'; exit 1; }
command -v gradle >/dev/null || { echo 'Install Gradle 8.9'; exit 1; }
gradle --no-daemon :app:assembleDebug --stacktrace
ls -l app/build/outputs/apk/debug/app-debug.apk
