**English** | [Italiano](./SECURITY.it.md)

# Security Policy

## Supported Versions

This project is in active development. No version tags exist. Security updates are applied to the latest commit on the default branch.

## Reporting a Vulnerability

To report a security vulnerability, use [GitHub Security Advisories](https://github.com/AndreaBonn/terminal-android-launcher/security/advisories/new).

Please include:

- Description of the vulnerability
- Steps to reproduce
- Expected vs actual behavior
- Impact assessment (what an attacker could achieve)

<!-- TODO: ask the maintainer for real response times; no default SLA is promised here. -->
Coordinated public disclosure happens after the fix is released.

## Security Measures Implemented

Each item below was checked against the repository. `make perms` and `scripts/check_invariants.sh` were run on the debug build and passed.

- **No INTERNET permission**: the merged manifest of the debug APK lists only the permissions in `scripts/allowed_permissions.txt`, and `make perms` fails on any other (`scripts/check_perms.sh:16-22`). INTERNET is not in that list.
- **No backup**: `android:allowBackup="false"` (`app/src/main/AndroidManifest.xml:40`) and an Android 12+ rule that excludes cloud backup and device-to-device transfer (`app/src/main/res/xml/data_extraction_rules.xml`). `make perms` fails when allowBackup is not false (`scripts/check_perms.sh:24-26`).
- **Read-only contacts and calendar**: only `READ_CONTACTS` and `READ_CALENDAR` are declared, no write permission (`app/src/main/AndroidManifest.xml:14,17`). Both are requested at runtime on first use.
- **Uninstall goes through the system**: `disinstalla` uses `REQUEST_DELETE_PACKAGES` and opens the system confirmation; the manifest comment states nothing is removed silently (`app/src/main/AndroidManifest.xml:6-7`).
- **No broadcasts, one place for activity launches**: `scripts/check_invariants.sh` fails on `sendBroadcast` anywhere and on `startActivity` outside `platform/SystemIntents.kt` (`scripts/check_invariants.sh:49-52`).
- **Voice input asks first**: `RECORD_AUDIO` is requested at the first press of the microphone button, not in the background (`app/src/main/AndroidManifest.xml:8-9`).

Not verified: the behaviour of the notification listener service (`platform.NotificationRowsListener`, exported in the manifest at line 66) was not audited for this document.

## Security Best Practices for Users

- Keep the manufacturer's launcher enabled: it is the recovery path if Terminal Launcher fails.
- Grant notification access, contacts and calendar only if you use the commands that need them (`notifiche`, `chiama`/`sms`/chat commands, `agenda`).

## Out of Scope

The following are not considered vulnerabilities for this project:

- Social engineering attacks
- Physical attacks against the device
- Vulnerabilities in third-party dependencies already publicly disclosed (report these to the upstream maintainer)
- Anything that requires USB debugging to be enabled and the computer to be trusted by the phone

---

[Back to README](./README.md)
