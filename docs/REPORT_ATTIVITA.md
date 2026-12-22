# Report attività

## 2026-12-16 - Audit dei test e rimedio completo (O3)

Branch `chore/test-audit`, non committato. Report dell'audit in `assets/test-audit-2026-12-16.md` (fuori da git).

**Fatto**
- Audit: 24 finding sulla qualità dei test, 10 mutanti iniziali (7 sopravvissuti), 9 domande su possibili
  difetti e divergenze dalla specifica.
- Rimedio su tutti i finding: test nuovi e più stretti in JVM e su emulatore, ogni finding verificato con un
  mutante eseguito in una copia del repo (31 mutanti su 31 uccisi, uno dopo aver stretto il test).
- Codice morto rimosso: `WidgetBoard.keepOnly`, `CommandNames.RESERVED`, il secondo controllo password
  ridondante in `AliasBook.hasPassword`.
- Copertura dei test strumentati abilitata (`enableAndroidTestCoverage`); test strumentati resi indipendenti
  dal dispositivo e con ripristino di ruolo HOME, utenti, batteria e tema; causa del test instabile di
  `StatusSourceTest` trovata nel test (collector registrato durante il broadcast).
- `scripts/check_invariants.sh` più rigoroso (I1 esatto, `startShortcut`, `startIntentSender`) con un test.

**Verifica**: 294 test JVM e 58 test strumentati verdi, 0 saltati; copertura combinata righe 90,7% -> 94,9%,
rami (stima per difetto) 78,3% -> 87,4%; `core/` 98,7% righe e 96,2% rami. Review del diff con `code-reviewer`,
finding medi e bassi corretti.

**Correzioni decise dall'utente**
- Q1: il tocco su un suggerimento con spazi iniziali (` info chr`) non perde più il comando.
- Q3: gli id di widget che il pannello non usa non vengono più cancellati da soli (con widgets.json danneggiato
  si perdevano tutti i widget): il terminale li segnala una volta e `widget pulisci` li elimina.
- Q9: `sc` con un nome che corrisponde a più app elenca le app fra cui scegliere.
- Q2 e Q10: tenuti i testi del codice, più informativi; `assets/plan.md` allineato e testi fissati nei test.

## 2026-12-16 - Notte: implementazione del piano v1 (fasi 1-7)

Branch `plan-development`, commit atomici, prove sull'emulatore `terminal-launcher` (Android 15) al posto del
telefono per scelta dell'utente.

**Fatto**
- Fase 1, nucleo terminale: launcher Home installabile, catalogo di tutte le app di tutti i profili (lavoro,
  Spazio privato, clone), lancio con il solo `startMainActivity`, `info`, `disinstalla`, `impostazioni`,
  `profilo`, `privato`, completamento, cronologia, `aiuto sistema`, Makefile con controllo degli invarianti.
- Fase 2, personalizzazione: JetBrains Mono, temi `verde`/`ambra`/`mono` in OKLCH con contrasto misurato,
  `prompt`, cursore a blocco, effetto di avvio, stati e gate visivo con render a 375 e 1280 dp.
- Fase 3, alias verso app e link con validazione degli schemi pericolosi e delle password negli URI.
- Fase 4, riga di stato con ora, data e batteria.
- Fase 5, scorciatoie delle app (`sc`).
- Fase 6, widget in un pannello comprimibile, con consenso e configurazione di sistema.
- Fase 7, `vpn su`/`giu`/`nord` verso Tailscale e NordVPN, senza permessi nuovi.
- Quattro review di fine fase con `code-reviewer`: i finding sono stati corretti come voci B del piano, con
  test che falliscono prima della correzione.

**Verifica**: 204 test JVM e 44 test strumentati verdi sull'AVD; `make lint`, `limits`, `perms` verdi;
`scripts/check_rotation_catalog.sh` verde (controllo di regressione di B5 su dispositivo).

**Aperto**
- T701b e T703: prova di Tailscale e NordVPN, assenti sull'emulatore.
- Voci verificabili solo sul telefono, elencate nei verbali `docs/dod-fase*-emulatore.md`.

## 2026-12-16 - Dopo la risposta del mattino

- B5 (risposta Q1 A): il catalogo delle app ora appartiene all'Application; riprodotto il difetto con una
  rotazione sull'emulatore, corretto, e lasciato come controllo `scripts/check_rotation_catalog.sh`.
- Trovati e corretti durante la verifica: istanze multiple dell'Activity che si fermavano a vicenda il catalogo
  (conteggio degli utenti) e nessun suggerimento per nomi di app con spazi.
- T701b e T703 restano all'utente, per la prova sul telefono più avanti.


## 2026-12-16 - Macchine a stati implicite (branch `fix/state-machines`)

- Inventario di 8 macchine a stati (aggiunta di un widget, orfani del pannello, effetto di avvio, cronologia,
  visibilità del pannello, profili, contatori di ascolto, suggerimenti), ciascuna esplorata da un walk in
  ampiezza (`app/src/test/.../walk/StateWalk.kt`) che prova ogni evento in ogni stato raggiungibile e confronta
  le transizioni osservate con quelle attese dal piano. I walk restano nella suite come test.
