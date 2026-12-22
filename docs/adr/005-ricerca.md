# ADR 005 - Ricerca web con `cerca`

Stato: accettata (T1201, 2026-12-22); righe "telefono" da compilare in T1201b

## Chi risponde agli intent di ricerca

| Fatto | Fonte | BASIS |
|---|---|---|
| `ACTION_WEB_SEARCH` ha un solo gestore sull'AVD: `com.google.android.googlequicksearchbox/com.google.android.search.core.google.GoogleSearch` (app Google), nessun browser | `adb shell cmd package query-activities -a android.intent.action.WEB_SEARCH`, AVD `terminal-launcher` API 35 Play Store | measured |
| `am start -a android.intent.action.WEB_SEARCH -e query test` porta in primo piano l'app Google (`GoogleAppActivity`), non Chrome | `am start -W` + `dumpsys activity activities` (`topResumedActivity`) | measured |
| `ACTION_VIEW` su `https://...` con `BROWSABLE` si risolve sul browser predefinito (`com.android.chrome/...IntentDispatcher`) senza chooser | `cmd package resolve-activity -a android.intent.action.VIEW -d https://example.com -c android.intent.category.BROWSABLE`; `am start` apre Chrome | measured |
| Un'app non può leggere quale motore di ricerca è impostato nel browser | nessuna API pubblica in `android.jar`; il motore è una preferenza interna di Chrome | inferred |
| Sul Pixel 8 Pro: gestore di `WEB_SEARCH` e browser predefinito | T1201b | unknown |

## Decisione

`cerca <testo>` apre il **browser predefinito** con `ACTION_VIEW` su
`https://www.google.com/search?q=<testo codificato>`, in `platform/SystemIntents.kt` (I4).

- Perché: la richiesta dell'utente era "deve aprirsi con app browser predefinita"; `ACTION_WEB_SEARCH` sull'AVD
  apre l'app Google e non il browser, quindi la contraddice. Google è il motore predefinito di Chrome e di Android.
- Scartata: `ACTION_WEB_SEARCH` come primo tentativo (apre l'app Google, non il browser); motore diverso da Google
  (nessuna indicazione dell'utente).
- Reversibile: il motore è una costante; se l'utente ne vuole un altro, si cambia una riga.

## naviga

| Fatto | Fonte | BASIS |
|---|---|---|
| `geo:0,0?q=test` ha un solo gestore sull'AVD: `com.google.android.apps.maps/com.google.android.maps.MapsActivity` (Google Maps) | `adb shell cmd package query-activities -a android.intent.action.VIEW -d 'geo:0,0?q=test'` | measured |
| `google.navigation:q=test` ha lo stesso gestore (`MapsActivity`, Google Maps) | `query-activities -a android.intent.action.VIEW -d 'google.navigation:q=test'` | measured |
| `naviga milano` dal terminale porta in primo piano `com.google.android.apps.maps/.MapsActivity` | `dumpsys activity activities`, `topResumedActivity` | measured |
| Sul Pixel 8 Pro: gestore di `geo:` | T1201b | unknown |

Decisione: `naviga <luogo>` controlla il gestore predefinito di `geo:`; se è Google Maps usa
`google.navigation:q=<luogo>`, altrimenti `geo:0,0?q=<luogo>`; nessuna app, `nessuna app mappe`.
