#!/usr/bin/env bash
set -euo pipefail
repo=$(cd "$(dirname "$0")/.." && pwd)
source_root="$repo/app/src/main/kotlin"
checker="$repo/scripts/check_invariants.sh"
scratch=$(mktemp -d)
trap 'rm -r "$scratch"' EXIT
bash "$checker" "$source_root"
cp -R "$source_root" "$scratch/source"
root="$scratch/source"
bash "$checker" "$root"
printf '
// startMainActivity()
/* startMainActivity() */
val text = "startActivity( is only named here"
' > "$root/Comment.kt"
bash "$checker" "$root"

expect_failure() {
  if bash "$checker" "$root" > /dev/null 2>&1; then
    printf 'Invariant violation was not detected: %s\n' "$1" >&2
    exit 1
  fi
}

for symbol in startMainActivity startShortcut startIntentSender startActivity startActivities startActivityForResult sendBroadcast; do
  printf '\nfun violation() { %s() }\n' "$symbol" > "$root/Violation.kt"
  expect_failure "$symbol"
done
for symbol in androidx.biometric VpnService RUN_COMMAND BiometricPrompt KeyguardManager setShowWhenLocked FLAG_SHOW_WHEN_LOCKED requestDismissKeyguard AccessibilityService TYPE_APPLICATION_OVERLAY; do
  printf '\n%s\n' "$symbol" > "$root/Violation.kt"
  expect_failure "$symbol"
done
rm "$root/Violation.kt"
launcher="$root/com/github/terminallauncher/platform/AppLauncher.kt"
# Source roots may include a package path before platform.
sed -i 's/startMainActivity(/removedLaunch(/g' "$launcher"
expect_failure 'missing startMainActivity'
