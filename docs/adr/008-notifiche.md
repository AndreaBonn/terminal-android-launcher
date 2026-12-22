# ADR 008 - Notifiche in cima: cosa si legge e cosa no

Stato: accettata (T1501, 2026-12-22). Il numero è 008 perché `assets/tasks.md` T1501 scriveva 007 e la sua
numerazione resta da riallineare.

## Gli esperimenti sull'AVD

AVD `terminal-launcher` (API 35). Il listener (`platform/NotificationRowsListener.kt`) è dichiarato nel manifest con
`BIND_NOTIFICATION_LISTENER_SERVICE` e `default_filter_types = conversations|alerting`. `make notif-allow`,
`notif-deny` e `notif-status` usano `cmd notification allow_listener|disallow_listener` e `dumpsys notification`.

```
$ make notif-status                  -> accesso non concesso
$ make notif-allow; make notif-status -> listener collegato
$ make notif-deny; make notif-status  -> accesso non concesso
```

Le notifiche di prova vengono da tre fonti: `cmd notification post -S messaging` (pacchetto `com.android.shell`),
`adb emu sms send <numero> <testo>` (Google Messages) e `adb emu gsm call|cancel <numero>` (Dialer). Un probe
strumentato leggeva `activeNotifications` e `currentRanking` nel processo del launcher e stampava i campi; il probe
non è rimasto nel repo, il suo posto l'ha preso `NotificationListenerTest`.

| Fatto | Fonte | BASIS |
|---|---|---|
| Il listener si collega entro 2 s da `allow_listener` e si scollega subito con `disallow_listener`; la voce in `enabled_notification_listeners` si aggiorna qualche millisecondo dopo il callback, quindi chi la legge subito dopo può vedere il valore vecchio | `make notif-*`, `NotificationListenerTest` | measured |
| `Ranking.isConversation()` è `true` per Google Messages (SMS, con shortcut di conversazione), `false` per le notifiche del shell anche se `MessagingStyle` e per la chiamata persa del Dialer | probe, 3 fonti | measured |
| La chiamata persa ha `category = missed_call` e non è una conversazione; il riepilogo `GroupSummary_MissedCall` ha categoria nulla e `FLAG_GROUP_SUMMARY`, quindi si distingue dalla singola chiamata | probe | measured |
| Con più notifiche non raggruppate (5 nel momento della misura) il sistema ha aggiunto un riepilogo `ranker_group` (flag 1792, `FLAG_GROUP_SUMMARY` incluso) senza titolo | probe | measured |
| `EXTRA_MESSAGES` ha la lunghezza giusta per il shell (2-3 messaggi), ma Google Messages ne mette 1 anche con 2 SMS non letti: lì il conteggio è in `Notification.number` (2). Il conteggio da mostrare è il massimo dei due | probe | measured |
| `EXTRA_CONVERSATION_TITLE` c'è nel `MessagingStyle` del shell, assente in Google Messages e Dialer; il titolo `EXTRA_TITLE` porta il nome del contatto (`Kasia Prova`) | probe | measured |
| Per un numero non in rubrica (`555-1234`, `5559876`) Android 15 marca la notifica sensibile (`mSensitiveContent=true` in `dumpsys`): titolo vuoto e testo sostituito da una stringa fissa di 37 caratteri, anche nel mittente dei messaggi. Con un contatto in rubrica (+393331234567) titolo e mittente sono in chiaro | probe + `dumpsys notification` | measured |
| Perché il sistema marchi sensibili le notifiche di numeri sconosciuti non è stato verificato (classificatore del sistema, probabilmente per le sequenze di cifre) | | inferred |
| Con titolo vuoto, per le conversazioni `conversationShortcutInfo.shortLabel` dà il nome (`555-1234`); la chiamata persa non ha shortcut, quindi senza nome la riga mostra `sconosciuto` | probe | measured |
| `RECEIVE_SENSITIVE_NOTIFICATIONS` ha protezione `signature\|role` (`pm list permissions -f`): un'app normale non può averla, la redazione resta | `pm list permissions` | measured |
| `contentIntent` inviato senza opzioni dal launcher in primo piano (Home) non avvia niente su API 35; con `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` e con `ALLOW_IF_VISIBLE` apre `ConversationListActivity` di Google Messages (top resumed); con `DENIED` no. `ALLOW_IF_VISIBLE` esiste e funziona già su API 35 | probe, 4 modi | measured |
| Il probe gira nel processo e con l'uid del launcher, quindi un'esenzione per le app strumentate non è esclusa: la prova vera dell'avvio è il tocco su una riga (T1505) | | inferred |
| Il pacchetto del test APK non può pubblicare notifiche: gira con l'uid del launcher (`Package ...test is not owned by uid`), e il launcher non può dichiarare `POST_NOTIFICATIONS` (`make perms`) | probe | measured |

## Cosa si legge (I7)

Dal listener entrano in `NotificationFact` solo: chiave, pacchetto, etichetta dell'app, `EXTRA_TITLE`,
`EXTRA_CONVERSATION_TITLE`, la lunghezza di `EXTRA_MESSAGES` (le voci non si aprono), `number`, i flag di riepilogo e
in corso, la categoria, `isConversation`, l'ora e l'utente. Mai `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_TEXT_LINES`,
`RemoteInput`. Niente su file né nel log. `NotificationListenerTest` verifica che il testo di prova non compaia nel fatto.

## Decisioni

- Il conteggio di una riga è la somma, sulle notifiche del gruppo, del massimo fra `number`, messaggi e 1.
- Nome della riga: titolo della conversazione, altrimenti titolo, altrimenti etichetta dello shortcut; vuoto o solo
  emoji diventa `sconosciuto`.
