# Gate visivo fase 2

Eseguito il 2026-12-16 sull'AVD `terminal-launcher` (Android 15), con `wm size 984x2400` (375 dp a 420 dpi) e
`wm size 3360x2100` (1280 dp). Render in `docs/screenshots/fase2/`, uno per tema e larghezza, presi prima della
correzione B11 (in quei render `ls -la` elenca ancora due app di lavoro invece di "comando non trovato").

## DIAL

Dichiarato nel piano: `launcher Home per l'utente stesso, linguaggio terminale/hacker - ENERGY 2 / RHYTHM 1 / MOTION 2`.

| Asse | Atteso | Osservato nel render |
|---|---|---|
| ENERGY 2 | colori di tema, accento solo su prompt, cursore e bordi dei chip | sì: il testo è nel colore del tema, l'accento compare solo su prompt, blocco del cursore e bordi dei chip |
| RHYTHM 1 | griglia uniforme di righe monospace | sì: solo righe JetBrains Mono, nessuna sezione diversa dalle altre |
| MOTION 2 | cursore lampeggiante ed effetto di avvio, nient'altro | sì: `CursorTest`, `BootSequenceTest`; fermi con le animazioni di sistema a 0 |

## Stati

| Stato | Esito | Evidenza |
|---|---|---|
| Input vuoto + Invio | nuova riga di prompt, nessun errore | `TerminalScreenTest.emptyEnter_addsAPromptLineWithoutError`, `StatesTest` |
| Comando sconosciuto | `comando non trovato: ls (aiuto)` | dopo B11, sull'AVD con profilo di lavoro |
| App non trovata | messaggio più `forse:` con 3 app | `StatesTest`, render (`xyzcamera` → `forse: Camera, Chrome, Messages`) |
| Testo lungo | va a capo senza tagli | pagina `aiuto` a 375 dp |

## Accessibilità

`a11y-gate` non si applica: verifica HTML renderizzato, questa è un'interfaccia Compose nativa. Al suo posto:

- contrasto misurato da `ThemesTest` su ogni tema: testo >= 7:1, accento ed errore >= 4.5:1;
- chip alti almeno 44 dp (`CHIP_MIN_HEIGHT`);
- testo in `Text` di Compose, quindi letto da TalkBack e dal dump di UI Automator (usato qui sopra).

Non verificato: TalkBack acceso, scala del carattere di sistema al 200%.

## Click-through sull'AVD

| Controllo | Esito |
|---|---|
| Chip `Settings` (tocco) | il prompt diventa `Settings` |
| Invio | Impostazioni in primo piano |
| Home | torna al terminale |
| Tab dopo `calend` | completa a `calendar` |
| Indietro due volte | il terminale resta in primo piano |
| Doppio tocco su chip unico | apre (`SuggestionsTest`) |
