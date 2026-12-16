# DoD fase 3 (alias) sull'emulatore

Eseguita il 2026-12-16 sull'AVD `terminal-launcher` (Android 15) con Terminal Launcher come Home, al posto della
prova sul telefono ("le prove falle sull'emulatore Android"). Esito osservato con `topResumedActivity`.

| Alias | Atteso | Osservato |
|---|---|---|
| `ca=camera` (app) | apre la Fotocamera | `com.android.camera2/.CameraActivity` |
| `zz=nonesiste` (app assente) | messaggio, alias conservato | `alias zz: app non installata`; `alias` lo elenca ancora |
| `web=https://example.org` | browser predefinito | selettore di sistema `ResolverActivity`: Chrome è installato in più profili, il sistema chiede quale |
| `mappa=geo:0,0?q=Roma` | app mappe | `com.google.android.apps.maps/.MapsActivity` |
| `tel1=tel:+390701234567` | compositore, nessuna chiamata | selettore di sistema fra i compositori dei profili; `dumpsys telecom` senza chiamate |
| `posta=mailto:a@b.it` | app di posta | `com.google.android.gm` (Gmail, primo avvio) |
| `nas=ssh://bonn@nas.local` | client SSH se installato | nessun client sull'AVD (`query-activities -d ssh://...`: nessuna attività): `nessuna app apre questo link` |
| `vnc1=vnc://10.0.0.5` | nessun client | `nessuna app apre questo link` |

Da provare sul telefono: Termius come gestore di `ssh://` (Q10) e la connessione con `vpn su` attiva, che
richiedono app e rete dell'utente.
