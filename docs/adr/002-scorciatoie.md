# ADR 002 - Scorciatoie delle app

Stato: accettata (T501, 2026-12-16)

## API verificate

Fonte: reference ufficiale Android consultata via context7 il 2026-12-16.

| API | Firma | Note |
|---|---|---|
| `LauncherApps.hasShortcutHostPermission()` | `boolean` | Vero solo per il launcher predefinito: senza ruolo Home le scorciatoie non si leggono. https://developer.android.com/reference/android/content/pm/LauncherApps#hasShortcutHostPermission() |
| `LauncherApps.ShortcutQuery.setQueryFlags(int)` | `ShortcutQuery` | Serve almeno un flag di match, altrimenti non torna niente: `FLAG_MATCH_DYNAMIC`, `FLAG_MATCH_MANIFEST`, `FLAG_MATCH_PINNED` (più `FLAG_MATCH_CACHED`, non usato). https://developer.android.com/reference/android/content/pm/LauncherApps.ShortcutQuery#setQueryFlags(int) |
| `LauncherApps.ShortcutQuery.setPackage(String)` | `ShortcutQuery` | Limita la query a un pacchetto. |
| `LauncherApps.getShortcuts(ShortcutQuery, UserHandle)` | `List<ShortcutInfo>` | Va chiamata per ogni profilo disponibile. |
| `ShortcutInfo.getShortLabel()`, `getLongLabel()`, `isEnabled()`, `getDisabledMessage()` | | Etichetta mostrata, stato e motivo se disattivata. |
| `LauncherApps.startShortcut(String, String, Rect, Bundle, UserHandle)` | `void` | `sourceBounds` e `startActivityOptions` possono essere null (I4: li passiamo null). Lancia `ActivityNotFoundException` (scorciatoia sparita o disattivata) e `IllegalStateException` (utente bloccato o profilo fermo). https://developer.android.com/reference/android/content/pm/LauncherApps#startShortcut(java.lang.String,%20java.lang.String,%20android.graphics.Rect,%20android.os.Bundle,%20android.os.UserHandle) |

Il ruolo Home sull'AVD si assegna con `adb shell cmd role add-role-holder android.app.role.HOME
com.github.terminallauncher 0`; dopo il comando `make home-status` stampa `com.github.terminallauncher/.MainActivity`
(osservato in T013).

## Decisione

- Le scorciatoie si leggono con i tre flag insieme, per ogni profilo non in pausa, e si aprono solo con
  `startShortcut(pacchetto, id, null, null, utente)`: nessun gate, nessun extra (I1, I4).
- Senza `hasShortcutHostPermission()` il comando `sc` spiega che serve Terminal Launcher come Home.
- Le eccezioni di `startShortcut` diventano una riga d'errore, mai un crash.
