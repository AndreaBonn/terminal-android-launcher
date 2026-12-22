# Task: usable-commands

Dettaglio, file e `verify` di ogni task in `plan.md` § Sub-task. Ogni verify androidTest gira con `ANDROID_SERIAL=emulator-5554`.

## Fase 1: tabella e chip dei sottocomandi di widget

- [x] T100 Golden di caratterizzazione del parser (CommandParseGoldenTest), verde su 6c1e52a, bloccato | req: R1 | par: ok | rollback: revert
- [x] T101 Tipi della tabella CommandSpec/ArgNode/ValueSource con test di forma (contratto) | req: R1 | par: contratto | rollback: revert
- [x] T102 Voce widget in CommandTable, CommandParser la usa per le parole in tabella | req: R1 | dip: T100, T101 | par: seq | rollback: revert
- [x] T103 Completer legge la tabella: chip aggiungi/rimuovi/pulisci dopo "widget ", replaceWord conserva il comando | req: R2 | dip: T102 | par: ok | rollback: revert
- [x] T104 Sinossi dell'aiuto di widget dalla tabella, test ogni parola in pagina | req: R1, R14 | dip: T102 | par: ok | rollback: revert
- [x] T105 ViewModel: chip dopo "widget ", tocco su aggiungi riempie il prompt senza eseguire | req: R2 | dip: T103 | par: ok | rollback: revert

## Fase 2: lista widget chiara, numerata, toccabile

