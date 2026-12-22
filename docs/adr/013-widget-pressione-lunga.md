# ADR 013 - Pressione lunga su un widget (spike T130)

Stato: misurata (T130, fase 4 di specs/usable-commands, 2026-12-22). Il numero è 013 perché 007 e 009 sono riservati.

## Domanda

La pagina widget (`ui/WidgetPane.kt`) ospita ogni widget in un `AndroidView` con un `AppWidgetHostView`. Una pressione lunga sul widget deve poter offrire `[rimuovi]`, e il tocco breve deve arrivare ancora al widget. Decisione D9: se nessuna via funziona in modo affidabile, si ripiega sulla riga `1  Meteo  [rimuovi]` sopra ogni widget (T133).

## Misura

`WidgetLongPressSpikeTest` (androidTest, AVD `terminal-launcher`, API 35): widget orologio digitale reale di `com.google.android.deskclock`, eventi veri iniettati con `Instrumentation.sendPointerSync` al centro del widget (tenuti 1,5 volte la soglia di pressione lunga, 60 ms per il tocco breve). "Il widget riceve il tocco" = le sue view cliccabili vedono `DOWN,UP`; "la pressione lunga è arrivata al widget" = l'orologio si apre. Tre prove di fila, stessi numeri.

| Via | Pressione lunga vista da chi sta sopra | Il widget sulla pressione lunga | Tocco breve al widget |
|---|---|---|---|
| (a1) `combinedClickable(onLongClick)` attorno all'`AndroidView` | no (0 callback) | riceve `DOWN,UP` e si apre: la pressione lunga è per lui un click | sì (`DOWN,UP`, si apre) |
| (a2) `pointerInput { detectTapGestures(onLongPress) }` attorno all'`AndroidView` | no (0 callback) | come (a1) | sì |
| (b) sottoclasse di `AppWidgetHostView`, timer di `ViewConfiguration.getLongPressTimeout()` in `onInterceptTouchEvent` (più `onTouchEvent` per il caso in cui nessun figlio prenda il DOWN) | sì (1 volta) | riceve `DOWN,CANCEL`, non si apre | sì (`DOWN,UP`, si apre), 0 pressioni lunghe |

Il widget consuma il DOWN (ha un click su `PendingIntent`), quindi Compose non lo passa al contenitore: (a) non può funzionare con un widget cliccabile. Con (b) la sottoclasse vede ogni evento prima dei figli, e allo scadere del timer `onInterceptTouchEvent` torna vero: il figlio riceve `CANCEL` e non fa partire il suo click.

## Decisione

Pressione lunga con la via (b): una sottoclasse di `AppWidgetHostView` creata da una sottoclasse di `AppWidgetHost.onCreateView`, con una callback `onLongPress`. D9-A (riga sopra ogni widget, T133) non serve, resta come ripiego se T132 trova un caso che qui non è misurato.

Il codice di prova (`ProbeHostView` in `WidgetLongPressSpikeTest.kt`) è il modello per T132: timer avviato sul DOWN, annullato su UP/CANCEL o spostamento oltre `scaledTouchSlop`, intercetta dopo lo scadere.

## Non misurato

- Il widget dentro la `Column` con `verticalScroll` di `WidgetPane`: il contenitore scorrevole può rubare il gesto a un dito che si muove; la prova ha il widget in una `Box` fissa, con il dito fermo. T132 deve rifare la misura in quel contenitore.
- Un solo provider (orologio). Altri widget con click su figli diversi o senza click non sono stati provati: senza figlio cliccabile l'evento arriva comunque a `onTouchEvent` della sottoclasse (ramo coperto dal codice, non dalla misura).
- Il tocco dentro i widget a elenco (`ListView` con `setPendingIntentTemplate`).
