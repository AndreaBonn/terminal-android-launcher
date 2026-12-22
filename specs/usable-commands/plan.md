# Piano: usable-commands

## Obiettivo

Chi usa Terminal Launcher arriva a ogni comando con sottocomandi toccando chip e righe numerate invece di
ricordare parole, e nessun comando incompleto risponde solo con un errore; i sottocomandi vivono in una
tabella unica che parser, completamento, menu e aiuto leggono, così non possono divergere.

## Definition of Done

Requisiti completi in `spec.md` (R1-R15). Condizioni di chiusura:

- [ ] R1-R15 coperti da almeno un test che fallisce senza la modifica (`tasks.md`, colonna `req`)
- [ ] `./gradlew testDebugUnitTest` verde, `make lint` verde (limiti + invarianti + lint Android)
- [ ] `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` verde sull'AVD `terminal-launcher` (mai sul telefono: disinstalla l'app)
- [x] Click-through sull'AVD registrato (T156, `ClickThroughTest`, 5 test verdi) per: chip `widget`, lista `widget aggiungi` toccata, `widget aggiungi 3`, `widget rimuovi` nudo, `[+ aggiungi]`, pressione lunga sul widget, una riga di ciascuna lista di R13, TalkBack su una riga
- [ ] `CommandParseGoldenTest` (T100) verde, con le sole righe cambiate di proposito elencate nel suo file

SIGNAL: `make crashes` (DropBoxManager `data_app_crash` del pacchetto) sul telefono | atteso 0 | entro 7 giorni d'uso dopo l'installazione della release. Il launcher non ha rete né telemetria: è l'unico segnale osservabile senza chiedere alla persona.

## Assunzioni

- Il numero in `widget aggiungi <n>` è una posizione solo se la parola è fatta di sole cifre e nessun widget ha quella parola come etichetta esatta; altrimenti è un nome (non bloccante).
- La misura `4x2` usa `targetCellWidth/targetCellHeight` su API 31+ quando valgono > 0, altrimenti la formula delle linee guida Android `celle = (dp + 30) / 70` su `minWidth/minHeight` (UNVERIFIED: formula da training data, va riletta su developer.android.com nel task T111 prima di scriverla).
- Il nome dell'app di un widget è l'etichetta dell'app del pacchetto del provider (`PackageManager.getApplicationLabel`), con il profilo del provider; widget dello stesso pacchetto in profili diversi sono due gruppi.
- Le righe toccabili restano `TerminalLine` con un campo azione facoltativo: nessuna superficie UI nuova oltre al rendering della riga.
- Aggiungere un widget è reversibile (`widget rimuovi`), per questo D4 lo fa partire subito dal tocco anche quando il sistema non chiede il permesso (permesso di bind già concesso "sempre").
- Le domande D8-D11 qui sotto hanno un default raccomandato; senza risposta si procede col default.

## Invarianti

- I1 parse identico per ogni riga accettata oggi, salvo le forme nude cambiate di proposito | fissato da: `CommandParseGoldenTest` (T100, scritto per primo, verde su 6c1e52a)
- I2 esempi d'aiuto accettati, pagine nello schermo | fissato da: `core/HelpPagesTest.kt::everyExample_isAcceptedByTheParser`, `::pagesFitTheScreen`
- I3 la voce non esegue comandi che cambiano qualcosa | fissato da: `core/VoiceGateTest.kt::commandsThatChangeSomething_waitInThePrompt`
- I4 aggiunta per nome e flusso bind/configure, `widget` nudo apre la pagina | fissato da: `core/WidgetAddTest.kt`, `core/WidgetCommandTest.kt::widget_alone_togglesThePane`
- I5 formato `widgets.json` | fissato da: `core/WidgetBoardTest.kt::codec_roundTrip`
- I6 invarianti di progetto I1-I5 (intent in file unici, niente INTERNET) | fissato da: `scripts/check_invariants.sh`, `scripts/test_check_invariants.sh`
- I7 limiti dimensionali | fissato da: `scripts/check_limits.sh`
- I8 completamento prima parola, app e contatti | fissato da: `core/CompletionTest.kt`, `core/ContactCompletionTest.kt`
- I9 icona sulle righe della lista app | fissato da: T151 (test androidTest scritto prima di toccare la lista)

## Disambiguazione (decisioni aperte per l'utente)

