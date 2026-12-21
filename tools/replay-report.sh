#!/usr/bin/env bash
# Replays a dash report's decision lines through this checkout's DashDecision: tools/replay-report.sh < report.txt
# Run ./gradlew compileDebugJavaWithJavac first (ANDROID_HOME set). Reads stdin only; sends and keeps nothing.
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(find app/build/intermediates/javac/debug -type d -name classes | head -1)
[ -n "$classes" ] || { echo "compile first: ./gradlew compileDebugJavaWithJavac" >&2; exit 1; }
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" -cp "$classes" tools/replay/DashReplay.java
java -cp "$out:$classes" com.local.dasherfilter.DashReplay