- Il contenuto delle notifiche redatte (numeri fuori rubrica) non si recupera: limite del sistema, non del launcher.
- `NotificationRowsListener.rebindIfNeeded` chiede il ribind solo se l'accesso risulta concesso e il servizio non è collegato.

## Limiti noti

| Limite | BASIS |
|---|---|
| `Ranking.isConversation()` esiste da API 30: con minSdk 26, su API 26-29 il campo è sempre `false` e la fascia mostra solo le chiamate perse (e, da T1509, le app in allowlist) | measured (guardia `SDK_INT >= R` nel codice; non provato su un AVD 26-29) |
| `default_filter_types` era `conversations\|alerting` e escludeva le notifiche silenziose (Gmail a bassa priorità). Da T1509 è `conversations\|alerting\|silent`; le silenziose di app fuori allowlist le scarta il core (Q12) | inferred (documentazione del filtro, non misurato su un canale silenzioso reale) |
| `EXTRA_MESSAGES` contiene al massimo 7 messaggi (limite di `MessagingStyle`): per conversazioni più lunghe il conteggio affidabile è `number`, quando l'app lo imposta | inferred |
| Il sistema non lega il servizio di un pacchetto appena installato e mai avviato (`stopped=true`): `make notif-allow` su un'installazione nuova mostra `accesso concesso, listener non collegato` finché l'app non viene aperta una volta | measured |
| La voce `enabled_notification_listeners` si aggiorna dopo il callback di disconnessione: `make notif-status` subito dopo `notif-deny` può ancora dire `accesso concesso` | measured |

## Tocco e comando (T1504-T1506)

| Fatto | Fonte | BASIS |
|---|---|---|
| Sull'AVD (API 35) il tocco sulla riga `sm (333) 123-4567` di un SMS apre `ConversationListActivity` di Messages (top resumed) e la notifica, auto-cancellante, sparisce da `dumpsys notification` | prova a mano + `NotificationOpenTest` | measured |
| `notifiche accesso` apre `Settings$NotificationAccessDetailsActivity` (`ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` col componente), ripiego sulla lista se la pagina manca | `SystemIntentsTest`, prova a mano | measured |
| Un numero fuori rubrica compare come numero formattato (`(333) 123-4567`) nella riga | prova a mano | measured |
| `ALLOW_IF_VISIBLE` (API 36+) funziona: AVD `terminal-launcher-36` (`system-images;android-36;google_apis;x86_64`, partito dopo aver liberato spazio, 2026-12-22). `NotificationOpenTest` 8/8, 0 skipped, 0 falliti. Prova a mano con APK debug, app aperta una volta, launcher Home, `make notif-allow`, `adb emu sms send 3331234567 ciao`: la riga `Messages (333) 123-4567 (2)` toccata porta `ConversationListActivity` di Messages in `topResumedActivity` e la notifica sparisce da `dumpsys notification`. Nessun ripiego su `ALLOWED` necessario, codice invariato. Il test strumentato disinstalla il pacchetto a fine corsa: dopo `connectedDebugAndroidTest` serve `make install`, aprire l'app e ripetere ruolo Home e `notif-allow` | `connectedDebugAndroidTest` (classe `NotificationOpenTest`) + prova a mano su API 36, `topResumedActivity` | measured |

`deleteIntent` è vietato come `RemoteInput` (I6): nessun file lo nomina.

## Limiti del tocco (revisione T1504-T1506)

- `PendingIntent.send()` che non solleva `CanceledException` non prova che l'activity sia partita: l'avvio può essere
  bloccato dal sistema (restrizioni sugli avvii dallo sfondo) senza eccezione. L'esito `OPENED` vuol dire "inviato",
  non "aperto"; la prova dell'apertura resta `topResumedActivity` nel test strumentato e la prova a mano. BASIS: inferred.
- Listener non legato (accesso tolto, servizio non ancora riagganciato): il tocco dà `accesso alle notifiche non attivo:
  notifiche accesso`, non `notifica non più disponibile`. BASIS: measured (`NotificationOpenTest`).
- `notifiche <n>` conta sull'ultimo elenco stampato da `notifiche`, non sulle righe del momento; stessa regola per `rm alert`.
- `rm alert` su una notifica con `FLAG_NO_CLEAR`: non verificato. Dalla shell non si può creare (`cmd notification post`
  non ha flag) e il launcher non ha `POST_NOTIFICATIONS`, quindi nessun test può pubblicarla. Se `cancelNotification` non la
  togliesse, `dismiss` contata comunque la chiave come rimossa e il comando direbbe `tolta`. Le notifiche in corso
  (`isOngoing`) non arrivano mai in una riga, quindi non sono un bersaglio. BASIS: unknown.
- Accesso concesso ma listener non legato: `rm alert` dà `accesso alle notifiche non attivo: notifiche accesso` e non
  `notifica già sparita` (`Dismissal.NoAccess`). BASIS: measured (`NotificationDismissTest`, `NotificationOpenTest`).

## Riavvio (T1507)

| Fatto | Fonte | BASIS |
|---|---|---|
| Dopo `adb reboot` dell'AVD, con l'accesso concesso prima del riavvio e senza aprire il launcher, `make notif-status` dice `accesso concesso, listener non collegato` al primo controllo dopo `sys.boot_completed=1` e `listener collegato` al secondo, 5 s dopo (al terzo controllo e nei successivi resta collegato, fino a 25 s). Il pacchetto non era `stopped` (`stopped=false`): il ripiego sul `stopped` della tabella dei limiti riguarda solo l'installazione nuova mai avviata | `adb reboot`, polling di `make notif-status` ogni 5 s, 2026-12-22 | measured |
| Nessuna correzione necessaria: il ribind dopo il boot è del sistema, il launcher non fa nulla. Su un telefono reale con OEM che limitano l'avvio automatico non è provato | | unknown |