- D8 regola del tocco per `widget aggiungi <x>`. Opzioni: A) regola `TapRun` = `QuickRun` + `widget aggiungi <x>` (+ `chiama|sms <nome> <n>`, che apre solo il compositore), la voce resta su `QuickRun` invariato; B) estendere `QuickRun`, quindi anche la voce aggiunge widget senza Invio (cambia I3). Raccomandata: A, perché una parola capita male dal microfono non deve aggiungere un widget e I3 resta intatto.
- D9 se lo spike T130 mostra che la pressione lunga non è affidabile (il widget consuma il tocco). Opzioni: A) una riga sottile sopra ogni widget (`1  Meteo  [rimuovi]`), sempre visibile; B) una modalità modifica attivata da una riga `[modifica]` che sovrappone `[rimuovi]` a ogni widget. Raccomandata: A, zero gesti nascosti, coerente con R5.
- D10 altezza delle righe toccabili. Opzioni: A) almeno 44 dp per le sole righe con azione (`ui-ux.md`: 44 px di bersaglio su mobile), testo invariato; B) altezza della riga di testo (circa 20 dp), densità da terminale. Raccomandata: A, perché la lista widget e `ls` si useranno col pollice; la densità persa è solo sulle righe toccabili.
- D11 selezione per numero scritto fuori da widget. Opzioni: A) nessun comando numerico nuovo: per `ls`, `cronologia`, `fav`, `agenda` il numero serve al tocco e come riferimento, mentre restano i numeri già esistenti (`notifiche <n>`, `rm alert <n>`, `chiama mario <n>`, `sc <app> <n>`, `widget rimuovi <n>`); B) aggiungere `apri <n>` e `!<n>` per la cronologia. Risposta dell'utente (2026-12-22): "apri 3 nella lista ls mi piace", quindi `apri <n>` entra (T157, R16), `!<n>` no. Raccomandazione originale: A, perché `apri 3` contro una lista di 150 app che cambia a ogni installazione è il caso di R15 moltiplicato.

## Approccio

1. Prima i test che fissano ciò che non deve muoversi (T100 golden del parser), poi il tipo della tabella come contratto (T101), poi `widget` migrato in verticale: tabella -> parser -> completamento -> aiuto (Fase 1).
2. La riga toccabile è un campo `action: LineAction?` su `TerminalLine` (testo del comando + se parte subito), deciso in `core/` da chi costruisce la risposta; la UI la rende cliccabile con semantica di pulsante. Prima si alleggerisce `TerminalViewModel` (264 righe).
3. Expand/contract sulla tabella: ogni lotto aggiunge voci alla tabella e il parser le preferisce alla mappa vecchia; le costanti duplicate si tolgono solo nell'ultimo task (T146), quando tutti i lotti sono verdi.
4. Pressione lunga solo dopo uno spike misurato sull'AVD (T130), con D9 come ripiego.

Fasi, ciascuna mergiabile da sola con l'app funzionante:

| Fase | Cosa porta all'utente | Task |
|---|---|---|
| 1 Tabella + chip di `widget` | `widget ` propone aggiungi/rimuovi/pulisci | T100-T105 |
| 2 Lista widget chiara e toccabile | elenco per app, numerato, tocco e `widget aggiungi 3` | T110-T118 |
| 3 Valori dinamici e menu di `widget` | chip dei widget mentre scrivi, `widget rimuovi` nudo | T120-T123 |
| 4 Pagina widget | `[+ aggiungi]`, pressione lunga -> `[rimuovi]` | T130-T133 |
| 5 Migrazione degli altri comandi | chip e menu per tema, vpn, sfondo, notifiche, profilo, ... | T140-T146 |
| 6 Liste numerate ovunque | ls, cronologia, fav, notifiche, contatti, agenda | T150-T156 |

## Complessità introdotta

