# ADR 003 - Widget in un pannello comprimibile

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
- Il pannello è sopra il prompt, comprimibile, al massimo metà schermo (T604).
