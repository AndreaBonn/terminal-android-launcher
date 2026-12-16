# DoD fase 1 sull'emulatore

Eseguita il 2026-12-16 su AVD `terminal-launcher` (Android 15, API 35) con Terminal Launcher come Home, un
profilo di lavoro e uno Spazio privato di prova. Sostituisce la prova sul telefono per scelta dell'utente
("le prove falle sull'emulatore Android"); le voci che l'emulatore non può mostrare sono segnate.

| Voce DoD | Esito | Evidenza |
|---|---|---|
| Home mostra il terminale con prompt e tastiera aperta; Indietro non chiude | verde | `mInputShown=true` dopo Home, anche dopo aver chiuso la tastiera (B3, `KeyboardOnHomeTest`); `TerminalScreenTest` |
| `app` elenca le app di tutti i profili, marcate; conteggio del principale = `query-activities` | verde | `AppCatalogTest`, `ProfilesTest` |
| App di sistema: telefono, fotocamera, play store | verde | dal terminale `phone`, `camera`, `play store` portano in primo piano Dialer, Camera, Play Store (etichette inglesi dell'AVD) |
| Stesso intent del launcher di sistema | verde | `AppLauncherTest`: `startMainActivity` con bounds e opzioni nulli; `chrome` apre Chrome |
| App protetta (banca) con la sua impronta | non provabile | nessuna app bancaria né biometria sull'AVD |
| Nessuna interferenza con blocco schermo | verde | spegnimento, riaccensione, sblocco a scorrimento: focus sul terminale, nessun passaggio aggiunto |
| `profilo lavoro pausa/riprendi`, `privato apri/chiudi` | verde | `ProfilesTest` (Spazio privato senza PIN: il ramo "il sistema chiede lo sblocco" resta da vedere sul telefono) |
| `info`, `disinstalla`, `impostazioni <pagina>` | verde | `SystemIntentsTest` |
| `calc` elenca due app, `calcolatrice` apre | verde | `AppMatcherDoneTest`, `TerminalLaunchTest` (l'AVD non ha la Calcolatrice: verificato sul nucleo) |
| `chorme` propone Chrome; `xyz` → `app non trovata: xyz` | verde | sull'AVD `chorme` elenca Chrome, Chrome [lavoro], Chrome [privato] senza aprire; `xyz` stampa l'errore |
| App installata o tolta entro 2 s nei suggerimenti | verde | `AppCatalogTest` |
| Cronologia con frecce e chip, scrollback 500 righe, `pulisci` | verde | `SuggestionsTest` (B2), `HistoryTest`, `ScrollbackTest`, `TerminalLaunchTest` |
| `aiuto sistema` | verde | `HelpTest` e schermata osservata |

Difetti trovati e corretti durante questa verifica: B1 (`calc` non elencava Calendario), B2 (nessun chip di
cronologia), B3 (Home non riapriva la tastiera chiusa con Indietro), B4 (icone delle barre di sistema scure
sul fondo scuro).
