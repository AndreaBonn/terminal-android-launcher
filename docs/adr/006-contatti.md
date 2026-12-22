# ADR 006 - Contatti: chiamate, SMS e chat

Stato: accettata (T1401, 2026-12-22); riga "telefono" da compilare in T1401b

## Il contatto di prova sull'AVD

AVD `terminal-launcher` (API 35). Il contatto "Kasia Prova" è stato creato con `content insert`, senza account
(`account_type` e `account_name` nulli). Una riga `raw_contacts`, poi le righe `data`.

```
$ adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
$ adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id:contact_id:deleted
Row: 0 _id=1, contact_id=1, deleted=0
$ adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'Kasia Prova' --bind data2:s:Kasia --bind data3:s:Prova
$ adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:'+39 333 123 4567' --bind data2:i:2
$ adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:'02 1234567' --bind data2:i:1
$ adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/email_v2 --bind data1:s:kasia.prova@example.com --bind data2:i:1
$ adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:1 --bind mimetype:s:vnd.android.cursor.item/vnd.com.whatsapp.profile --bind data1:s:'393331234567@s.whatsapp.net' --bind data2:s:'Messaggio a +39 333 123 4567'
```

Le righe `data` del contatto, con mimetype:

```
$ adb shell content query --uri content://com.android.contacts/data --projection _id:raw_contact_id:contact_id:mimetype:data1 --where "raw_contact_id=1"
Row: 0 _id=1, raw_contact_id=1, contact_id=1, mimetype=vnd.android.cursor.item/name, data1=Kasia Prova
Row: 1 _id=2, raw_contact_id=1, contact_id=1, mimetype=vnd.android.cursor.item/phone_v2, data1=+39 333 123 4567
Row: 2 _id=3, raw_contact_id=1, contact_id=1, mimetype=vnd.android.cursor.item/phone_v2, data1=02 1234567
Row: 3 _id=4, raw_contact_id=1, contact_id=1, mimetype=vnd.android.cursor.item/email_v2, data1=kasia.prova@example.com
Row: 4 _id=5, raw_contact_id=1, contact_id=1, mimetype=vnd.android.cursor.item/vnd.com.whatsapp.profile, data1=393331234567@s.whatsapp.net
$ adb shell content query --uri content://com.android.contacts/data --projection mimetype --where "raw_contact_id=1"
Row: 0 mimetype=vnd.android.cursor.item/name
Row: 1 mimetype=vnd.android.cursor.item/phone_v2
Row: 2 mimetype=vnd.android.cursor.item/email_v2
Row: 3 mimetype=vnd.android.cursor.item/vnd.com.whatsapp.profile
```

| Fatto | Fonte | BASIS |
|---|---|---|
| Il provider accetta righe `data` con un mimetype arbitrario senza account; la riga WhatsApp di prova è stata scritta e riletta | i comandi sopra | measured |
| La riga WhatsApp di prova è scritta da me: dice che il launcher la sa leggere, non che WhatsApp scriva quel mimetype | questa tabella | measured |
| Sull'AVD non c'è WhatsApp, Telegram né Signal: `pm list packages` mostra solo Contatti, Dialer e Messaggi di Google | `adb shell pm list packages` | measured |
| Con la riga WhatsApp l'`ACTION_VIEW` con quel tipo non ha gestori: `am start` esce con `unable to resolve Intent`, `resolve-activity` con `No activity found` | `am start -a android.intent.action.VIEW -d content://com.android.contacts/data/5 -t vnd.android.cursor.item/vnd.com.whatsapp.profile` | measured |
| Quindi `whatsapp kasia` senza WhatsApp installata deve rispondere `WhatsApp non è installata` prima di tentare l'intent | stessa prova | measured |

## Come si apre una riga dati

`Intent(ACTION_VIEW)` con `data = ContactsContract.Data.CONTENT_URI/<_id della riga>` e `type = <mimetype della riga>`.
L'app di messaggistica dichiara nel suo manifest un `intent-filter` su `ACTION_VIEW` con quel mimetype, ed è così che
Contatti apre la chat. Il launcher fa la stessa cosa e non normalizza nessun numero.

