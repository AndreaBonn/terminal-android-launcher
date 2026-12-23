# usable-commands: comandi intuitivi e veloci, stile terminale invariato

Branch: `feature/usable-commands` da HEAD di `feature/english-synonyms` (6c1e52a).
Spec madre: `assets/plan.md` (fasi 1-17, fuori da git); nessuna cartella `specs/` precedente.

Attore: la persona che usa il launcher come Home sul proprio telefono, spesso con una mano e la tastiera
a schermo. Obiettivo: arrivare al comando giusto toccando invece di ricordare e digitare, senza che il
launcher smetta di sembrare un terminale.

## Requisiti

- R1 Una tabella dichiarativa unica in `core/` (`CommandTable`) definisce, per ogni comando migrato, nome, sinonimi, sottocomandi, insiemi chiusi di valori e sorgenti dinamiche (widget installabili, widget nel pannello, app, contatti, temi, pagine impostazioni, nomi di comando); parser, completamento, menu e sinossi dell'aiuto dei comandi migrati la leggono, e un test fallisce se una parola della tabella manca al parser o alla pagina d'aiuto del comando.
- R2 Dopo `widget ` i chip sono `aggiungi`, `rimuovi`, `pulisci`; `widget ag` mostra il testo fantasma `giungi`; toccare il chip `aggiungi` lascia nel prompt `widget aggiungi ` (non esegue, D4) senza perdere la parola `widget`.
- R3 Dopo `widget aggiungi ` i chip sono i widget installabili, filtrati da ciò che si scrive (`widget aggiungi met` mostra solo i widget il cui nome o app contiene "met", al massimo 5); dopo `widget rimuovi ` i chip sono i widget del pannello (`1 Meteo`), e il tocco mette `widget rimuovi 1` nel prompt in attesa di Invio.
- R4 `widget aggiungi` senza argomenti stampa una prima riga guida `tocca una riga o scrivi: widget aggiungi <n>`, poi i widget raggruppati per app: riga di intestazione con il nome dell'app, sotto i suoi widget rientrati di due spazi, numerati con numeri allineati a destra sulla larghezza del numero più grande; una misura `4x2` compare solo accanto a etichette duplicate nella stessa app; nessun nome di classe o componente compare mai. Esempio con 10 widget: `Google` / `   1  Meteo` / `   2  Ricerca 4x1` / `   3  Ricerca 2x1` / `Orologio` / `   4  Orologio digitale` / ... / `  10  Sveglia`.
- R5 Ogni riga stampata che porta un'azione si tocca: se l'azione apre o mostra qualcosa (apri app, mostra lista, aggiungi widget) parte subito; se cambia o cancella (`widget rimuovi 2`, `rm alert 2`, `disinstalla`, `cronologia pulisci`, cambio tema) va nel prompt e aspetta Invio (D4). Con TalkBack la riga è annunciata come pulsante con un'etichetta che dice cosa fa (es. "aggiungi widget Meteo").
- R6 `widget aggiungi 3` sceglie il terzo widget dell'elenco ordinato che `widget aggiungi` stamperebbe in quel momento (ricalcolato a ogni comando) e la risposta lo nomina (`aggiungo: Meteo (Google)`) prima che si apra la finestra di sistema; `widget aggiungi 99` con 10 widget risponde `nessun widget numero 99 (1-10)` seguito dall'elenco di R4.
- R7 `widget aggiungi <nome>` continua ad aggiungere per nome; un nome che corrisponde a più widget stampa l'elenco di R4 ridotto ai soli candidati, con i numeri dell'elenco completo, invece della riga unica separata da virgole.
- R8 `widget rimuovi` senza numero stampa i widget del pannello numerati (`1  Meteo (Google)`), ogni riga mette `widget rimuovi <n>` nel prompt; a pannello vuoto stampa `nessun widget nel pannello` e una riga toccabile `[+ aggiungi]` che esegue `widget aggiungi`.
- R9 Ogni comando migrato che oggi, scritto da solo, dà errore o stampa solo l'uso (l'esito è fissato dal golden di T100: almeno `sfondo`, `rm`, `apri`, `info`, `disinstalla`, `togli-alias`, `chi`) stampa invece un menu: una riga per azione possibile, toccabile secondo R5; un'azione che vuole un argomento libero mette `<comando> <sotto> ` nel prompt e i chip di R3 propongono i valori. Un comando incompleto non risponde mai solo con un errore.
- R10 `widget` da solo continua ad aprire la pagina dei widget (UiEffect.ShowWidgetPage, D6); la pagina ha sempre una riga toccabile `[+ aggiungi]` (anche vuota) che riporta al terminale ed esegue `widget aggiungi`.
- R11 Sulla pagina widget una pressione lunga (>= 500 ms) su un widget mostra sotto di esso `[rimuovi]`; il tocco riporta al terminale con `widget rimuovi <n>` nel prompt, il widget resta finché la persona non preme Invio; un tocco breve continua ad arrivare al widget (il widget orologio apre ancora la sua app). Con TalkBack, dove la pressione lunga non c'è, ogni widget offre l'azione di accessibilità "rimuovi widget" che fa lo stesso del tocco su `[rimuovi]` (A3).
- R12 Il completamento degli argomenti (R2/R3) vale per ogni comando migrato con sottocomandi o valori chiusi: `tema`, `vpn`, `sfondo`, `notifiche`, `profilo` (due livelli: `lavoro`, poi `pausa|riprendi`), `privato`, `avvio`, `cronologia`, `rm`, `impostazioni`, `aiuto <comando>`; `aiuto wi` completa a `aiuto widget`.
- R13 Le liste stampate sono numerate, una voce per riga, numeri allineati a destra (D3): `app`/`ls` (icona conservata, tocco apre l'app), `cronologia` (tocco: R5), `fav` (tocco rilancia come il chip), `notifiche` (tocco apre), `rm alert` (tocco nel prompt), i numeri di un contatto (`chiama mario` -> `1  333...`, tocco `chiama mario 1`), i temi (`tema`), `agenda` (numerata, senza azione).
- R14 A migrazione finita le parole dei sottocomandi non sono più ripetute a mano: `CommandNames` tiene solo i nomi dei comandi e i sinonimi, `HelpTable` prende la sinossi dei comandi migrati dalla tabella; `grep` delle parole `aggiungi|rimuovi|ripristina|accesso|tutto` in `core/CommandParser.kt` torna vuoto. Il vincolo vale per le sinossi: gli esempi dell'aiuto (`widget aggiungi meteo`) restano testo scritto per le persone, e HelpPagesTest verifica che ognuno passi il parser (A2).
- R15 Una riga toccata che si riferisce a una lista ormai cambiata non agisce su un elemento diverso in silenzio: la risposta nomina sempre l'elemento scelto (widget aggiunto o rimosso, app aperta, notifica aperta) prima o insieme all'effetto.

- R16 `apri <n>` apre l'app numero n della lista completa di `ls`; `ls <testo>` mostra i numeri della lista completa; un alias o un'app il cui nome è esattamente il numero vincono sul numero, perché sono una scelta esplicita della persona (D11, A5).

## Invarianti

- I1 Ogni riga che il parser accetta oggi produce lo stesso `Command` dopo la migrazione, salvo le forme elencate come cambiate di proposito (forme nude di R8/R9) | fissato da: `CommandParseGoldenTest` (T100)
- I2 Ogni esempio dell'aiuto è accettato dal parser, ogni pagina sta nello schermo, `help` resta sinonimo di `aiuto` | fissato da: `app/src/test/.../core/HelpPagesTest.kt::everyExample_isAcceptedByTheParser`, `::pagesFitTheScreen`, `::help_isASynonymOfAiuto`
- I3 Dalla voce, i comandi che cambiano o cancellano qualcosa (incluso `widget aggiungi meteo`) aspettano Invio | fissato da: `core/VoiceGateTest.kt::commandsThatChangeSomething_waitInThePrompt` (invariato con D8-A, regola TapRun separata scelta in T113)
- I4 Aggiunta per nome, flusso bind/configure, nessun id allocato perso, `widget` nudo apre la pagina | fissato da: `core/WidgetAddTest.kt` (tutti; il caso dei nomi uguali è in `core/WidgetAddNamesTest.kt::providersWithTheSameLabel_areTellApartBySize`, T117), `core/WidgetCommandTest.kt::widget_alone_togglesThePane`
- I5 Formato di `widgets.json` invariato | fissato da: `core/WidgetBoardTest.kt::codec_roundTrip`
- I6 Invarianti di progetto I1-I5: nessun `startActivity(`/`startMainActivity`/`sendBroadcast(` fuori dai file ammessi, niente INTERNET | fissato da: `scripts/check_invariants.sh` + `scripts/test_check_invariants.sh` (`make lint`)
- I7 File <= 300 righe, funzioni <= 30 | fissato da: `scripts/check_limits.sh` (`make limits`)
- I8 Completamento della prima parola, degli argomenti app e dei nomi contatto invariato | fissato da: `core/CompletionTest.kt`, `core/ContactCompletionTest.kt`
- I9 Le righe della lista app mostrano ancora l'icona | fissato da: `ui/AppFilterScreenTest.kt::ls_appRow_hasAnIconSlotBeforeTheName` (T150)
