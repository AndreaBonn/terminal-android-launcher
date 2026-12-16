#!/usr/bin/env bash
# Fails when the source tree breaks an invariant of assets/plan.md (I1, I4, I5).
# Usage: scripts/check_invariants.sh [source_root]
set -euo pipefail

ROOT="${1:-app/src/main/kotlin}"
ALLOWED_START_ACTIVITY="platform/SystemIntents.kt"
MAX_START_MAIN_ACTIVITY=1
FORBIDDEN_SYMBOLS=(
  androidx.biometric VpnService RUN_COMMAND BiometricPrompt KeyguardManager setShowWhenLocked
  FLAG_SHOW_WHEN_LOCKED requestDismissKeyguard AccessibilityService TYPE_APPLICATION_OVERLAY
)
failed=0

fail() {
  echo "invariant: $1" >&2
  failed=1
}

kotlin_files() {
  find "$ROOT" -name '*.kt' -print0
}

count_main=$( (kotlin_files | xargs -0 -r grep -o 'startMainActivity' || true) | wc -l)
if (( count_main > MAX_START_MAIN_ACTIVITY )); then
  fail "I1 startMainActivity appears $count_main times (max $MAX_START_MAIN_ACTIVITY)"
fi

while IFS= read -r hit; do
  case "$hit" in
    *"$ALLOWED_START_ACTIVITY":*) ;;
    *) fail "I4 startActivity( outside $ALLOWED_START_ACTIVITY: $hit" ;;
  esac
done < <(kotlin_files | xargs -0 -r grep -n 'startActivity(' || true)

while IFS= read -r hit; do
  fail "I4 sendBroadcast( is forbidden: $hit"
done < <(kotlin_files | xargs -0 -r grep -n 'sendBroadcast(' || true)

for symbol in "${FORBIDDEN_SYMBOLS[@]}"; do
  while IFS= read -r hit; do
    fail "I4/I5 forbidden symbol $symbol: $hit"
  done < <(kotlin_files | xargs -0 -r grep -nF "$symbol" || true)
done

exit "$failed"
