# Non regressione sull'emulatore (sostituto della prova sul telefono)

Eseguita il 2026-12-16 su AVD `terminal-launcher` (`sdk_gphone64_x86_64`, Android 15, API 35, navigazione a
gesti `navigation_mode=2`), con Terminal Launcher come Home (`cmd role add-role-holder android.app.role.HOME`).
Ogni esito è osservato con `dumpsys window` (`mCurrentFocus`) o `dumpsys activity activities`
(`topResumedActivity`) dopo il comando indicato. Non sostituisce `docs/non-regressione.md` sul telefono: le voci
segnate "non provabile" restano da fare lì.

| Voce | Comando | Esito | Osservato |
|---|---|---|---|
| Tasto Home torna al terminale | `input keyevent KEYCODE_HOME` | verde | focus su `terminallauncher/.MainActivity` |
| Indietro dentro un'app | Impostazioni aperte, `KEYCODE_BACK` | verde | torna al terminale |
| Indietro sul terminale | `KEYCODE_BACK` | verde | il terminale resta in primo piano |
| Gesto su dal bordo inferiore dentro un'app | `input swipe 540 2390 540 1400 150` da Impostazioni | verde | torna al terminale |
| App recenti | `KEYCODE_APP_SWITCH` | verde | `com.android.quickstep.RecentsActivity` del launcher di sistema |
| Tendina delle notifiche | `cmd statusbar expand-notifications` | verde | finestra `NotificationShade` |
| Impostazioni rapide | `cmd statusbar expand-settings` | verde | finestra `NotificationShade` |
| Assistente | `KEYCODE_ASSIST` | verde | finestra `VoiceInteractionSession` |
| Doppia pressione del tasto di accensione | `KEYCODE_POWER` ×2 | verde | `com.android.camera2/.CameraActivity` in primo piano |
| Dopo un riavvio la Home è Terminal Launcher | `adb reboot` | verde | focus sul terminale a boot completato |
| Sblocco con impronta, volto, PIN | - | non provabile | nessuna biometria configurata sull'AVD |
| App bancaria con la sua autenticazione | - | non provabile | nessuna app bancaria sull'AVD |
| Notifiche e risposta rapida in schermata di blocco | - | non provabile | nessuna sorgente di notifiche configurata |
| Chiamata in arrivo a schermo bloccato | - | non provata | possibile con `adb emu gsm call`, rimandata al telefono |

Nota: dopo la doppia pressione è comparso un dialogo "Application Error: com.google.android.gms", un crash di
Google Play Services dell'immagine dell'emulatore, non del launcher (`make crashes` invariato).

## Modello e versione del dispositivo di prova

`adb shell getprop ro.product.model` = `sdk_gphone64_x86_64`, `ro.build.version.release` = `15`. Il telefono
dell'utente (Pixel 8 Pro, Android 17) resta da confermare in `docs/telefono.md`.