- `core/CommandSpec.kt` + `core/CommandTable.kt` (tabella dichiarativa) -> serve a R1, R12, R14 | più semplice scartata: chip e menu scritti a mano per comando, perché è esattamente la deriva fra `CommandNames`, `CommandParser` e `HelpTable` che D2 vuole eliminare.
- `core/WidgetCatalog.kt` (ordinamento, gruppi, numerazione dei provider) -> R4, R6, R7 | più semplice scartata: ordinare dentro `WidgetController`, che è già a 145 righe con la macchina a stati del bind.
- `core/NumberedRows.kt` (formattatore condiviso numero allineato + rientro + riga guida) -> R4, R8, R13 | più semplice scartata: `padStart` ripetuto in ogni comando, che è la ragione per cui oggi ogni lista ha un formato diverso.
- `core/CompletionSources` (data class degli insiemi dinamici passati al completer) -> R3, R12 | più semplice scartata: un quinto e sesto parametro a `Completer.complete`, vietato dal limite di 4 parametri.
- `core/CommandMenu.kt` (menu O3 generato dalla tabella) -> R8, R9 | più semplice scartata: menu scritti a mano, stesso motivo della tabella.
- `ui/InputAssist.kt` (suggerimenti, testo fantasma, tocco chip e riga estratti da `TerminalViewModel`) -> R5 senza sforare i 300 righe | più semplice scartata: aggiungere al ViewModel, che arriverebbe oltre il limite.
- `platform/LongPressWidgetHostView.kt`, sottoclasse di `AppWidgetHostView` con la pressione lunga in `onInterceptTouchEvent` -> R11 | più semplice scartata: `combinedClickable` sul contenitore Compose, che lo spike T130 ha misurato senza effetto (il widget consuma il DOWN; ADR 013). D9 non innescata.
- `core/TapRun.kt` (regola del tocco separata da QuickRun, D8) -> R5 | più semplice scartata: estendere QuickRun, che avrebbe cambiato anche la voce (I3).
- `core/WidgetCells.kt` (misura in celle dei widget) -> R4 | più semplice scartata: formula dentro `platform/AndroidWidgetHost.kt`, non testabile sulla JVM.
- `ui/TappableRow.kt` (riga dello scrollback con azione, 44dp, ruolo pulsante) -> R5 | più semplice scartata: logica dentro `TerminalScreen.kt`, vicino al limite di righe.
- `AppList` in `core/AppFilter.kt` (righe numerate di ls e `apri <n>`) -> R13, R16 | più semplice scartata: numerazione in `Dispatch.kt`, che ha già il routing.
- `HistoryRows` in `core/History.kt` (righe di cronologia e fav con azione) -> R13 | più semplice scartata: stessa ragione.

## Operazioni

- nessuna, perché è solo codice dell'app portato dal rilascio normale (`make release`/`make install` esistenti); nessun servizio, timer o configurazione nuova.

## Sub-task

Dettaglio, `verify` e livello per task; la checklist eseguibile è `tasks.md` (stessi id). Comandi abbreviati:
`UT = ./gradlew testDebugUnitTest --tests`, `AT = ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=`.

### Fase 1: tabella e chip dei sottocomandi di widget

T100. Golden di caratterizzazione del parser: `CommandParseGoldenTest` con una tabella riga -> `Command` atteso per ogni esempio di `HELP_TABLE`, ogni forma nuda dei comandi, ogni sottocomando, maiuscole, sinonimi inglesi, forme rifiutate (`Unknown`). - file: `app/src/test/.../core/CommandParseGoldenTest.kt` - rischio: basso
    verify: `UT '*CommandParseGoldenTest'` verde su 6c1e52a; con `WIDGET_PURGE -> Purge` scambiato apposta in `parseWidget` va rosso | livello: unit | dip: - | par: ok | rollback: revert

T101. Tipi della tabella come contratto: `CommandSpec(name, synonyms, args: List<ArgNode>, help)`, `ArgNode` = `Word(word, next)`, `Choice(values, next)`, `Dynamic(source: ValueSource, next)`, `Number`, `FreeText(placeholder)`; `ValueSource` enum (WIDGET_PROVIDERS, WIDGET_SLOTS, APPS, CONTACTS, THEMES, SETTINGS_PAGES, COMMANDS, NOTIFICATIONS); test di forma che costruisce la voce widget e ne legge le parole. - file: `core/CommandSpec.kt`, `app/src/test/.../core/CommandSpecTest.kt` - rischio: medio (è il contratto di T102-T104, T140)
    verify: `UT '*CommandSpecTest'` (rosso: tipi assenti) | livello: unit | dip: - | par: contratto | rollback: revert

T102. Voce `widget` nella tabella (`aggiungi [widget|n]`, `rimuovi <n>`, `pulisci`) e `CommandParser` che per le parole presenti in `CommandTable` usa la tabella invece della mappa; `CommandNames.WIDGET_*` restano (expand). - file: `core/CommandTable.kt`, `core/CommandParser.kt` - rischio: medio
    verify: test nuovo `CommandTableTest::widgetSubcommands_comeFromTheTable` (rosso: `CommandTable` assente) + golden T100 verde | livello: unit | dip: T100, T101 | par: seq | rollback: revert

