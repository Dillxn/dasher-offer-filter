#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
unsigned_output=''
if [[ "${1:-}" == '--unsigned-output' && "$#" == 2 ]]; then
    unsigned_output="$2"
    [[ "$unsigned_output" == /* && ! -e "$unsigned_output" && ! -L "$unsigned_output" ]] || exit 1
elif [[ "$#" != 0 ]]; then
    echo 'Usage: build-local.sh [--unsigned-output ABSOLUTE_PENDING_PATH]' >&2; exit 1
fi
sdk_root="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
tools="$sdk_root/build-tools/35.0.0"
platform="$sdk_root/platforms/android-36/android.jar"
work="app/build/local"
output="app/build/outputs/apk/debug/app-debug.apk"
key="${OFFER_FILTER_KEYSTORE:-$HOME/.android/debug.keystore}"
key_alias="${OFFER_FILTER_KEY_ALIAS:-androiddebugkey}"
key_store_pass="${OFFER_FILTER_KEYSTORE_PASS_SPEC:-pass:android}"
key_pass="${OFFER_FILTER_KEY_PASS_SPEC:-pass:android}"
version="$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" app/build.gradle)"
code="$(sed -n 's/.*versionCode \([0-9][0-9]*\).*/\1/p' app/build.gradle)"
# The first-run notice's version, which Gradle puts in the manifest too (app/build.gradle, 0.7.54).
notice="$(sed -n 's/.*static final int VERSION = \([0-9][0-9]*\);.*/\1/p' app/src/main/java/com/local/dasherfilter/Consent.java)"
[[ "$notice" =~ ^[0-9]+$ ]] || { echo 'No notice version' >&2; exit 1; }
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$code" =~ ^[0-9]+$ ]] || { echo 'Invalid app version' >&2; exit 1; }
for command in "$tools/aapt2" "$tools/d8" "$tools/zipalign" "$tools/apksigner" "$JAVA_HOME/bin/javac"; do
    [[ -x "$command" ]] || { echo "Missing build tool: $command" >&2; exit 1; }
done
[[ -f "$platform" && ( -n "$unsigned_output" || -f "$key" ) ]] || { echo 'Missing SDK or signing key; no replacement key will be generated.' >&2; exit 1; }
if [[ -n "$unsigned_output" ]]; then
    python3 tools/split_release.py check-pending-path "$unsigned_output"
fi
rm -rf "$work"
mkdir -p "$work/compiled" "$work/generated" "$work/classes" "$work/dex" "$(dirname "$output")"
"$tools/aapt2" compile --dir app/src/main/res -o "$work/compiled"
flat_files=(); while IFS= read -r -d '' file; do flat_files+=("$file"); done < <(find "$work/compiled" -type f -name '*.flat' -print0)
sed "s/\${notice}/$notice/" app/src/main/AndroidManifest.xml > "$work/AndroidManifest.xml"
if grep -q '\${' "$work/AndroidManifest.xml"; then echo 'Unfilled placeholder in the manifest' >&2; exit 1; fi
"$tools/aapt2" link -o "$work/unsigned.apk" --java "$work/generated" --manifest "$work/AndroidManifest.xml" -I "$platform" --min-sdk-version 35 --target-sdk-version 35 --version-code "$code" --version-name "$version" --auto-add-overlay -R "${flat_files[@]}"
sources=(); while IFS= read -r -d '' file; do sources+=("$file"); done < <(find app/src/main/java "$work/generated" -type f -name '*.java' -print0)
"$JAVA_HOME/bin/javac" -source 17 -target 17 -classpath "$platform" -d "$work/classes" "${sources[@]}"
classes=(); while IFS= read -r -d '' file; do classes+=("$file"); done < <(find "$work/classes" -type f -name '*.class' -print0)
"$tools/d8" --lib "$platform" --min-api 35 --output "$work/dex" "${classes[@]}"
(cd "$work/dex" && zip -q -j '../unsigned.apk' classes.dex)
"$tools/zipalign" -f 4 "$work/unsigned.apk" "$work/aligned.apk"
if [[ -n "$unsigned_output" ]]; then
    (set -o noclobber; cat "$work/aligned.apk" > "$unsigned_output")
    echo "UNSIGNED_NONPUBLISHABLE $unsigned_output version=$version code=$code"
    exit 0
fi
"$tools/apksigner" sign --ks "$key" --ks-pass "$key_store_pass" --key-pass "$key_pass" --ks-key-alias "$key_alias" --out "$output" "$work/aligned.apk"
"$tools/apksigner" verify --min-sdk-version 35 "$output"
echo "Built $output version=$version code=$code"
