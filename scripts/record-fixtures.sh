#!/usr/bin/env bash
# Records the screen or the field fixtures from the code on a running emulator or device, and
# pulls them.
#
#   scripts/record-fixtures.sh <out-folder> [screens|field]
#
#   1. Builds the debug app, a Doppio DEV (./gradlew :app:assembleDebug), and installs it on the one
#      device: adb refuses when it sees several and ANDROID_SERIAL names none.
#   2. Starts the field lab's mode `screens` (RecordLab: every screen of the record plan in five
#      languages, with the device's own text measure and field probe; the default) or `field`
#      (FieldRecordLab: the field case table through the field engine on the device's metrics),
#      and waits for its DONE or FAILED.
#   3. Pulls files/lab/record/<mode>/ into <out-folder>, which it empties of fixture files
#      first, and prints DONE.
#
# The fixtures are not part of this repository: <out-folder> is never one of its own folders.
# Compare a recording with the one in use (./gradlew fixtureDiff -Pold=<folder> -Pnew=<folder>),
# try it (./gradlew :app-shell:test -Pdoppio.fixturesFrom=<out-folder>), then put it where the
# tests read it from.
#
# The device: the one adb sees, or ANDROID_SERIAL. adb: on PATH, or in $ANDROID_HOME. The
# measurements are the device's: record on one device every time.

set -euo pipefail

usage() {
    sed -n '2,/^$/p' "$0" | sed -e 's/^#//' -e 's/^ //'
}

[ $# -ge 1 ] && [ $# -le 2 ] || { usage >&2; exit 64; }
out=$1
mode=${2:-screens}
case "$out" in
    -h|--help) usage; exit 0 ;;
esac
case "$mode" in
    screens|field) ;;
    *) usage >&2; exit 64 ;;
esac

root=$(cd "$(dirname "$0")/.." && pwd)
parent=$(cd "$(dirname "$out")" 2>/dev/null && pwd) || {
    echo "record-fixtures: no folder $(dirname "$out")" >&2
    exit 64
}
abs_out="$parent/$(basename "$out")"
case "$abs_out/" in
    "$root"/*) echo "record-fixtures: $out is inside this repository; the fixtures stay out" >&2
               exit 64 ;;
esac
mkdir -p "$abs_out"

adb=$(command -v adb || true)
if [ -z "$adb" ] && [ -n "${ANDROID_HOME:-}" ]; then adb="$ANDROID_HOME/platform-tools/adb"; fi
[ -x "$adb" ] || { echo "record-fixtures: no adb on PATH or in \$ANDROID_HOME" >&2; exit 69; }

app=com.alex.karoo.doppio.dev
lab="$app/com.alex.karoo.doppio.app.debug.FieldLabActivity"
dir=files/lab/record/$mode

if [ -z "${ANDROID_SERIAL:-}" ]; then
    count=$("$adb" devices | awk 'NR > 1 && $2 == "device"' | wc -l | tr -d ' ')
    [ "$count" -le 1 ] || {
        echo "record-fixtures: $count devices; name one with ANDROID_SERIAL" >&2
        exit 64
    }
fi
"$adb" get-state >/dev/null || { echo "record-fixtures: no device" >&2; exit 69; }

(cd "$root" && ./gradlew -q :app:assembleDebug)
apk=$(ls -t "$root"/app/build*/outputs/apk/debug/*-debug.apk 2>/dev/null | head -1)
[ -f "$apk" ] || { echo "record-fixtures: no debug APK after the build" >&2; exit 70; }
"$adb" install -r -t "$apk" >/dev/null

"$adb" shell run-as "$app" rm -rf "$dir"
"$adb" shell am start -S -W -n "$lab" --es mode "$mode" >/dev/null

echo "record-fixtures: recording $mode on $("$adb" shell getprop ro.product.model | tr -d '\r')"
for _ in $(seq 1 600); do
    if "$adb" shell run-as "$app" test -f "$dir/DONE"; then break; fi
    if "$adb" shell run-as "$app" test -f "$dir/FAILED"; then
        "$adb" shell run-as "$app" cat "$dir/FAILED" >&2
        exit 1
    fi
    sleep 2
done
"$adb" shell run-as "$app" test -f "$dir/DONE" || {
    echo "record-fixtures: no DONE after 20 minutes" >&2
    exit 1
}

find "$abs_out" -maxdepth 1 \( -name '*.gz' -o -name 'states.json' -o -name '*.jsonl' \) -delete
for file in $("$adb" shell run-as "$app" ls "$dir" | tr -d '\r'); do
    "$adb" exec-out run-as "$app" cat "$dir/$file" > "$abs_out/$file"
done
rm -f "$abs_out/DONE"
"$adb" exec-out run-as "$app" cat "$dir/DONE"
echo "record-fixtures: $(ls "$abs_out" | wc -l | tr -d ' ') files in $out"
