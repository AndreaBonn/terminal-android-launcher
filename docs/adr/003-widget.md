# ADR 003 - Widget in una seconda pagina

Stato: accettata (T601, 2026-12-16)

## API verificate

Fonte: reference ufficiale Android e guida "Build a widget host", consultate via context7 il 2026-12-16.

| API | Note |
|---|---|
| `AppWidgetHost(context, hostId)`, `allocateAppWidgetId()`, `deleteAppWidgetId(id)` | Un id per widget; va liberato se l'aggiunta non va a buon fine. https://developer.android.com/reference/android/appwidget/AppWidgetHost |
| `startListening()` / `stopListening()` | Aggiornamenti del widget solo fra i due: in `onStart` e `onStop`. |
| `createView(context, id, AppWidgetProviderInfo)` | Restituisce `AppWidgetHostView`, una View: in Compose va dentro `AndroidView`. Il `context` deve essere dello stesso utente dell'host. |
| `AppWidgetManager.bindAppWidgetIdIfAllowed(id, provider)` | Vero se il collegamento riesce; falso se serve il permesso dell'utente, che si chiede con `ACTION_APPWIDGET_BIND` (extra `EXTRA_APPWIDGET_ID`, `EXTRA_APPWIDGET_PROVIDER`, opzionale `EXTRA_APPWIDGET_PROVIDER_PROFILE`). Con `RESULT_CANCELED` l'id va cancellato. https://developer.android.com/reference/android/appwidget/AppWidgetManager#ACTION_APPWIDGET_BIND |
| `AppWidgetHost.startAppWidgetConfigureActivityForResult(activity, id, flags, requestCode, options)` | Configurazione del widget se il provider la dichiara (`AppWidgetProviderInfo.configure`). |
| `AppWidgetManager.getInstalledProviders()` | Elenco dei widget disponibili. |

Nessun permesso nuovo nel manifest: il collegamento passa dalla conferma di sistema (I2 invariato).

## Prova di fattibilità

`WidgetFeasibilityTest` sull'AVD `terminal-launcher` (Android 15): con `adb shell appwidget grantbind` (che sull'AVD
sostituisce il tocco su "consenti"), il widget orologio digitale di `com.google.android.deskclock` si collega con
`bindAppWidgetIdIfAllowed` e, ospitato in `AndroidView`, disegna il suo contenuto entro 10 s.

## Decisione

- `platform/SystemWidgetHost.kt` resta un involucro sottile; la logica (elenco, ordine, altezze) sta in
  `core/WidgetBoard.kt` (T602), il flusso di aggiunta dietro l'interfaccia `WidgetHost` (T603).
- Il pannello sopra il prompt (T604) è sostituito dalla seconda pagina (Q13, fase 16): vedi sotto.

## Pagine (fase 16, T1601-T1603, 2026-12-22)

`HorizontalPager` a 2 pagine (`ui/Pages.kt`, `beyondViewportPageCount = 1`: lo scrollback conserva la posizione).
Pagina 1 il terminale, pagina 2 i widget a tutta altezza con scroll (`WidgetPane`); vuota, mostra `WIDGETS_EMPTY`.

Stato: `TerminalUiState.widgetsVisible` vale "sono sulla pagina 2". `widget` lo mette a vero (non più alterna:
dalla pagina 2 il prompt non c'è), Home e Indietro a falso. Il pager lo segue (`animateScrollToPage`) e riporta
la pagina raggiunta con uno swipe (`onPage`); tornando alla 1 il prompt riprende focus e tastiera (`focusRequest`),
sulla 2 `clearFocus` + `keyboard.hide()`. Indicatore `● ○` / `○ ●` durante lo scorrimento e 1,5 s dopo.

Esito osservato sull'AVD (Android 15, navigazione a gesti già attiva), `input swipe`:
- dal centro: pagina 1 -> 2 e ritorno, anche con la tastiera aperta (si chiude sulla 2);
- dal bordo sinistro (x=5) sulla pagina 2: gesto Indietro di sistema, torna alla pagina 1 con la tastiera;
- scroll verticale dello scrollback: nessun cambio pagina; Home dalla pagina 2: pagina 1 con tastiera.

Focus: il ViewModel non chiede il focus quando si torna da un'altra pagina (con Home dalla pagina 2 il prompt è
ancora fuori schermo e non lo prenderebbe): lo chiede `Pages` con `requestFocus()` dopo `animateScrollToPage(0)`.
Home sulla pagina 1 lo chiede subito, come prima (I10).

Composizione: il terminale resta sempre composto (lo scrollback tiene la posizione); i widget (`AppWidgetHostView`)
solo con `currentPage == 1`, `targetPage == 1` o trascinamento verso di loro (`currentPageOffsetFraction > 0`, così
la pagina non è nera a metà swipe). Sulla pagina 1 a riposo le view dei widget non sono vive.

Accessibilità: l'indicatore espone `contentDescription = "pagina N di 2"` e `liveRegion = Polite` (i glifi non
sono letti). Con TalkBack la via per la pagina widget è il comando `widget` e Indietro per tornare; lo scroll
orizzontale resta quello del pager, non verificato con TalkBack. Con `font_scale 2.0` l'indicatore (72 sp sopra
il fondo) sta fra suggerimenti e prompt senza coprirli (screenshot sull'AVD).

Limite noto: la riga dei suggerimenti scorre in orizzontale e consuma lo swipe finché non è a fine corsa; per
cambiare pagina si parte da un'altra zona. Gli swipe `input` sono sintetici: la prova sul telefono è T1604.