T103. `Completer` legge la tabella: dopo `widget ` candidati `aggiungi/rimuovi/pulisci` filtrati dal prefisso, testo fantasma, `replaceWord` che conserva `widget ` per i comandi della tabella (`replaceWord_otherCommandWithArgument_replacesTheLine` resta vero per i comandi non migrati). - file: `core/Completion.kt`, `app/src/test/.../core/CompletionTest.kt` - rischio: medio
    verify: `UT '*CompletionTest'` con casi nuovi `complete_widgetSpace_offersSubcommands`, `replaceWord_tableSubcommand_keepsTheCommand` (rossi) e i vecchi verdi | livello: unit | dip: T102 | par: ok | rollback: revert

T104. Sinossi dell'aiuto di `widget` generata dalla tabella (`widget aggiungi [nome|n]`, ...), descrizioni ed esempi restano in `HelpTable`; test: ogni parola della tabella compare nella pagina del suo comando. - file: `core/HelpTable.kt`, `core/HelpTexts.kt`, `app/src/test/.../core/HelpPagesTest.kt` - rischio: basso
    verify: `UT '*HelpPagesTest'` con `everyTableWord_appearsInItsHelpPage` (rosso: tabella assente) | livello: unit | dip: T102 | par: ok | rollback: revert

T105. Integrazione ViewModel: scrivere `widget ` mostra i tre chip, toccare `aggiungi` lascia `widget aggiungi ` nel prompt senza eseguire. - file: `app/src/test/.../ui/TerminalViewModelChipsTest.kt` - rischio: basso
    verify: `UT '*TerminalViewModelChipsTest'` caso nuovo rosso su 6c1e52a (oggi i chip dopo `widget ` sono vuoti) | livello: integrazione | dip: T103 | par: ok | rollback: revert

### Fase 2: lista widget chiara, numerata, toccabile

T110. Estrarre suggerimenti, testo fantasma e tocco chip da `TerminalViewModel` in `ui/InputAssist.kt` (nessun cambio di comportamento). - file: `ui/TerminalViewModel.kt`, `ui/InputAssist.kt` - rischio: medio
    verify: `wc -l ui/TerminalViewModel.kt` <= 220 (oggi 264) e `UT '*TerminalViewModel*'` verdi | livello: unit | dip: - | par: ok | rollback: revert

T111. `WidgetProvider` guadagna `appLabel` e `cells` ("4x2"); `AndroidWidgetHost` li calcola (`targetCellWidth/Height` su API 31+, formula su `minWidth/minHeight` altrimenti, rilette su developer.android.com). - file: `core/WidgetController.kt` (tipo), `platform/AndroidWidgetHost.kt`, `app/src/androidTest/.../platform/AndroidWidgetHostTest.kt` - rischio: medio
    verify: `AT...AndroidWidgetHostTest`: ogni provider dell'AVD ha `appLabel` non vuota e `cells` nel formato `\d+x\d+` (rosso: campi assenti) | livello: integrazione | dip: - | par: ok | rollback: revert

T112. `core/WidgetCatalog.kt`: ordine (app, etichetta, misura), numerazione 1..N, gruppi per app, misura mostrata solo sui duplicati della stessa app, ricerca per nome che restituisce i numeri dell'elenco completo. - file: `core/WidgetCatalog.kt`, `app/src/test/.../core/WidgetCatalogTest.kt` - rischio: basso
    verify: `UT '*WidgetCatalogTest'` (rosso: assente) con due "Ricerca" della stessa app distinti da `4x1`/`2x1` | livello: unit | dip: T111 | par: ok | rollback: revert

T113. Contratto della riga toccabile: `LineAction(command: String, runsAtOnce: Boolean, label: String)` su `TerminalLine`, regola `TapRun` (D8) e `core/NumberedRows.kt` (numeri allineati a destra, rientro sotto intestazione, riga guida). - file: `core/Terminal.kt`, `core/VoiceGate.kt`, `core/NumberedRows.kt`, test relativi - rischio: medio
    verify: `UT '*NumberedRowsTest' '*TapRunTest'` (rossi: assenti); `VoiceGateTest` invariato e verde | livello: unit | dip: - | par: contratto | rollback: revert

T114. Rendering: le righe con `action` in `Scrollback` diventano cliccabili con `Role.Button`, `onClickLabel = label`, altezza minima da D10; `InputAssist.tapRow` esegue o riempie il prompt secondo `runsAtOnce`. - file: `ui/TerminalScreen.kt`, `ui/InputAssist.kt`, `app/src/androidTest/.../ui/TappableRowTest.kt` - rischio: medio
    verify: `AT...TappableRowTest`: tocco su riga `runsAtOnce` esegue, su riga che cambia riempie il prompt, il nodo ha ruolo Button e la label (rosso: test assente) | livello: e2e | dip: T110, T113 | par: seq | rollback: revert