| Fatto | Fonte | BASIS |
|---|---|---|
| Per una riga con mimetype senza gestore l'intent fallisce con `ActivityNotFoundException`, non apre un chooser | prova sull'AVD sopra | measured |
| Il gestore è l'app di messaggistica, filtrato sul suo mimetype | convenzione dei SyncAdapter: ogni app dichiara le righe che sincronizza con `contacts.xml` e il filtro su `ACTION_VIEW` | inferred |

## Mimetype e pacchetti delle app

Il launcher usa una tabella (`core/Contacts.kt`, `MessagingApp`) con test: un mimetype cambiato da un aggiornamento
dell'app fa dire `Kasia non ha WhatsApp nei contatti`, senza crash.

| App | Pacchetto | Mimetype della riga | BASIS |
|---|---|---|---|
| WhatsApp | `com.whatsapp` | `vnd.android.cursor.item/vnd.com.whatsapp.profile` | inferred (fonti pubbliche: esempi su Stack Overflow e codice di app di terzi; non verificato sul telefono) |
| Telegram | `org.telegram.messenger` | `vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile` | inferred (stessa origine) |
| Signal | `org.thoughtcrime.securesms` | `vnd.android.cursor.item/vnd.org.thoughtcrime.securesms.contact` | inferred (stessa origine; Signal ha anche mimetype `.call`, che il launcher non usa) |
| Quali mimetype scrivono le app sul Pixel 8 Pro dell'utente | T1401b | unknown |

## Decisione (A20)

Si resta su A20: le righe `ContactsContract.Data` dell'app, aperte con `ACTION_VIEW` + mimetype. Niente ripiego
`wa.me` per ora: la prova non lo smentisce (l'AVD non ha le app, il test reale è T1401b e T1406). Se T1401b mostra un
mimetype diverso si cambia la tabella; se WhatsApp non scrive righe dati, il ripiego `https://wa.me/<E.164>` vale solo
per WhatsApp e va deciso allora.

- Il permesso è `READ_CONTACTS`, chiesto al primo comando che usa un nome. Mai `WRITE_CONTACTS` nel launcher (I8).
- La query è a colonne esplicite su `Data`: `_ID`, `CONTACT_ID`, `DISPLAY_NAME`, `MIMETYPE`, `DATA1`.

## Email, `chi` e app di lavoro (T1407, T1408)

`chi <nome>` e `gmail|protonmail|outlook <contatto>` leggono le email dalla stessa query di `ContactSource`
(mimetype `vnd.android.cursor.item/email_v2`, che `androidTest` confronta con `CommonDataKinds.Email.CONTENT_ITEM_TYPE`
inserendo una riga vera). L'apertura è `ACTION_SENDTO` con `mailto:<indirizzo>` e `setPackage` dell'app: nessun testo,
nessun destinatario in più, nulla viene inviato.

| App | Pacchetto | BASIS |
|---|---|---|
| Gmail | `com.google.android.gm` | measured (presente sull'AVD; con `gmail kasia` va in primo piano, sull'AVD senza account mostra il tour di benvenuto) |
| Proton Mail | `ch.protonmail.android` | inferred finché T1401b non lo conferma sul telefono dell'utente |
| Outlook | `com.microsoft.office.outlook` | inferred (stessa condizione) |
| Slack | `com.Slack` | inferred (stessa condizione) |
| Webex | `com.cisco.webex.meetings` | inferred (stessa condizione) |

| Fatto | Fonte | BASIS |
|---|---|---|
| `Uri.fromParts("mailto", "a@b.it", null)` scrive `mailto:a%40b.it`: l'indirizzo si codifica con `Uri.encode(address, "@")` | `SystemIntentsTest.composeEmail_...` sull'AVD, fallito al primo giro | measured |
| Sull'AVD `Kasia Prova` aveva già l'email `kasia.prova@example.com`: nessuna riga inserita | `content query` su `data` | measured |
| `slack kasia` con Slack non installata: il ripiego per nome accetta solo match forti (esatto, prefisso, prefisso di parola), quindi stampa `Slack non è installata` e non apre altre app (prima del fix apriva `Clock` per somiglianza) | prova sull'AVD e `ContactCommandTest.fallback_aWeakMatchNeverOpensAnotherApp_aStrongOneDoes` | measured |
| Slack e Webex non aprono chat per nome: il comando lo dice e apre l'app | decisione di T1408 | measured (unit test) |
