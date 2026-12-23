<div align="center">

[![CI](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml/badge.svg)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![Tests](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/AndreaBonn/terminal-android-launcher/main/badges/test-badge.json)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![Coverage](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/AndreaBonn/terminal-android-launcher/main/badges/coverage-badge.json)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![Android Lint](https://img.shields.io/badge/lint-Android%20Lint-3DDC84?logo=android&logoColor=white)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Security policy](https://img.shields.io/badge/security-policy-brightgreen.svg)](./SECURITY.md)

</div>

**English** | [Italiano](./README.it.md)

# Terminal Launcher

An Android Home app that looks like a terminal: you type the name of an app and it opens. Text only, no icons to hunt for, and no INTERNET permission.

![Terminal Launcher on the Android emulator: the list printed by the widget aggiungi command, with numbered rows grouped by app, and command chips above the prompt](./docs/assets/widget-add-list.png)

The screenshot was taken on the Android emulator (AVD `terminal-launcher`, Android 15). The interface and the command words are in Italian.

## In your first minute

Once Terminal Launcher is your Home app (see [Installation](#installation)), the Home button shows a prompt.

1. Type part of an app name, for example `cam`. The grey ghost text completes it; the buttons above the prompt suggest commands and apps. Tap one, or press Enter.
2. Type `ls` to print every app as a numbered list. Tap a row to open that app, or type `apri 3` to open number 3.
3. Type a command with nothing after it, for example `tema` or `sfondo`. Instead of an error you get a menu of what you can do next. Tap a row.
4. Type `aiuto` for the list of commands, or `aiuto widget` for one command with examples.

Rows that only show something (open an app, print a list) run as soon as you tap them. Rows that change or delete something (`widget rimuovi 2`, `rm alert 2`, `disinstalla`) put the command in the prompt and wait for Enter.

Widgets: `widget` opens the widget page, which has a `[+ aggiungi]` row. `widget aggiungi` prints the installable widgets grouped by app; tap one, or type `widget aggiungi 3`. To remove one, press and hold it on the widget page, then tap `[rimuovi]`; the command is placed in the prompt and runs when you press Enter.

## Before you start: the way back

The manufacturer's launcher stays installed and enabled. Do not disable or hide it: it is the way out if Terminal Launcher does not start.

- On the phone: notification shade > Settings > Apps > Default apps > Home app, then choose the previous launcher.
- From a PC with the phone connected: `make home` opens that same page, `make uninstall` removes Terminal Launcher and Android falls back to the manufacturer launcher.

## Features

- Opens apps by name, with tolerance for typos (`apri <app>`, or just the name).
- Numbered, tappable lists: `ls`, `cronologia`, `fav`, `notifiche`, contacts, widgets.
- Subcommand chips and ghost-text completion for commands with subcommands (`widget`, `tema`, `vpn`, `profilo`, `notifiche`, and more).
- Calls, messages and chats from the prompt (`chiama`, `sms`, `whatsapp`, `telegram`, `signal`) and draft emails (`gmail`, `protonmail`, `outlook`). They open the dialer, the message or the draft; nothing is sent or dialled for you.
- `agenda` (next 48 hours), `timer`, `sveglia`, `calc`, `naviga`, `cerca`, `sysinfo`.
- Widget page, work profile and private space controls, themes (`verde`, `ambra`, `mono`), custom prompt, aliases, lock-screen wallpaper in terminal style.
- Hold-to-talk microphone button for voice input. Commands that change or delete something wait for Enter even when spoken.

The full command list, with usage and examples, is in the app (`aiuto`) and in [HelpTable.kt](./app/src/main/kotlin/com/github/terminallauncher/core/HelpTable.kt).

## Tech stack

- Kotlin, Jetpack Compose, Gradle (Android Gradle Plugin with the Kotlin Compose plugin)
- `minSdk` 26 (Android 8.0), `targetSdk` and `compileSdk` 37, Java 17 source and target compatibility
- Unit tests with JUnit on the JVM, instrumented tests on the emulator

## Architecture

The code under `app/src/main/kotlin/com/github/terminallauncher/` has three layers:

- `core/`: pure Kotlin, no `android.*` imports. Command parser, command table, completion, help, history, themes.
- `platform/`: everything that talks to Android (launcher apps, intents, files, contacts, notifications).
- `ui/`: Compose screens.

## Prerequisites

- Android 8.0 (API 26) or later on the phone
- JDK 17 or later
- Android SDK with platform 37
- `adb` and a phone with USB debugging enabled, or an emulator

## Installation

1. On the phone enable Developer options > USB debugging, connect the cable and accept the adb RSA fingerprint.
2. `make install` builds the debug APK and installs it.
3. `make home` opens the "Home app" page: choose Terminal Launcher.
4. `make home-status` prints the activity that answers the Home button. It must be `com.github.terminallauncher/.MainActivity`.

After the first install, try the gestures (Home, Back, Recents, notification shade, quick settings) and fill in [docs/non-regressione.md](./docs/non-regressione.md). A red entry blocks daily use until it is understood.

With a phone and an emulator attached together, pick the device with `ANDROID_SERIAL=<serial> make ...`.

## Running locally

| Command | What it does |
|---|---|
| `make setup` | builds the debug APK |
| `make test` | JVM tests of the core |
| `make lint` | file size limits, Android lint and the invariants check (`scripts/check_invariants.sh`) |
| `make limits` | no Kotlin file over 300 lines |
| `make perms` | permissions of the merged manifest; fails on anything not listed in `scripts/allowed_permissions.txt` |
| `make crashes` | launcher crashes recorded by the phone, expected 0 |
| `make release` | signed release APK copied to `dist/` (needs the `TL_KEYSTORE_*` and `TL_KEY_*` Gradle properties) |
| `make install`, `make uninstall`, `make home`, `make home-status` | install and Home selection |

Instrumented tests run with `./gradlew connectedDebugAndroidTest` against a running emulator.

## Repository structure

```text
app/src/main/       launcher code (core, platform, ui) and the manifest
app/src/test/       JVM tests of the core
app/src/androidTest/ instrumented tests for the emulator
scripts/            invariants, size limits and permission checks
docs/               phone notes, product analysis, ADRs, activity report
docs/adr/           one decision record per feature (profiles, widgets, contacts, notifications...)
docs/assets/        images used by this README
specs/              spec, plan and tasks of the usable-commands work
```

## Testing

JUnit tests on the JVM live in `app/src/test/` and run with `make test`. Instrumented tests live in `app/src/androidTest/` and run on the emulator with `./gradlew connectedDebugAndroidTest`. `make lint` also runs `scripts/check_invariants.sh`, which fails if the launcher calls `sendBroadcast` anywhere, or `startActivity` outside `platform/SystemIntents.kt` (the script has its own test, `scripts/test_check_invariants.sh`).

## Security

Terminal Launcher declares no INTERNET permission. To report a vulnerability, see [SECURITY.md](./SECURITY.md).

## License

Released under the [Apache License 2.0](LICENSE). The libraries the app ships with (AndroidX, Jetpack Compose, kotlinx.coroutines) use the same license.

## Support the project

Terminal Launcher is free to use. If it helps you and you want to give something back, you can leave a tip via PayPal. The amount is up to you and it is entirely optional.

<div align="center">

[![Donate with PayPal](https://img.shields.io/badge/Donate-PayPal-00457C?logo=paypal&logoColor=white&style=for-the-badge)](https://paypal.me/AndreaBonacci19)

</div>