T115. `widget aggiungi` nudo stampa l'elenco di R4 con azione `widget aggiungi <n>` per riga. - file: `core/WidgetCommands.kt`, `core/Messages.kt`, `app/src/test/.../core/WidgetCommandTest.kt` - rischio: basso
    verify: `UT '*WidgetCommandTest'` con `aggiungi_withoutName_printsTheGroupedNumberedList` che confronta il testo esatto (rosso: oggi riga con virgole); il vecchio `aggiungi_withoutName_listsTheAvailableWidgets` aggiornato | livello: unit | dip: T112, T113 | par: seq | rollback: revert

T116. `widget aggiungi <n>`: posizione nell'elenco ricalcolato, risposta `aggiungo: Meteo (Google)` prima dell'effetto di bind, fuori intervallo -> `nessun widget numero 99 (1-10)` + elenco. - file: `core/WidgetController.kt`, `core/WidgetCommands.kt`, `core/CommandTable.kt`, test - rischio: medio
    verify: `UT '*WidgetCommandTest'` casi `aggiungi_number_namesTheWidgetBeforeTheBindScreen`, `aggiungi_numberOutOfRange_showsTheRange` (rossi) + golden T100 con la sola riga `widget aggiungi 3` cambiata | livello: unit | dip: T115, T102 | par: seq | rollback: revert

T117. Nome ambiguo o sconosciuto -> elenco ridotto ai candidati con i numeri completi (R7); via il suffisso di componente in `labelled()`; `WidgetAddTest.providersWithTheSameLabel_areTellApartByPackage` sostituito da un test sulla misura. - file: `core/WidgetController.kt`, `app/src/test/.../core/WidgetAddTest.kt` - rischio: medio
    verify: `UT '*WidgetAddTest'` con `ambiguousName_listsOnlyTheCandidatesWithTheirNumbers` (rosso) e nessuna riga contenente `/.` | livello: unit | dip: T116 | par: seq | rollback: revert

T118. Percorso reale sull'AVD: `widget aggiungi`, tocco sulla riga dell'orologio, compare la finestra di bind o il widget nel pannello; nessuna riga contiene un nome di classe. - file: `app/src/androidTest/.../ui/WidgetListScreenTest.kt` - rischio: medio
    verify: `AT...WidgetListScreenTest` (rosso: assente) | livello: e2e | dip: T114, T117 | par: seq | rollback: revert

### Fase 3: valori dinamici e menu di widget

T120. `CompletionSources(apps, aliases, contacts, widgetProviders, widgetSlots, ...)` al posto dei parametri di `Completer.complete`; chiamanti aggiornati. - file: `core/Completion.kt`, `ui/InputAssist.kt`, test - rischio: basso
    verify: `UT '*CompletionTest' '*ContactCompletionTest'` compilati sulla firma nuova (rossi: tipo assente), stessi casi verdi | livello: unit | dip: T110 | par: ok | rollback: revert

T121. Dopo `widget aggiungi ` i chip sono i widget filtrati (R3), il chip mette `widget aggiungi Meteo`; con nomi duplicati il chip porta il numero. - file: `core/Completion.kt`, test - rischio: medio
    verify: `UT '*CompletionTest'` `complete_widgetAddPrefix_offersMatchingWidgets` (rosso) | livello: unit | dip: T120, T112 | par: seq | rollback: revert

T122. Dopo `widget rimuovi ` chip `1 Meteo` -> testo `widget rimuovi 1`, tocco riempie e non esegue. - file: `core/Completion.kt`, test unit e `TerminalViewModelChipsTest` - rischio: basso
    verify: `UT '*CompletionTest' '*TerminalViewModelChipsTest'` casi nuovi rossi | livello: integrazione | dip: T121 | par: seq | rollback: revert

T123. `widget rimuovi` nudo -> menu R8 (pannello numerato, righe in prompt; vuoto -> `[+ aggiungi]`). - file: `core/Command.kt` (`WidgetAction.Remove(number: Int?)`), `core/CommandTable.kt`, `core/WidgetCommands.kt`, test - rischio: basso
    verify: `UT '*WidgetCommandTest'` `rimuovi_alone_listsThePanel`, `rimuovi_alone_emptyPanel_offersAdd` (rossi, oggi `Unknown`) + golden con la riga cambiata | livello: unit | dip: T113, T102 | par: ok | rollback: revert

### Fase 4: pagina widget

