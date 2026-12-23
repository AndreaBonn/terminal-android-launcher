# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-23

First public release.

### Added

- Numbered, tappable lists for `ls`, `cronologia`, `fav`, `notifiche`, contacts and widgets; `apri <n>` opens app n of the full `ls` list.
- Subcommand and argument chips with completion for every command with subcommands (`widget`, `tema`, `vpn`, `profilo`, `notifiche`, `sfondo` and more).
- A command typed without its argument shows a menu of the current items and actions instead of an error.
- `widget aggiungi` lists installed widgets grouped by app with readable names; add a widget by tapping it or with `widget aggiungi <n>`.
- Widget page with an `[+ aggiungi]` row, long press on a widget to remove it, and a TalkBack action for the same.
- Hold-to-talk voice input; commands that change or delete something still wait for Enter.
- Apache-2.0 license.

### Fixed

- The buttons next to the command line no longer cover the typed text; long input wraps under the prompt.
- Notification ranking fields that need Android 12 are no longer read on older versions.

[1.0.0]: https://github.com/AndreaBonn/terminal-android-launcher/releases/tag/v1.0.0
