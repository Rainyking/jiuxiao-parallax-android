#!/usr/bin/env bash
set -euo pipefail

if [[ -x ./gradlew ]]; then
  ./gradlew assembleDebug
else
  echo "Open this project in Android Studio once to generate/restore the Gradle wrapper, or run with a system Gradle installation."
  gradle assembleDebug
fi