T130. Spike misurato sull'AVD: (a) `combinedClickable` sul contenitore Compose attorno ad `AndroidView`, (b) sottoclasse di `AppWidgetHostView` con `onInterceptTouchEvent` e timer di pressione lunga; per ciascuno: pressione lunga rilevata? il tocco breve arriva ancora al widget orologio? Esito scritto nel test e in `plan.md` § Rischi. - file: `app/src/androidTest/.../platform/WidgetLongPressSpikeTest.kt` - rischio: alto
    verify: `AT...WidgetLongPressSpikeTest` gira e riporta le due misure (rosso: assente) | livello: e2e | dip: - | par: ok | rollback: revert

T131. Riga `[+ aggiungi]` sulla pagina widget, sempre presente: tocco -> pagina terminale + `widget aggiungi` eseguito. - file: `ui/WidgetPane.kt`, `ui/Pages.kt`, `ui/InputAssist.kt`, `app/src/androidTest/.../ui/WidgetPaneTest.kt` - rischio: basso
    verify: `AT...WidgetPaneTest` tocco su `[+ aggiungi]` porta all'elenco di R4 (rosso: riga assente) | livello: e2e | dip: T114, T115 | par: ok | rollback: revert

T132. Pressione lunga -> `[rimuovi]` sotto il widget; tocco -> terminale con `widget rimuovi <n>` nel prompt; tocco breve resta al widget. Variante scelta da T130 (o D9-A se lo spike fallisce). - file: `ui/WidgetPane.kt`, eventualmente `platform/SystemWidgetHost.kt`, test androidTest - rischio: alto
    verify: `AT...WidgetPaneTest` `longPress_offersRemove_tapFillsThePrompt` e `shortTap_reachesTheWidget` (rossi) | livello: e2e | dip: T130, T131 | par: seq | rollback: revert

T133. Solo se D9-A: riga `1  Meteo  [rimuovi]` sopra ogni widget al posto della pressione lunga. - file: `ui/WidgetPane.kt`, test - rischio: basso
    verify: `AT...WidgetPaneTest` `headerRow_removeFillsThePrompt` (rosso) | livello: e2e | dip: T130 | par: seq | rollback: revert

### Fase 5: migrazione degli altri comandi (lotti, expand)

T140. `core/CommandMenu.kt`: menu O3 dalla voce della tabella (una riga per sottocomando/valore, azione secondo `TapRun`, argomento libero -> `cmd sub ` nel prompt). - file: `core/CommandMenu.kt`, test - rischio: medio
    verify: `UT '*CommandMenuTest'` su voce widget e voce finta (rosso: assente) | livello: unit | dip: T101, T113 | par: ok | rollback: revert

T141. Lotto A in tabella: `tema` (valori dinamici, `tema` nudo -> menu numerato con `(attuale)`, tocco in prompt), `avvio si|no`, `privato apri|chiudi`; chip e menu. - file: `core/CommandTable.kt`, `core/CommandParser.kt`, test - rischio: medio
    verify: test nuovi in `CompletionTest`/`ThemeCommandTest` (`tema ` -> chip verde/ambra/mono) rossi + golden verde con righe cambiate elencate | livello: unit | dip: T140 | par: seq | rollback: revert

T142. Lotto B: `vpn su|giu|nord` (`vpn` nudo resta apri Tailscale), `profilo lavoro pausa|riprendi` (due livelli), `sfondo blocco [conferma]|ripristina` (`sfondo` nudo -> menu). - file: come T141 - rischio: medio
    verify: `UT '*CompletionTest' '*WallpaperCommandTest'` casi `profilo lavoro ` -> pausa/riprendi, `sfondo` nudo -> menu (rossi) + golden | livello: unit | dip: T141 | par: seq | rollback: revert

T143. Lotto C: `cronologia pulisci` (con `history clear`), `rm alert [n|tutto]` (`rm` nudo -> menu), `notifiche accesso|<n>`. - file: come T141 - rischio: medio
    verify: `UT '*CompletionTest' '*NotificationDismissTest'` casi `rm` nudo -> menu, `history c` -> clear (rossi) + golden | livello: unit | dip: T142 | par: seq | rollback: revert

T144. Lotto D: `aiuto <comando>` (valori = nomi della tabella + argomenti `sistema`, `licenze`), `impostazioni <pagina>` (`SettingsPage.WORDS`). - file: come T141 - rischio: basso
    verify: `UT '*CompletionTest'` `aiuto wi` -> `aiuto widget` (rosso) + golden | livello: unit | dip: T143 | par: seq | rollback: revert

