# Analisi di prodotto - Terminal Launcher

Data: 2026-12-16. Codice analizzato: `main` al commit `94c086e` (4.043 righe Kotlin di prodotto, 6.160 di test).
Prove eseguite: `./gradlew testDebugUnitTest assembleDebug` (376 test JVM verdi, 0 saltati) e una sessione a mano
sull'AVD `terminal-launcher` (Android 15, API 35), digitando i comandi con `adb shell input`. Il telefono
dell'utente (Pixel 8 Pro, Android 17) non era collegato: niente di quanto segue è stato osservato lì.

Convenzioni: `BASIS: measured` = eseguito e osservato in questa analisi; `inferred` = letto nel codice o riportato
da un documento, non eseguito da me; `unknown` = nessuno lo ha osservato. Codici: L = lavori dell'utente,
P = proposte, H = ipotesi da validare, C = domande per il cliente (l'utente stesso).

## Sintesi

Il launcher è completo rispetto al suo piano (fasi 1-7 più voce) e regge bene sull'emulatore. Mancano due cose
perché diventi indispensabile: la prova come Home vera sul Pixel, mai fatta, e la velocità del gesto più
frequente, cioè aprire un'app che si è già aperta ieri. Le tre proposte con il miglior rapporto impatto/effort:

1. **P2, togliere Terminal Launcher dal proprio catalogo** (S): oggi `chr` + Invio non apre Chrome, elenca Chrome e
   Terminal Launcher.
2. **P3, cronologia che sopravvive al riavvio** (S-M): oggi un riavvio del processo cancella i chip delle ultime
   righe, che sono la via più rapida per riaprire un'app.
3. **P1, una settimana sul Pixel con la checklist di non regressione** (S, tempo dell'utente): è l'unico modo per
   sapere se il prodotto regge come Home quotidiana, e chiude T2, T10, T701b e T703 rimasti aperti.

## Stato attuale

### Cosa funziona end-to-end

| Area | Evidenza | BASIS |
|---|---|---|
| Build e test JVM | `assembleDebug` riuscito, 376 test, 0 fallimenti, 0 saltati | measured |
| Apertura app per nome, anche con refusi | AVD: `chorme` apre Chrome, `map` apre Maps; logica in `app/src/main/kotlin/com/github/terminallauncher/core/Dispatch.kt:77` | measured |
| Ambiguità elencata invece di aprire l'app sbagliata | AVD: `set` elenca Settings e Safety | measured |
| Alias verso link, persistente | AVD: `alias g=https://example.org`, poi `g` apre il link; dopo `am force-stop` `alias` lo elenca ancora | measured |
| Riga di stato (ora, data, batteria, `+` in carica) | AVD: `23:19  mer 16 dic  100%+` in alto | measured |
| Chip dei suggerimenti sopra il prompt | AVD: con `c` compaiono `cronologia`, Calendar, Camera, Chrome | measured |
| Info, disinstalla, impostazioni, profili, Spazio privato, scorciatoie, widget | test JVM verdi; test strumentati verdi secondo `docs/REPORT_ATTIVITA.md` (65 sull'AVD) | inferred (non rieseguiti da me) |
| Invarianti di sicurezza (un solo `startMainActivity`, niente INTERNET, niente keyguard) | `scripts/check_invariants.sh`, `make perms` secondo il report | inferred |
| Fix del catalogo che si fermava dopo una ricreazione dell'Activity (B5) | `app/src/main/kotlin/com/github/terminallauncher/TerminalLauncherApp.kt:13`, `AndroidManifest.xml:24` | inferred: il fix è applicato, la verifica a mano non risulta |

### Stub o parziali per scelta

| Cosa | Dove | BASIS |
|---|---|---|
| NordVPN: `vpn nord` apre solo l'app, nessun controllo dello stato | `assets/plan.md:148`, `docs/adr/004-vpn.md` | inferred |
| Tailscale: `vpn su`/`vpn giu` mandano la richiesta, mai provati con Tailscale installata (assente dall'AVD) | `.pilota/domande.md`, T701b e T703 | unknown |
| Voce: nessuna frase è mai stata riconosciuta davvero (l'emulatore non ha audio da sentire) | `.pilota/MATTINA.md`, T2 e T10 | unknown |

### Rotto o fragile

| Problema | Dove | BASIS |
|---|---|---|
| D1. Il launcher si elenca da solo: `chr` + Invio risponde "più app corrispondono" con Chrome e Terminal Launcher, perché `chr` è una sottosequenza di "Terminal Launcher". Ogni query che pesca lettere di quel nome rischia la stessa ambiguità | `platform/AppCatalog.kt:72` (nessun filtro sul proprio pacchetto), `core/Dispatch.kt:80` (apre solo su match esatto o unico) | measured |
| La cronologia vive solo in memoria: dopo `am force-stop` `cronologia` mostra solo le righe nuove, e i chip a prompt vuoto ripartono da zero | `ui/TerminalViewModel.kt:60` | measured |
| I comandi falliti entrano nei chip a prompt vuoto: dopo `chr` (errore) il primo chip è `chr` | `ui/TerminalViewModel.kt:87`, `:211` | measured |
| L'aiuto dice "Tab completa", ma la tastiera del telefono non ha Tab (premessa 1 del piano) | `core/HelpTexts.kt:26`, `assets/plan.md:47` | measured (lettura) |
| Gboard mostra la propria barra di parole (`c`, `can`, `call`) sopra la tastiera, accanto ai chip del launcher: due righe di suggerimenti, la sua in inglese | screenshot sull'AVD; `ui/TerminalScreen.kt:133` | measured |
| La checklist di non regressione sul telefono è vuota e modello e Android del Pixel restano "da confermare": tutte le prove "sul telefono" sono state fatte sull'AVD per scelta dell'utente | `docs/non-regressione.md`, `docs/telefono.md`, `assets/tasks.md:95` | measured (lettura) |

Il percorso delle prove: digitato `pulisci`, `c`, `chr`, `chorme`, `map`, `set`, `alias g=https://example.org`, `g`,
poi `am force-stop` e `alias`, `cronologia`; alias rimosso alla fine con `togli-alias g`.

## Lavori da fare e copertura

Ricavati dalle risposte dell'utente nel piano (`assets/plan.md` Q2-Q10), dagli incidenti B1-B5 e dalle notti di
lavoro (`.pilota/`, `docs/REPORT_ATTIVITA.md`).

| Codice | Lavoro ricorrente | Fonte | Copertura | BASIS |
|---|---|---|---|---|
| L1 | Aprire un'app per nome, in fretta | obiettivo del piano | parziale: funziona, ma il prefisso corto è spesso ambiguo (D1) e l'ordine dei candidati è alfabetico, non d'uso (`core/AppMatcher.kt:19`) | measured |
| L2 | Riaprire ciò che si è usato poco fa | DoD fase 1, chip della cronologia | parziale: chip presenti, persi al riavvio, sporcati dai comandi falliti | measured |
| L3 | Scrivere a una persona precisa (Kasia su WhatsApp) | Q7 | parziale: alias `wa.me` a mano o `sc whatsapp kasia` se WhatsApp pubblica la scorciatoia; WhatsApp non è sull'AVD | inferred |
| L4 | Entrare nel PC di casa: Tailscale accesa, poi Termius | Q10 | parziale: due comandi separati; che Termius apra `ssh://` non è verificato | unknown |
| L5 | Accendere o spegnere la VPN | Q10, fase 7 | parziale: codice pronto e testato con intent finti, mai contro Tailscale vera | unknown |
| L6 | Gestire le app (informazioni, disinstallazione) | Q4 | piena | inferred |
| L7 | Raggiungere una pagina di impostazioni (wifi, bluetooth, batteria) | Q4 | piena | inferred |
| L8 | Mettere in pausa il lavoro, aprire lo Spazio privato | Q4 | piena sull'AVD | inferred |
| L9 | Vedere ora, batteria e widget a colpo d'occhio | fasi 4 e 6 | piena (riga di stato osservata, widget da test) | measured / inferred |
| L10 | Aprire un'app a voce con le mani occupate | notte del 16/12 | parziale: percorso completo, nessun riconoscimento reale | unknown |

## Proposte

Ordinate per priorità (impatto per l'utente diviso effort). Effort: S fino a mezza giornata, M fino a 2 giorni,
L oltre.

| Codice | Categoria | Problema concreto | Impatto per l'utente | Effort | Rischio | File coinvolti |
|---|---|---|---|---|---|---|
| P1 | Aggiustare | Il prodotto non è mai stato usato come Home sul Pixel: checklist vuota, T2, T10, T701b, T703 aperti, SIGNAL `make crashes` mai letto dopo 7 giorni | Sapere se si può usare ogni giorno; chiude in un colpo VPN, voce e scorciatoie reali | S (circa 30 minuti dell'utente più 7 giorni d'uso; somma delle stime di `.pilota/domande.md`) | Basso: il launcher del produttore resta come uscita (`README.md`) | `docs/non-regressione.md`, `docs/telefono.md`, `docs/adr/004-vpn.md` |
| P2 | Aggiustare | D1: il launcher è nel proprio catalogo e rende ambigue query corte (`chr`) | `chr` + Invio apre Chrome: 4 tocchi invece dei 7 di `chrome` + Invio (conteggio dei tasti, non dei secondi) | S | Basso: un filtro sul proprio pacchetto; da tenere solo se nessuno vuole aprire Terminal Launcher dal terminale stesso | `platform/AppCatalog.kt:72`, test `AppCatalogTest` |
| P3 | Migliorare | La cronologia si perde a ogni riavvio del processo o del telefono | I chip a prompt vuoto restano le ultime app aperte anche il giorno dopo: riaprire diventa un tocco più Invio | S-M | Basso: stesso `FileStore` atomico di alias e impostazioni; la cronologia contiene anche gli alias con i link, resta sul telefono (`allowBackup=false`) | `ui/TerminalViewModel.kt:60`, `core/History.kt`, `platform/FileStore.kt`, `ViewModelWiring.kt` |
| P4 | Migliorare | I chip a prompt vuoto mostrano anche righe fallite (`chr`) | Chip sempre utilizzabili, nessun tocco sprecato | S | Basso: la `cronologia` testuale può restare completa, cambiano solo i chip | `ui/TerminalViewModel.kt:211`, `core/Terminal.kt` (esito nel `Reply`) |
| P5 | Migliorare | Due barre di suggerimenti (Gboard e chip) e quella di Gboard propone parole inglesi | Una sola riga da guardare, meno tocchi sbagliati | S | Medio: il flag che spegne i suggerimenti della tastiera va provato su Gboard (UNVERIFIED: `KeyboardType.Password` o un'opzione IME equivalente, non verificato) | `ui/TerminalScreen.kt:133` |
| P6 | Aggiustare | A voce un'app corrispondente per somiglianza (fuzzy) parte subito: un nome sentito male può aprire l'app sbagliata, rischio che il piano chiude per la tastiera (`assets/plan.md:299`) e che la voce riapre | Meno aperture sbagliate quando si parla | S | Basso; la misura vera dipende da T10 | `core/VoiceGate.kt:30`, `core/Dispatch.kt:80` |
| P7 | Migliorare | L'aiuto promette "Tab completa" su una tastiera che non ha Tab | Chi legge l'aiuto scopre i chip invece di cercare un tasto che non c'è | S | Nessuno | `core/HelpTexts.kt:26` |
| P8 | Integrare | NordVPN: `vpn nord` apre solo l'app | Connessione rapida con un comando, se NordVPN pubblica una scorciatoia | S, dopo P1 | Basso: passa da `startShortcut`, già ammesso dall'invariante I1 | `core/VpnCommands.kt`, `docs/adr/004-vpn.md` |

P8 dipende dal risultato di T701b dentro P1: se il telefono non mostra scorciatoie NordVPN, la proposta decade.

Nessuna proposta tocca i vincoli del piano: niente permesso INTERNET, nessuna protezione aggiunta alle app, nessun
`startActivity` fuori da `platform/SystemIntents.kt`, niente shell, niente backup degli alias.

## Momento wow

Il Pixel si accende e il terminale è già lì, con i chip delle app aperte ieri (P3, P4). Si tocca `WhatsApp` e Invio,
oppure si scrivono tre lettere: `chr` apre Chrome senza chiedere (P2). Al bivio "più app corrispondono" si arriva
solo quando c'è davvero un dubbio. La sera `vpn su` e poi `pc` aprono il PC di casa senza cercare due icone in due
schermate (P1 per sapere se Termius apre `ssh://`, poi H3). Con le mani occupate si tiene premuto `[mic]` e si dice
"maps" (P1 per T10, P6). Nessuna configurazione: tutto quello che serve è stato usato una volta.

Proposte necessarie: P1, P2, P3, P4; P6 per la parte a voce. H1 e H3 lo renderebbero più forte ma vanno validate.

## Roadmap

| Fase | Contenuto | Perché sta in piedi da sola |
|---|---|---|
| 1. Usabile ogni giorno | P1 (prova sul Pixel e 7 giorni di `make crashes`), P2, P7 | Nessun cambio di comportamento oltre al filtro sul proprio pacchetto: se la fase 2 non arriva, il launcher è verificato sul telefono vero e apre le app con prefissi più corti |
| 2. Più veloce del cassetto delle app | P3, P4, P5 | La cronologia persistente e i chip puliti funzionano senza nient'altro; P5 è isolata in `TerminalScreen.kt` |
| 3. Le cose che fai ogni settimana | P6 e P8 (in base agli esiti di P1), poi H1-H3 se validate | Ogni voce è indipendente: P6 tocca solo la voce, P8 solo `vpn nord` |

## Ipotesi da validare

Proposte senza un incidente o una richiesta esplicita dietro: prima di entrare nelle priorità servono una risposta
dell'utente o una misura.

| Codice | Ipotesi | Cosa la valida | Effort |
|---|---|---|---|
| H1 | Ordinare candidati e chip per frequenza d'uso invece che in ordine alfabetico (`core/AppMatcher.kt:19`, `core/Completion.kt:40`): `c` mostrerebbe per prima l'app aperta più spesso, non `cronologia` | C2; un contatore di aperture salvato sul telefono | M |
| H2 | Un tocco su un chip di app la apre subito, invece di completare e chiedere Invio (`ui/Suggestions.kt:42`, `ui/TerminalViewModel.kt:166`). I chip di comandi distruttivi continuerebbero a solo completare | C3 | S |
| H3 | Un alias che fa due cose (`pc` = `vpn su` più `ssh://...`) per L4 | P1 deve prima dire se Termius apre `ssh://` (T306); C4 sulla frequenza | M, aggiunge una forma di macro al disegno "senza shell" |
| H4 | Invio apre l'unico match forte (esatto, prefisso, inizio di parola) anche se ci sono match deboli, come già fanno gli alias (`core/Dispatch.kt:61`) | C1: il piano oggi chiede il contrario per `calc` (`assets/plan.md:85`) | S |

## Domande aperte per il cliente

- **C1** `calc` + Invio deve continuare a elencare Calcolatrice e Calendario (piano attuale) o aprire Calcolatrice,
  che è l'unica che inizia con `calc`? Decide H4.
- **C2** Va bene che il launcher tenga sul telefono un conteggio di quante volte apri ogni app, per mettere in alto
  le più usate? Decide H1.
- **C3** Un tocco su un chip di app deve aprirla subito? Oggi la apre solo il doppio tocco, e solo se è l'unico
  chip. Decide H2.
- **C4** Quante volte alla settimana entri nel PC di casa dal telefono, e sempre con Tailscale più Termius? Decide se
  H3 vale la complessità.
- **C5** Quando puoi collegare il Pixel per P1? Tutte le prove sul dispositivo (voce, VPN, scorciatoie di WhatsApp
  e Termius, gesti) aspettano quel momento.
