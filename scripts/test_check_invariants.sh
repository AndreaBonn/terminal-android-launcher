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
for symbol in ACTION_CALL SmsManager applyBatch; do
  printf '\n%s\n' "$symbol" > "$root/Violation.kt"
  expect_failure "$symbol"
done
# A string literal is blanked by code_only, so the action written as text needs its own check
printf '\nval action = "android.intent.action.CALL"\n' > "$root/Violation.kt"
expect_failure 'android.intent.action.CALL as a string literal'
rm "$root/Violation.kt"
mkdir -p "$root/ui"
printf '\nContactsContract\n' > "$root/ui/Violation.kt"
expect_failure 'ContactsContract outside platform files'
rm "$root/ui/Violation.kt"
mkdir -p "$root/platform"
printf '\nContactsContract\n' > "$root/platform/ContactSource.kt"
printf '\nContactsContract\n' > "$root/platform/SystemIntents.kt"
bash "$checker" "$root"
rm "$root/platform/ContactSource.kt" "$root/platform/SystemIntents.kt"
# I6: the notification tap lives in platform/NotificationOpener.kt only
for symbol in PendingIntent contentIntent cancelNotification; do
  for dir in ui platform core; do
    mkdir -p "$root/$dir"
    printf '\nfun probe() { x.%s }\n' "$symbol" > "$root/$dir/Violation.kt"
    expect_failure "$symbol in $dir/"
    rm "$root/$dir/Violation.kt"
  done
  mkdir -p "$root/platform"
  printf '\nfun probe() { x.%s }\n' "$symbol" > "$root/platform/NotificationOpener.kt"
  bash "$checker" "$root"
  rm "$root/platform/NotificationOpener.kt"
done
# A comment or a string naming them is not a use
printf '\n// PendingIntent contentIntent cancelNotification\nval note = "RemoteInput EXTRA_TEXT"\n' > "$root/ui/Comment.kt"
bash "$checker" "$root"
rm "$root/ui/Comment.kt"
# I6/I7: no reply, no message text, no delete intent, anywhere (not even in the opener)
for symbol in RemoteInput EXTRA_TEXT EXTRA_BIG_TEXT EXTRA_TEXT_LINES deleteIntent; do
  for file in platform/Violation.kt platform/NotificationOpener.kt; do
    printf '\nfun probe() { x.%s }\n' "$symbol" > "$root/$file"
    expect_failure "$symbol in $file"
    rm "$root/$file"
  done
done
# I7: nothing named Notification*.kt touches FileStore, in any directory
for file in platform/NotificationX.kt ui/NotificationBandProbe.kt core/NotificationRowsProbe.kt; do
  printf '\nfun probe() { FileStore(dir) }\n' > "$root/$file"
  expect_failure "FileStore in $file"
  rm "$root/$file"
done
# FileStore outside Notification*.kt stays allowed (settings, history)
printf '\nfun probe() { FileStore(dir) }\n' > "$root/platform/Repository.kt"
bash "$checker" "$root"
rm "$root/platform/Repository.kt"
# I5: WallpaperManager lives in platform/LockWallpaper.kt only (the lock-screen picture, never the Home wallpaper)
for dir in ui core platform; do
  mkdir -p "$root/$dir"
  printf '\nfun probe() { WallpaperManager.getInstance(c) }\n' > "$root/$dir/Violation.kt"
  expect_failure "WallpaperManager in $dir/"
  rm "$root/$dir/Violation.kt"
done
mkdir -p "$root/platform"
printf '\nfun probe() { WallpaperManager.getInstance(c) }\n' > "$root/platform/LockWallpaper.kt"
bash "$checker" "$root"
rm "$root/platform/LockWallpaper.kt"
printf '\n// WallpaperManager\nval note = "WallpaperManager"\n' > "$root/ui/Comment.kt"
bash "$checker" "$root"
rm "$root/ui/Comment.kt"
launcher="$root/com/github/terminallauncher/platform/AppLauncher.kt"
# Source roots may include a package path before platform.
sed -i 's/startMainActivity(/removedLaunch(/g' "$launcher"
expect_failure 'missing startMainActivity'