T145. Comandi ad argomento libero nudi (`apri`, `info`, `disinstalla`, `togli-alias`, `chi` e le altre forme che il golden registra come errore): menu O3 invece di `comando non trovato`; `APP_ARGUMENT_COMMANDS` sostituito dalla tabella (`Dynamic(APPS)`). - file: `core/CommandTable.kt`, `core/Completion.kt`, `core/Dispatch.kt`, test - rischio: medio
    verify: `UT '*DispatchRoutingTest'` `info_alone_showsAMenu` (rosso: oggi errore) + `CompletionTest` vecchi verdi | livello: unit | dip: T144 | par: seq | rollback: revert

T146. Contract: via le costanti dei sottocomandi da `CommandNames`, via la mappa vecchia dal parser, sinossi di tutti i comandi migrati dalla tabella, `CommandTableTest` esteso (tabella <-> parser <-> aiuto), nota d'aiuto "tocca una riga numerata". - file: `core/Command.kt`, `core/CommandParser.kt`, `core/HelpTable.kt`, test - rischio: medio
    verify: `grep -nE '"(aggiungi|rimuovi|ripristina|accesso|tutto)"' core/CommandParser.kt core/HelpTable.kt` vuoto (oggi non vuoto) + tutta la suite verde | livello: unit | dip: T141, T142, T143, T144, T145 | par: seq | rollback: revert

### Fase 6: liste numerate ovunque (D3)

T150. Test androidTest che fissa I9 (icona sulle righe della lista app) prima di toccarla. - file: `app/src/androidTest/.../ui/AppFilterScreenTest.kt` - rischio: basso
    verify: `AT...AppFilterScreenTest` caso nuovo verde su HEAD, rosso se `AppLine` non disegna l'icona (provato rompendolo apposta) | livello: e2e | dip: - | par: ok | rollback: revert

T151. `app`/`ls` numerata (icona conservata), azione `apri <etichetta>` che parte subito. - file: `core/Dispatch.kt`, `ui/AppLine.kt`, test - rischio: medio
    verify: `UT '*AppFilterTest'` righe numerate con azione (rosso) + `AT...AppFilterScreenTest` verde | livello: integrazione | dip: T150, T114 | par: ok | rollback: revert

T152. `cronologia` e `fav` con azione per riga (R5: la riga va nel prompt o parte secondo `TapRun`). - file: `core/Dispatch.kt`, test - rischio: basso
    verify: `UT '*HistoryTest' '*FavoritesTest'` casi azione (rossi) | livello: unit | dip: T113, T151 | par: seq | rollback: revert

T153. `notifiche` (azione `notifiche <n>`, parte) e `rm alert` (azione `rm alert <n>`, nel prompt) con `NumberedRows`. - file: `core/NotificationCommands.kt`, test - rischio: basso
    verify: `UT '*NotificationCommandTest' '*NotificationDismissTest'` casi azione (rossi) | livello: unit | dip: T113 | par: ok | rollback: revert

T154. `chiama|sms <nome>` con più numeri e `gmail <nome>` con più indirizzi: righe con azione `<cmd> <nome> <n>` secondo D8. - file: `core/ContactCommands.kt`, test - rischio: basso
    verify: `UT '*ContactCommandTest'` `call_manyNumbers_rowsCarryTheNumberedCommand` (rosso) | livello: unit | dip: T113 | par: ok | rollback: revert

T155. `agenda` numerata senza azione; `tema` già da T141. - file: `core/AgendaCommands.kt`, test - rischio: basso
    verify: `UT '*AgendaCommandTest'` righe numerate allineate (rosso) | livello: unit | dip: T113 | par: ok | rollback: revert

T156. Click-through sull'AVD: una riga per ogni lista di R13 e TalkBack (label annunciata) su una riga. - file: `app/src/androidTest/.../ui/ClickThroughTest.kt` - rischio: medio
    verify: `AT...ClickThroughTest` (rosso: assente) | livello: e2e | dip: T151, T152, T153, T154, T155 | par: seq | rollback: revert

## Fuori scope

