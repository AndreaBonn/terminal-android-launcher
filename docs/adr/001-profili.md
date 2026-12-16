# ADR 001 - Profilo di lavoro e Spazio privato

Stato: accettata (T014, 2026-12-16)

## Contesto

Il launcher deve aprire per nome anche le app del profilo di lavoro e dello Spazio privato, e mettere in pausa o
chiudere quei profili, senza mai occuparsi dello sblocco, che resta del sistema (I5).

## API verificate

Fonte: reference ufficiale Android, consultata via context7 il 2026-12-16.

| API | Firma | Livello | Note |
|---|---|---|---|
| `LauncherApps.getProfiles()` | `List<UserHandle> getProfiles()` | 21 | Lo Spazio privato compare solo con `ACCESS_HIDDEN_PROFILES` (permesso normale) **e** ruolo `ROLE_HOME`. https://developer.android.com/reference/android/content/pm/LauncherApps#getProfiles() |
| `LauncherApps.getLauncherUserInfo(UserHandle)` | `LauncherUserInfo getLauncherUserInfo(UserHandle)` | 35 | `getUserType()` restituisce `USER_TYPE_PROFILE_MANAGED`, `_CLONE` o `_PRIVATE`; null se il profilo non è accessibile. https://developer.android.com/reference/android/content/pm/LauncherUserInfo#getUserType() |
| `UserManager.requestQuietModeEnabled(boolean, UserHandle)` | `boolean` | 28 | Il chiamante deve essere il launcher predefinito **in primo piano** (o avere `MANAGE_USERS`/`MODIFY_QUIET_MODE`). Ritorna false se serve la credenziale: il sistema mostra la sua schermata. `IllegalArgumentException` se non è un profilo, `SecurityException` se il chiamante non è valido. https://developer.android.com/reference/android/os/UserManager#requestQuietModeEnabled(boolean,%20android.os.UserHandle) |
| `UserManager.isQuietModeEnabled(UserHandle)` | `boolean` | 24 | Profilo in pausa o Spazio privato bloccato. |
| `LauncherApps.getPrivateSpaceSettingsIntent()` | `IntentSender` | 36 | Richiede `ROLE_HOME`; null se non disponibile. Livello letto da Android lint (`NewApi`), non dalla pagina di context7: su Android 15 il ripiego non esiste. |
| `Intent.ACTION_PROFILE_AVAILABLE` / `_UNAVAILABLE` / `_ADDED` / `_REMOVED` | broadcast | 35 | Solo receiver registrati a runtime; per il profilo di lavoro arrivano anche gli `ACTION_MANAGED_PROFILE_*` (API 24). |

## Decisione

- `AppCatalog` legge le app di ogni profilo di `getProfiles()`, escludendo quelli in quiet mode, e marca le
  etichette con `[lavoro]` o `[privato]`: `chrome` apre il Chrome personale (corrispondenza esatta), `chrome
  lavoro` quello di lavoro.
- Il tipo di profilo viene da `getLauncherUserInfo().userType` su Android 15+: `MANAGED` è lavoro, `PRIVATE` è lo
  Spazio privato, ogni altro tipo (clonazione delle app) è marcato `[clone]` e i comandi `profilo lavoro` non lo
  toccano. Sotto Android 15 il tipo non è pubblico: ogni profilo diverso dal principale è di lavoro e `privato`
  risponde "non disponibile su questa versione di Android".
- `profilo lavoro pausa|riprendi` e `privato apri|chiudi` chiamano `requestQuietModeEnabled`; se il sistema
  rifiuta (`SecurityException`) `privato apri` ripiega su `getPrivateSpaceSettingsIntent()`.
- L'elenco si aggiorna con i broadcast di disponibilità dei profili, registrati in `onStart` e tolti in `onStop`.

## Verifica

`ProfilesTest` sull'AVD API 35 (`terminal-launcher`) con profilo di lavoro (`pm create-user --profileOf 0
--managed lavoro`) e Spazio privato (`pm create-user --profileOf 0 --user-type
android.os.usertype.profile.PRIVATE privato`), entrambi creati senza credenziale: pausa e chiusura tolgono le
app marcate dai suggerimenti, ripresa e apertura le rimettono. BASIS: measured sull'emulatore; con un PIN sullo
Spazio privato il ramo "il sistema chiede lo sblocco" resta da osservare sul telefono.
