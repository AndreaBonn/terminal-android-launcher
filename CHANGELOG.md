# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [1.1.1] - 2026-12-23

### Fixed

- The block cursor is drawn where the caret is, so you can tap inside the command and edit it in the middle; before it always sat at the end of the line.
- A command brought back with `[↑]`, a completion or a chip puts the caret at the end, like a shell.

## [1.1.0] - 2026-12-23

### Added

- Widget page as a 4x5 grid like the stock launcher: each widget takes width x height cells and narrow widgets sit side by side.
- Choose the size when adding a widget: `widget aggiungi <n>` lists the sizes the widget allows, default first; `widget dimensione <n> <LxA>` changes it later.
- More than one widget page: a new widget goes to the first page with room, `widget sposta <n> <pagina>` moves it, empty pages disappear; swipe between pages with a dot indicator.
- Long press on a widget offers `[dimensione]`, `[sposta]` and `[rimuovi]`, also as TalkBack actions.
- `widget stato` prints how many widgets and pages are saved and the file format.
- `[↑]` button next to the command line: each tap brings back an older command.
- Microphone icon on the voice button instead of `[mic]`.

### Changed

- `widget rimuovi` and the other widget commands name the widget in their reply, since numbers shift when widgets move.

### Fixed

- A rare crash of the screen layout when the terminal scrolled while the pages were being measured.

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

[1.1.1]: https://github.com/AndreaBonn/terminal-android-launcher/releases/tag/v1.1.1
[1.1.0]: https://github.com/AndreaBonn/terminal-android-launcher/releases/tag/v1.1.0
[1.0.0]: https://github.com/AndreaBonn/terminal-android-launcher/releases/tag/v1.0.0
