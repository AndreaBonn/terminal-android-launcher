# ADR 014 - Griglia dei widget: celle, pagine e dimensioni

Stato: accettata (revisione 6, fasi 23-25, 2026-12-23). Valori misurati con T2305 sull'AVD `terminal-launcher`.

## Contesto

Con la 1.0.0 ogni widget occupa l'intera larghezza della pagina, con un'altezza dedotta da `heightDp`. Molti widget stretti
(Google Cerca, orologio, promemoria) restano illeggibili o sprecano spazio, e l'utente non può scegliere la dimensione
all'aggiunta. Serve una griglia come quella del launcher Pixel, con più pagine.

## Decisione

Riassunto di D12-D17 (`assets/plan.md`, revisione 6):

- D12 La pagina e la dimensione sono dati salvati, la posizione no: `layout(page)` assegna le posizioni first-fit in ordine
  di lettura, quindi nessuna collisione da riparare dopo una rotazione o un file danneggiato.
- D13 Griglia fissa di 4 colonne per 5 righe per pagina; la cella si adatta allo schermo, il numero di celle no.
- D14 Numeri globali in ordine (pagina, posizione), ricalcolati a ogni comando.
- D15 Conversione px, dp, celle con la regola `n = (dp + 30) / 70` (`WidgetCells`): la dimensione predefinita per difetto,
  il minimo ammesso per eccesso, il massimo per difetto.
- D16 Una dimensione che non entra più nella sua pagina porta il widget alla prima pagina con spazio.
- D17 Formato `{"version":2,"widgets":[{"id","provider","w","h","page","heightDp"}]}`; `heightDp` resta per il rollback alla
  1.0.0.

T2305 applica D15 alla dimensione predefinita: `WidgetProvider.defaultSpan` vale `targetCellWidth x targetCellHeight` dal
livello API 31 quando il provider li dichiara, altrimenti `WidgetCells.fromDp(minWidth)` per `WidgetCells.fromDp(minHeight)`,
limitata a 4x5. Il commit dell'aggiunta salva quella span invece di dedurla da `heightDp`.

## Valori misurati

BASIS: measured. `AndroidWidgetHostTest.measure_resizeLimitsOfInstalledProviders` (androidTest),
una riga di logcat per provider (tag `WIDGET_MEASURE`), AVD `terminal-launcher`, API 35, densità 3,5. `minResize` e
`maxResize` sono in pixel come li dà il sistema (dp = px / 3,5); `maxResize` 0 in un asse significa non dichiarato;
`resizeMode` 1 = orizzontale, 3 = entrambi gli assi, 0 = nessuno. Meteo non risulta installato su questo AVD, il
provider di ricerca di Google è `SearchWidgetProvider` (due varianti con gli stessi valori).

| Provider | min (px) | minResize (px) | maxResize (px) | target | resizeMode |
|---|---|---|---|---|---|
| Orologio digitale (deskclock) | 525x350 | 298x0 | 0x0 | 3x2 | 3 |
| Orologio digitale impilato | 630x490 | 298x0 | 0x0 | 3x2 | 3 |
| Orologio, città | 1050x420 | 298x0 | 0x0 | 5x2 | 3 |
| Orologio analogico | 385x385 | 0x0 | 0x0 | 3x2 | 3 |
| Cronometro | 525x525 | 385x385 | 0x875 | 3x2 | 3 |
| Google Cerca (`SearchWidgetProvider`) | 980x140 | 280x140 | 0x0 | 4x1 | 1 |
| Google Stocks | 490x315 | 490x315 | 2800x0 | 4x2 | 3 |
| Smartspace | 1159x175 | 1159x175 | 0x0 | 1x4 | 3 |
| Google Maps, ricerca | 770x350 | 560x350 | 2450x1050 | 0x0 | 3 |
| Google Foto | 210x350 | 210x350 | 0x0 | 2x2 | 3 |
| YouTube Music | 875x140 | 875x140 | 0x385 | 4x1 | 1 |
| Calendario | 385x630 | 385x385 | 0x0 | 0x0 | 3 |
| Chrome, gioco Dino | 385x385 | 385x385 | 0x0 | 0x0 | 0 |

Letture che orientano il codice, tutte sulle 31 voci misurate:

- 18 provider su 31 dichiarano `target`; per gli altri vale `WidgetCells.fromDp` su `minWidth`/`minHeight`.
- `maxResize` è dichiarato su 9 provider e quasi sempre su un solo asse (`0x875`, `2800x0`): lo 0 si legge come "nessun limite
  su quell'asse", cioè fino alla griglia (`WidgetSizes.axis`).
- `resizeMode` 0 esiste (Dino): la lista delle dimensioni ammesse ha una voce sola.
- `target` e `min` possono non coincidere: l'orologio digitale ha `min` 150x100 dp (2x1 per la regola `(dp + 30) / 70`) ma `target`
  3x2; vale `target`, che è ciò che il launcher Pixel mostra.
- La predefinita può stare sotto il minimo ammesso: Maps ricerca ha `min` 220x100 dp, cioè 3x1 per difetto, e `minResize`
  160x100 dp, cioè 3x2 per eccesso (100 dp di altezza valgono 1,86 celle). La lista delle
  dimensioni (T2308) mette comunque la predefinita in testa, come da D15.

## Conseguenze

- Il file `widgets.json` della 1.0.0 resta leggibile (I12) e quello nuovo resta leggibile dalla 1.0.0 (`heightDp`).
- La cella reale è più grande del minimo del provider (`73n - 16` dp su un Pixel): il widget viene sempre ridimensionato con
  `updateAppWidgetSize` al layout (`SystemWidgetHost.createView`), quindi i widget responsive scelgono il layout giusto.
- Nessuna libreria e nessun permesso nuovo.

## Rotazione (R29)

BASIS: measured. `WidgetRotationTest` (androidTest) ruota l'AVD con `UiAutomation.setRotation` (la stessa chiamata di
`UiDevice.setOrientationLeft`, senza la libreria uiautomator che il progetto non ha) con 2 pagine (2x2, 2x2, 4x2 / 4x4): la
pagina, l'ordine di lettura dei widget e la pagina 2 restano uguali, e i rettangoli non si sovrappongono né in verticale né
in orizzontale. La griglia conta celle, non dp, quindi in orizzontale le 5 righe si dividono l'altezza ridotta: i widget
risultano bassi (compromesso accettato, nessun riflusso delle pagine). L'indicatore delle pagine resta in basso e in
orizzontale cade sopra l'ultimo widget.

Verticale:

![Pagina 1 in verticale](img/014-widget-verticale.png)

Orizzontale:

![Pagina 1 in orizzontale](img/014-widget-orizzontale.png)
