#!/usr/bin/env bash
# Prints the permissions and allowBackup of the merged manifest in the APK and fails on
# any permission outside scripts/allowed_permissions.txt or when allowBackup is not false (I2, I5).
# Usage: scripts/check_perms.sh [apk]
set -euo pipefail

APK="${1:-app/build/outputs/apk/debug/app-debug.apk}"
ALLOWED="$(dirname "$0")/allowed_permissions.txt"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
AAPT2=$(find "$SDK/build-tools" -name aapt2 -type f | sort | tail -n 1)
failed=0

[[ -x "$AAPT2" ]] || { echo "perms: aapt2 not found under $SDK/build-tools" >&2; exit 1; }
[[ -f "$APK" ]] || { echo "perms: $APK not found, run make setup" >&2; exit 1; }

while IFS= read -r perm; do
  echo "uses-permission: $perm"
  if ! grep -v '^#' "$ALLOWED" | grep -qxF "$perm"; then
    echo "perms: $perm is not in $ALLOWED" >&2
    failed=1
  fi
done < <("$AAPT2" dump permissions "$APK" | sed -n "s/^uses-permission: name='\([^']*\)'.*/\1/p")

backup=$("$AAPT2" dump xmltree --file AndroidManifest.xml "$APK" | grep -o 'allowBackup([^)]*)=[a-z]*' || true)
echo "allowBackup=${backup##*=}"
[[ "${backup##*=}" == "false" ]] || { echo "perms: allowBackup must be false" >&2; failed=1; }

exit "$failed"