- Aprire un evento dell'agenda col tocco: servirebbe un intent nuovo (invariante I4 del progetto, `SystemIntents.kt`), da pianificare a parte.
- Comandi numerici nuovi per `cronologia`/`fav` (`!<n>`): esclusi. `apri <n>` sulla lista di `ls` invece entra (D11, scelta dell'utente, T157).
- Cambiare l'ordine o il ridimensionamento dei widget nel pannello: R11 aggiunge solo `[rimuovi]`.
- Toccare `README.md` o `docs/`: solo su richiesta.
- `connectedAndroidTest` sul telefono collegato (`41190DLJG000Y3`): disinstalla l'app, si usa solo l'AVD.

## File da modificare

| File | Tipo | Scopo |
|---|---|---|
| `core/CommandSpec.kt` | nuovo | tipi della tabella (contratto) |
| `core/CommandTable.kt` | nuovo | voci dei comandi migrati |
| `core/CommandMenu.kt` | nuovo | menu O3 dalla tabella |
| `core/WidgetCatalog.kt` | nuovo | elenco widget ordinato, gruppi, numeri |
| `core/NumberedRows.kt` | nuovo | formato condiviso delle liste numerate |
| `core/CommandParser.kt` | modifica | legge la tabella, poi perde la mappa vecchia |
| `core/Command.kt` | modifica | `WidgetAction.Remove(Int?)`, costanti tolte in T146 |
| `core/Completion.kt` | modifica | argomenti dalla tabella, `CompletionSources` |
| `core/HelpTable.kt`, `core/HelpTexts.kt` | modifica | sinossi dalla tabella |
| `core/Terminal.kt` | modifica | `LineAction` su `TerminalLine` |
| `core/VoiceGate.kt` | modifica | `TapRun` accanto a `QuickRun` |
| `core/WidgetCommands.kt`, `core/WidgetController.kt`, `core/Messages.kt` | modifica | elenco, numero, ambiguità, menu rimuovi |
| `core/Dispatch.kt`, `core/NotificationCommands.kt`, `core/ContactCommands.kt`, `core/AgendaCommands.kt` | modifica | liste numerate con azione |
| `platform/AndroidWidgetHost.kt` | modifica | `appLabel`, `cells` |
| `platform/SystemWidgetHost.kt` | modifica (se T130 lo indica) | vista widget con pressione lunga |
| `ui/InputAssist.kt` | nuovo | logica chip/ghost/tocco riga fuori dal ViewModel |
| `ui/TerminalViewModel.kt` | modifica | delega a `InputAssist` |
| `ui/TerminalScreen.kt`, `ui/AppLine.kt` | modifica | righe cliccabili con semantica |
| `ui/WidgetPane.kt`, `ui/Pages.kt` | modifica | `[+ aggiungi]`, `[rimuovi]` |
| test unit e androidTest citati nei task | nuovo/modifica | |

## Rischi e mitigazioni

- Poiché `AppWidgetHostView` passa i tocchi alle viste del widget, la pressione lunga può non arrivare mai al contenitore, e R11 slitterebbe di 1-2 giorni -> spike T130 per primo nella Fase 4, ripiego D9-A già scritto come T133.
- Poiché la migrazione riscrive il parser comando per comando, una forma oggi accettata può cambiare senza che nessun test lo dica -> golden T100 scritto e bloccato prima di T102; ogni lotto elenca nel golden solo le righe cambiate di proposito.
- Poiché i numeri si riferiscono a una lista ricalcolata, una riga toccata dopo un'installazione può puntare a un altro widget -> la risposta nomina sempre l'elemento (R15) e l'aggiunta è reversibile; se l'utente lo ritiene insufficiente, l'azione della riga può portare l'etichetta invece del numero.
- Poiché `TerminalViewModel` è a 264 righe, le righe toccabili lo porterebbero oltre 300 e `make limits` bloccherebbe la Fase 2 -> T110 estrae `InputAssist` prima di T114.
- Poiché il telefono è collegato insieme all'AVD, un `connectedAndroidTest` senza seriale disinstalla l'app dal telefono -> ogni verify androidTest porta `ANDROID_SERIAL=emulator-5554`.
- Poiché le righe toccabili a 44 dp (D10-A) diradano liste lunghe come `ls`, la persona può trovare il terminale meno denso -> D10 è una decisione esplicita; l'altezza minima è una costante sola, cambiabile in un commit.
- Poiché `QuickRun` è condiviso con la voce, estenderlo per i tocchi cambierebbe la voce -> `TapRun` separato (D8-A), I3 bloccato.

## Criteri di successo

- `./gradlew testDebugUnitTest` e `make lint` verdi a fine di ogni fase; `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` verde a fine Fasi 2, 4, 6.
- Click-through della DoD eseguito sull'AVD e registrato nel report di sessione.
- `/analyze` su `specs/usable-commands/` senza finding CRITICAL.
- `make crashes` = 0 sul telefono 7 giorni dopo l'installazione della release.