- [x] T110 Estrarre InputAssist da TerminalViewModel (<= 220 righe), comportamento invariato | req: R5 | par: ok | rollback: revert
- [x] T111 WidgetProvider con appLabel e cells, calcolati in AndroidWidgetHost (test AVD) (Sera: default, formula delle celle verificata sulla documentazione Android prima di usarla) | req: R4 | par: ok | rollback: revert
- [x] T112 WidgetCatalog: ordine, gruppi per app, numeri, misura solo sui duplicati | req: R4, R6, R7 | dip: T111 | par: ok | rollback: revert
- [x] T113 LineAction su TerminalLine, regola TapRun (D8), NumberedRows (contratto) (Sera: D8 sì, regola separata TapRun, la voce resta com'è) | req: R5, R13 | par: contratto | rollback: revert
- [x] T114 Righe con azione cliccabili in Scrollback, Role.Button, label, altezza D10 (test AVD) (Sera: D10 sì, almeno 44 dp sulle righe con azione) | req: R5 | dip: T110, T113 | par: seq | rollback: revert
- [x] T115 "widget aggiungi" stampa l'elenco raggruppato, numerato, con riga guida e azioni | req: R4, R5 | dip: T112, T113 | par: seq | rollback: revert
- [x] T116 "widget aggiungi <n>" per posizione, risposta che nomina il widget, fuori intervallo con 1-N | req: R6, R15 | dip: T115, T102 | par: seq | rollback: revert
- [x] T117 Nome ambiguo o sconosciuto -> elenco dei candidati con i numeri completi, via i nomi di classe | req: R7 | dip: T116 | par: seq | rollback: revert
- [x] T118 Percorso reale AVD: tocco su una riga dell'elenco apre il bind o aggiunge il widget | req: R4, R5, R6 | dip: T114, T117 | par: seq | rollback: revert

## Fase 3: valori dinamici e menu di widget

- [x] T120 CompletionSources al posto dei parametri di Completer.complete | req: R3 | dip: T110 | par: ok | rollback: revert
- [x] T121 Chip dei widget filtrati dopo "widget aggiungi " | req: R3 | dip: T120, T112 | par: seq | rollback: revert
- [x] T122 Chip "1 Meteo" dopo "widget rimuovi ", tocco riempie senza eseguire | req: R3 | dip: T121 | par: seq | rollback: revert
- [x] T123 "widget rimuovi" nudo -> pannello numerato, vuoto -> [+ aggiungi] | req: R8, R9 | dip: T113, T102 | par: ok | rollback: revert

## Fase 4: pagina widget

- [x] T130 Spike AVD: pressione lunga su contenitore Compose vs AppWidgetHostView intercettata, tocco breve al widget (Sera: D9 sì, se lo spike fallisce si fa T133) | req: R11 | par: ok | rollback: revert
- [x] T131 Riga [+ aggiungi] sempre presente sulla pagina widget, porta all'elenco | req: R10 | dip: T114, T115 | par: ok | rollback: revert
- [x] T132 Pressione lunga -> [rimuovi], tocco -> "widget rimuovi <n>" nel prompt, tocco breve al widget | req: R11 | dip: T130, T131 | par: seq | rollback: revert
- [x] T133 Non necessaria: lo spike T130 e T132 hanno misurato che la pressione lunga funziona anche nel pannello scorrevole (Sera: D9 sì): riga "1  Meteo  [rimuovi]" sopra ogni widget | req: R11 | dip: T130 | par: seq | rollback: revert

## Fase 5: migrazione degli altri comandi

- [x] T140 CommandMenu: menu O3 generato dalla tabella | req: R9 | dip: T101, T113 | par: ok | rollback: revert
- [x] T141 Lotto A in tabella: tema (menu numerato), avvio, privato | req: R9, R12, R13 | dip: T140 | par: seq | rollback: revert
- [x] T142 Lotto B in tabella: vpn, profilo a due livelli, sfondo (menu) | req: R9, R12 | dip: T141 | par: seq | rollback: revert
- [x] T143 Lotto C in tabella: cronologia (con history clear), rm (menu), notifiche | req: R9, R12 | dip: T142 | par: seq | rollback: revert
- [x] T144 Lotto D in tabella: aiuto <comando>, impostazioni <pagina> | req: R12 | dip: T143 | par: seq | rollback: revert
- [x] T145 Comandi ad argomento libero nudi -> menu invece di errore, APP_ARGUMENT_COMMANDS dalla tabella | req: R9 | dip: T144 | par: seq | rollback: revert
- [x] T146 Contract: via costanti dei sottocomandi e mappa vecchia, sinossi tutte dalla tabella, nota d'aiuto sui tocchi | req: R1, R14 | dip: T141, T142, T143, T144, T145 | par: seq | rollback: revert

## Fase 6: liste numerate ovunque

- [x] T150 Test AVD che fissa l'icona sulle righe della lista app (I9), verde su HEAD | req: R13 | par: ok | rollback: revert
- [x] T151 app/ls numerata con azione "apri <etichetta>", icona conservata (Sera: D11, l'utente vuole apri 3 nella lista ls: vedi T157) | req: R13, R5 | dip: T150, T114 | par: ok | rollback: revert
- [x] T152 cronologia e fav con azione per riga secondo TapRun | req: R13, R5 | dip: T113, T151 | par: seq | rollback: revert
- [x] T153 notifiche (parte) e rm alert (nel prompt) con NumberedRows | req: R13, R5 | dip: T113 | par: ok | rollback: revert
- [x] T154 Numeri e indirizzi di un contatto come righe "<cmd> <nome> <n>" | req: R13, R5 | dip: T113 | par: ok | rollback: revert
- [x] T155 agenda numerata senza azione | req: R13 | dip: T113 | par: ok | rollback: revert
- [x] T156 Click-through AVD di una riga per lista e TalkBack su una riga | req: R5, R13, R15 | dip: T151, T152, T153, T154, T155 | par: seq | rollback: revert
- [x] T157 "apri <n>" apre l'app numero n della lista completa di ls; ls filtrato mostra i numeri della lista completa; un'app che si chiama esattamente come il numero vince sul numero (Sera: D11 "apri 3 nella lista ls mi piace"; default, numeri della lista completa come R7) | req: R16 | dip: T151 | par: seq | rollback: revert

## Difetti trovati durante la notte

- [?] B1 Lo scrollToItem dello scrollback (ui/TerminalScreen.kt:131) a volte fa cadere i test con "performMeasureAndLayout called during measure layout" (visto in WidgetPaneTest e WidgetListScreenTest) (Q: non riprodotto in 4 varianti di stress: si cattura lo stack trace con più run della suite completa, o si chiude come non riproducibile?) | req: R5 | rollback: revert

## Documentazione

- [x] T170 Documentazione del repo con la skill repo-readme-generator (README, SECURITY, LICENSE secondo la skill, diagrammi, screenshot dall'emulatore), solo file locali: niente push né modifiche a GitHub (Sera: richiesta dell'utente "Al termine di questo piano, metti anche la creazione della documentazione del repo secondo le direttive di /repo-readme-generator") | req: - | dip: T146, T156 | rollback: revert

## Esito di /analyze (2026-12-23)

- [?] A2 R14 chiede che nessuna parola di sottocomando resti in HelpTable, ma gli esempi d'aiuto le contengono (core/HelpTable.kt:131) (Q: restringere R14 alle sole sinossi, generare anche gli esempi dalla tabella, o dichiarare lo scarto?) | req: R14
- [?] A3 L'azione TalkBack "rimuovi widget" (ui/WidgetPane.kt:71, testata) non è in R11 (Q: aggiungerla a R11, toglierla, o lasciarla fuori spec?) | req: R11
- [?] A5 `apri <n>`: un alias esatto vince sul numero (core/Dispatch.kt:95), R16 nomina solo l'app (Q: scrivere in R16 che alias e app esatti vincono, o far vincere solo l'app?) | req: R16

- [?] L1 Licenza del repository: README e README.it hanno un segnaposto (Q: MIT, Apache-2.0, GPL-3.0 o nessuna licenza per ora?) | req: -

## Verifica sul telefono

- [?] T160 Prova sul telefono: chip, liste toccabili, apri 3, pagina widget e pressione lunga (Q: la può fare solo l'utente, con la release installata) (Sera: default, voce [?] per la prova sul telefono) | req: R2, R4, R5, R11, R13 | dip: T156, T157, T132