- Corretti 7 difetti, ognuno con un test che falliva prima del fix: `widget rimuovi` cancellava l'id prima del
  salvataggio (e senza avviso se il salvataggio falliva), `widget pulisci` poteva eliminare un id ancora usato
  da widgets.json, una rimozione non salvata teneva occupato l'id di un widget mai salvato, un widget aggiunto
  restava nel pannello nascosto, `widget` su pannello vuoto non rispondeva, i suggerimenti non seguivano le app
  installate o disinstallate finché non si premeva un tasto.
- Trovato provando l'app sull'emulatore: tornando da un'altra app (impostazioni, configurazione di un widget) la
  tastiera si riapriva e copriva le righe più recenti. Ora la lista resta in fondo, a meno che l'utente stia
  leggendo righe più vecchie.

**Verifica**: 327 test JVM verdi, `make lint` verde; test strumentati verdi sull'AVD tranne, a turno,
`SharedCatalogTest` o `StatusSourceTest`, che passano 3 volte su 3 da soli (tempistica dell'emulatore, file non
toccati). Prova a mano sull'AVD: messaggio a pannello vuoto, pannello aperto dopo l'aggiunta, suggerimenti che
seguono disinstallazione e reinstallazione entro 2 s, ultima riga in vista al ritorno da `impostazioni`.

**Aperto**: decisioni D1-D3 riportate all'utente a fine giro.

## 2026-12-16 - Notte: input vocale (branch `feature/voice-input`)

- `fix/state-machines` portato su `main` in fast-forward (locale, nessun push), con la decisione D2: un widget
  che sparisce a disco pieno ora viene annunciato e il suo id resta finché widgets.json lo usa.
- Nuovo comando `voce`: dice quale riconoscimento userebbe il microfono (sul telefono, con o senza il modello
  italiano, oppure il servizio di sistema con l'avviso che l'audio può uscire dal telefono).
- Nuovo bottone `[mic]` in fondo al prompt: si tiene premuto e si parla. Un nome di app o un comando che mostra
  qualcosa parte subito; un comando che cambia qualcosa (`disinstalla`, `widget rimuovi`, `alias`...) resta nel
  prompt e aspetta Invio. Riconoscimento sul telefono per primo, servizio di sistema solo se manca.
- Permesso nuovo `RECORD_AUDIO`, chiesto al primo tocco del microfono e aggiunto all'elenco dei permessi ammessi.
- La sessione di ascolto è una macchina a stati pura con il suo walk: ogni uscita stampa un motivo, il
  microfono non resta mai aperto (rilascio, gesto annullato, uscita dal launcher, servizio che non risponde).
- La review ha trovato 9 difetti prima del commit, tutti corretti con un test rosso prima del fix (tra cui: il
  testo già scritto veniva cancellato da una riga detta a voce, un secondo dialog del permesso sopra il primo,
  la frase tagliata se il dito usciva dal bottone).

**Verifica**: 376 test JVM verdi, `make lint` e `make perms` verdi, 65 test strumentati verdi sull'AVD. Prova a
mano sull'AVD con il riconoscitore vero: dialog del permesso, download del modello italiano (56 MB), ascolto per
tutta la pressione anche con il dito fuori dal bottone, risultato vuoto annunciato.

**Aperto**: nessuna frase è stata riconosciuta davvero (l'emulatore non ha una voce da sentire); `voce` e le
prove a voce vanno fatte sul telefono (T2, T10).

## 2026-12-22/23 - Sessione sui sinonimi inglesi e notte dei comandi usabili (branch `feature/english-synonyms`, `feature/usable-commands`)

**Sessione, branch `feature/english-synonyms`**
- Riga di input: il campo ora va sotto un prompt lungo e va a capo, e i bottoni non coprono più il testo.
- Ascoltatore delle notifiche: protetto con un controllo sull'API 31, perché su Android 11 faceva cadere l'app.
- Test dell'agenda: corretto, falliva dopo le 21:00.

**Notte, branch `feature/usable-commands`** (piano `specs/usable-commands`, scelte dell'utente O1-O4, decisioni D1-D11)
- Una sola tabella dei comandi alimenta parser, chip, menu e aiuto.
- Chip per sottocomandi e valori: widget, tema, vpn, profilo, sfondo, cronologia, rm, notifiche, aiuto, impostazioni.
- Liste numerate e toccabili: `ls` con `apri <n>`, cronologia, fav, notifiche, avviso di `rm`, numeri di un contatto, agenda senza azione al tocco, elenco dei widget raggruppato per app.
- Menu per i comandi scritti senza argomenti.
- Pagina widget con `[+ aggiungi]` e pressione lunga per rimuovere (anche come azione TalkBack).
- README e SECURITY in italiano e inglese.
- Remoto `origin` aggiunto, nessun push.

**Verifica**: suite unitaria completa verde; test strumentati lanciati solo sull'AVD, mai sul telefono; `make limits` e `scripts/check_invariants.sh` verdi; ogni voce del piano passata dal `code-reviewer` prima del commit.

**Aperto**
- B1: crash intermittente dello scrollback nei test, non riprodotto, messo da parte.
- T160: prova sul telefono, solo dell'utente.
- A2, A3, A5: formulazione di R14, R11 e R16 dopo `/analyze`, in attesa di scelta.
- Licenza: nessun file `LICENSE`, la scelta spetta all'utente.
