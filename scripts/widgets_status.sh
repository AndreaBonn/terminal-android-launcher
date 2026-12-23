#!/usr/bin/env bash
# SIGNAL (assets/plan.md): prints "N widget, P pagine, formato 1|2" for the saved widgets.json, never provider names.
# Usage: scripts/widgets_status.sh [file]   (without a file: reads files/widgets.json of the app with adb run-as)
set -euo pipefail

PACKAGE=com.github.terminallauncher
ADB=${ADB:-adb}

# Prints the file, nothing when it does not exist; returns 2 when adb cannot reach the app.
read_device_file() {
  local out
  out=$("$ADB" exec-out run-as "$PACKAGE" cat files/widgets.json 2>&1) || true
  case "$out" in
    *"No such file"*) return 0 ;;
    *"unknown package"* | *"not debuggable"* | *"no devices"* | *"error:"*) echo "widgets-status: $out" >&2; return 2 ;;
  esac
  printf '%s' "$out"
}

count() { { grep -o "$1" || true; } | sort -u | wc -l; }

if [ $# -ge 1 ]; then
  [ -f "$1" ] && json=$(cat "$1") || json=
else
  json=$(read_device_file) || exit 1
fi

if [ -z "$json" ]; then
  echo "nessun widget salvato"
  exit 0
fi

widgets=$({ printf '%s' "$json" | grep -o '"id":' || true; } | wc -l)
# Same line as `widget stato` in the app: a saved board with no widget is reported as none saved
if [ "$widgets" -eq 0 ]; then
  echo "nessun widget salvato"
  exit 0
fi
if printf '%s' "$json" | grep -q '"version":[ ]*2'; then
  format=2
  pages=$(printf '%s' "$json" | count '"page":[ ]*[0-9]*')
else
  format=1
  pages=$([ "$widgets" -gt 0 ] && echo 1 || echo 0)
fi
echo "$widgets widget, $pages pagine, formato $format"
