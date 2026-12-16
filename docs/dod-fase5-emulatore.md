# DoD fase 5 (scorciatoie) sull'emulatore

Eseguita il 2026-12-16 sull'AVD `terminal-launcher` (Android 15) con Terminal Launcher come Home, al posto della
prova sul telefono.

| Prova | Osservato |
|---|---|
| `sc chrome` (terza parte) | `1  New tab` |
| `sc settings` (sistema) | `1  Battery`, `2  Wi-Fi` |
| `sc contacts` | `1  Add contact` |
| `sc settings 1` | `com.android.settings/.Settings$PowerUsageSummaryActivity` in primo piano |
| `sc contacts add` (per nome) | editor del contatto in primo piano |
| senza ruolo Home | `ShortcutSourceTest`: nessun accesso, il comando lo spiega (`ShortcutCommandTest`) |

Non provato: una scorciatoia fissata (sull'AVD nessuna app ne ha), Termius per gli host SSH (non installato):
restano da vedere sul telefono.
