# ADR 012 - Sfondo del blocco schermo in stile terminale

Stato: accettata (T1701-T1704, fase 17, facoltativa R10, 2026-12-22). Il numero è 012 perché 007 e 009 sono riservati ad altre note (il piano parlava di 009-sfondo).

## Decisione

- Un'app non può sostituire il blocco schermo (I5: nessuna API di keyguard). Si genera invece un'immagine statica in stile terminale e la si imposta come sfondo del solo blocco schermo.
- `sfondo blocco` disegna un bitmap alla risoluzione dello schermo (`displayMetrics`, sempre in verticale: lato corto per primo) con sfondo e colori del tema attuale, JetBrains Mono, il prompt personale (`PromptFormat`) e 5 righe: `<prompt> stato`, tre righe fittizie (`schermo  bloccato` nel colore del testo, `rete     ok` e `sync     ok` nel colore `hint`, senza dati letti dal telefono), il prompt con cursore a blocco. Lo imposta con `setBitmap(bitmap, null, true, FLAG_LOCK)`.
- Non si sovrascrive uno sfondo di blocco scelto dalla persona senza conferma. Dopo ogni scrittura il launcher salva l'id che il sistema ha dato all'immagine (`lock-wallpaper.txt`); lo sfondo è "nostro" solo se `getWallpaperId(FLAG_LOCK)` è uguale a quell'id. Se non lo è (id diverso, o nessun id salvato, anche con `FLAG_LOCK = -1`) `sfondo blocco` stampa `il tuo sfondo di blocco attuale verrà sostituito e non si potrà recuperare: sfondo blocco conferma` e non scrive; `sfondo blocco conferma` scrive. Se è già il nostro, riscrive senza chiedere.
- `sfondo ripristina` fa `clear(FLAG_LOCK)` solo se lo sfondo di blocco è il nostro, e dice `torna lo sfondo della Home; quello di prima non si recupera`; altrimenti `lo sfondo di blocco non è di Terminal Launcher: non lo tocco` e non fa niente. `sfondo` da solo stampa l'uso. Con `isSetWallpaperAllowed()` falso (policy) ogni parola dice `il sistema non consente di cambiare lo sfondo`.
- Disegno e `setBitmap` girano fuori dal thread principale (`UiEffect.Background`, `TerminalViewModel` li esegue su `Dispatchers.Default` e stampa la risposta quando finiscono). Un `OutOfMemoryError` o un `IOException`/`SecurityException` diventano `impossibile impostare lo sfondo del blocco schermo`; il bitmap è riciclato in ogni caso.
- Permesso `SET_WALLPAPER` (normale, concesso all'installazione, nessun dialogo), in manifest e in `scripts/allowed_permissions.txt`.
- I5: `WallpaperManager` compare solo in `platform/LockWallpaper.kt`, controllato da `scripts/check_invariants.sh` (prova rossa in `test_check_invariants.sh`).
- Posizione: il blocco sta fra il 68% e l'85% dell'altezza (`core/LockScreenArt.kt`). L'orologio grande del blocco finisce al 65% e l'icona di sblocco inizia all'86% (misurato, vedi sotto): la regola del piano "metà bassa" da sola (50%) finirebbe sotto l'orologio.
- Limite noto: l'immagine è fissa, quindi `{ora}` nel prompt mostra l'ora del momento in cui si lancia `sfondo blocco`; un cambio di tema o di prompt non la aggiorna finché non si rilancia il comando.

## Prova (T1701, AVD 35, `terminal-launcher`)

| Fatto | BASIS |
|---|---|
| `isSetWallpaperAllowed` = true, `SET_WALLPAPER` concesso senza dialogo | measured |
| Prima: `getWallpaperId(FLAG_SYSTEM)=2`, `FLAG_LOCK=-1` (il blocco segue la Home) | measured |
| `setBitmap(..., FLAG_LOCK)` restituisce un id nuovo (3); `FLAG_SYSTEM` resta 2, `FLAG_LOCK=3` | measured |
| Seconda prova con Home verde e blocco rosso: il blocco mostra il rosso, la Home resta verde (`prova-blocco-rosso-home-verde.png`) | measured |
| `clear(FLAG_LOCK)`: `FLAG_LOCK` torna `-1`, il blocco mostra di nuovo la Home verde (`prova-dopo-clear.png`): l'immagine della Home non viene toccata | measured |
| `clear(FLAG_LOCK)` però cambia l'id di sistema (2 → 4, 5 → 7): dopo `sfondo ripristina` `FLAG_SYSTEM` non è uguale a prima, anche se l'immagine sì. Il test strumentato asserisce l'uguaglianza solo dopo `sfondo blocco` | measured |
| `getWallpaperFile(FLAG_LOCK)` lancia `SecurityException` (serve `READ_EXTERNAL_STORAGE`, non concedibile): lo sfondo di blocco precedente non si legge, quindi non si può salvare e ripristinare (A23). Se ne aveva uno proprio, `sfondo ripristina` lo perde | measured |
| Sull'AVD il blocco schermo è disattivato (`locksettings get-disabled` true): per le prove `locksettings set-disabled false`, poi di nuovo `true` | measured |
| Orologio del blocco: due righe grandi, dal 31% al 65% dell'altezza; icona di sblocco dall'86%; con notifiche l'orologio diventa piccolo e va in alto (non provato) | measured per il caso senza notifiche, unknown con notifiche |

## Revisione (2026-12-22)

La review ha chiesto conferma prima di sovrascrivere, ripristino solo del proprio sfondo e lavoro fuori dal main thread: tutto sopra. Conseguenza voluta: sul telefono, al primo `sfondo blocco`, la conferma compare anche se il blocco seguiva semplicemente la Home (`FLAG_LOCK = -1`), perché `getWallpaperFile(FLAG_LOCK)` non è leggibile e da fuori non si distingue "segue la Home" da "scelto dalla persona" su ogni produttore (unknown su telefono reale). L'avviso sarebbe in quel caso più prudente del necessario.

## Screenshot del blocco con i tre temi (T1704)

Prodotti con `sfondo blocco` dal launcher, poi `KEYCODE_SLEEP`/`KEYCODE_WAKEUP` e `screencap`. Testo leggibile, tutto sotto l'orologio e sopra l'icona di sblocco; il prompt con host lungo (`sdk-gphone64-x86-64`) riempie la larghezza, il testo si riduce per starci.

- `012-sfondo/lock-verde.png`
- `012-sfondo/lock-ambra.png`
- `012-sfondo/lock-mono.png`

## Rollback

`sfondo ripristina`, poi revert del commit.
