#!/usr/bin/env bash
# Regression check for B5 on a connected emulator with Terminal Launcher installed as Home:
# rotate (the Activity is recreated), uninstall an app for user 0, and the app must leave the suggestions.
# Exits 0 when it does, 1 when the stale chip is still there, 2 when the positive control fails.
# Usage: scripts/check_rotation_catalog.sh [package] [typed-prefix] [chip-label]
set -uo pipefail

PACKAGE="${1:-com.google.android.apps.youtube.music}"
PREFIX="${2:-yt}"
LABEL="${3:-YT Music}"
ADB="${ADB:-adb}"
SETTLE_S=3

chip_count() {
  "$ADB" shell input text "$PREFIX"; sleep 2
  # In landscape the keyboard covers the app in full-screen mode: hide it before reading the screen
  "$ADB" shell input keyevent KEYCODE_BACK; sleep 1
  "$ADB" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  local count
  count=$("$ADB" shell cat /sdcard/ui.xml | grep -c "text=\"$LABEL\"")
  "$ADB" shell input keyevent KEYCODE_MOVE_END
  for _ in $(seq ${#PREFIX}); do "$ADB" shell input keyevent KEYCODE_DEL; done
  echo "$count"
}

rotate() {
  "$ADB" shell settings put system accelerometer_rotation 0
  "$ADB" shell settings put system user_rotation "$1"; sleep "$SETTLE_S"
}

restore() {
  rotate 0
  "$ADB" shell pm install-existing --user 0 "$PACKAGE" >/dev/null
}
trap restore EXIT

"$ADB" shell pm install-existing --user 0 "$PACKAGE" >/dev/null
rotate 0
"$ADB" shell input keyevent KEYCODE_HOME; sleep "$SETTLE_S"
rotate 1
[[ $(chip_count) -ge 1 ]] || { echo "control: '$LABEL' not suggested before uninstall" >&2; exit 2; }
"$ADB" shell pm uninstall -k --user 0 "$PACKAGE" >/dev/null; sleep "$SETTLE_S"
if [[ $(chip_count) -ge 1 ]]; then
  echo "stale: '$LABEL' still suggested after rotation and uninstall" >&2
  exit 1
fi
echo "ok: the catalog follows uninstalls after a rotation"
