#!/usr/bin/env bash
# Checks launcher invariants on Kotlin source, ignoring comments and string literals.
set -euo pipefail

python3 - "${1:-app/src/main/kotlin}" <<'PY'
import re
import sys
from pathlib import Path

root = Path(sys.argv[1])
if not root.is_dir():
    sys.exit(f"invariant: source root does not exist: {root}")

# Preserve line breaks while ignoring nested Kotlin comments and literals.
def code_only(text):
    out = []
    i = 0
    depth = 0
    state = "code"
    while i < len(text):
        pair = text[i:i + 2]
        if state == "code":
            if pair == "//":
                state = "line"; out.extend("  "); i += 2; continue
            if pair == "/*":
                state = "block"; depth = 1; out.extend("  "); i += 2; continue
            if text[i:i + 3] == '"""':
                state = "raw"; out.extend("   "); i += 3; continue
            if text[i] in ('"', "'"):
                state = text[i]; out.append(" "); i += 1; continue
            out.append(text[i]); i += 1; continue
        if state == "block" and pair in ("/*", "*/"):
            depth += 1 if pair == "/*" else -1
            if depth == 0: state = "code"
            out.extend("  "); i += 2; continue
        if state == "raw" and text[i:i + 3] == '"""':
            state = "code"; out.extend("   "); i += 3; continue
        if state in ('"', "'") and text[i] == "\\":
            out.extend("  "); i += 2; continue
        if state == "line" and text[i] == "\n": state = "code"
        elif state in ('"', "'") and text[i] == state: state = "code"
        out.append("\n" if text[i] == "\n" else " "); i += 1
    return "".join(out)

allowed = {
    "startMainActivity": "platform/AppLauncher.kt",
    "startShortcut": "platform/LauncherShortcutSource.kt",
    "startIntentSender": "platform/ProfileManager.kt",
    "startActivity": "platform/SystemIntents.kt",
    "startActivities": None,
    "startActivityForResult": None,
    "sendBroadcast": None,
}
forbidden = ("androidx.biometric", "VpnService", "RUN_COMMAND", "BiometricPrompt", "KeyguardManager",
             "setShowWhenLocked", "FLAG_SHOW_WHEN_LOCKED", "requestDismissKeyguard", "AccessibilityService",
             "TYPE_APPLICATION_OVERLAY", "ACTION_CALL", "SmsManager", "applyBatch")
# I6: the tap on a notification and its removal live in one file; I7: no reply, no message text
opener_only = ("PendingIntent", "contentIntent", "cancelNotification")
opener_file = "platform/NotificationOpener.kt"
never = ("RemoteInput", "EXTRA_TEXT", "EXTRA_BIG_TEXT", "EXTRA_TEXT_LINES", "deleteIntent")
failed = False
main_count = 0
for path in root.rglob("*.kt"):
    code = code_only(path.read_text())
    relative = path.relative_to(root).as_posix()
    contacts_allowed = ("platform/ContactSource.kt", "platform/SystemIntents.kt")
    if re.search(r"\bContactsContract\b", code) and not any(
        relative == name or relative.endswith("/" + name) for name in contacts_allowed
    ):
        print(f"invariant: ContactsContract outside permitted files: {relative}", file=sys.stderr)
        failed = True
    wallpaper_file = "platform/LockWallpaper.kt"
    if re.search(r"\bWallpaperManager\b", code) and relative != wallpaper_file and not relative.endswith("/" + wallpaper_file):
        print(f"invariant: WallpaperManager outside {wallpaper_file}: {relative}", file=sys.stderr)
        failed = True
    for name, permitted in allowed.items():
        pattern = r"\b" + name + (r"\b" if name == "startMainActivity" else r"\s*\(")
        for match in re.finditer(pattern, code):
            if name == "startMainActivity": main_count += 1
            if permitted is None or relative != permitted and not relative.endswith("/" + permitted):
                print(f"invariant: {name} outside permitted file: {relative}:{code.count(chr(10), 0, match.start()) + 1}", file=sys.stderr)
                failed = True
    # code_only blanks string literals, so the intent action as text would pass: look for it in the raw source
    if "android.intent.action.CALL" in path.read_text():
        print(f"invariant: forbidden android.intent.action.CALL: {relative}", file=sys.stderr)
        failed = True
    for symbol in opener_only:
        if relative != opener_file and not relative.endswith("/" + opener_file) and re.search(r"(?<!\w)" + symbol + r"(?!\w)", code):
            print(f"invariant: {symbol} outside {opener_file}: {relative}", file=sys.stderr)
            failed = True
    if path.name.startswith("Notification") and re.search(r"(?<!\w)FileStore(?!\w)", code):
        print(f"invariant: FileStore in a notification file: {relative}", file=sys.stderr)
        failed = True
    for symbol in forbidden + never:
        if re.search(r"(?<!\w)" + re.escape(symbol) + r"(?!\w)", code):
            print(f"invariant: forbidden {symbol}: {relative}", file=sys.stderr)
            failed = True
if main_count != 1:
    print(f"invariant: expected exactly one startMainActivity, found {main_count}", file=sys.stderr)
    failed = True
sys.exit(int(failed))
PY
