# ADR 011 - Agenda e prossimo evento

Stato: accettata (T2001-T2003, 2026-12-22, decisione O17 dell'utente). Il numero è 011 perché 007 e 009 sono riservati ad altre note.

## Decisione

- Permesso `READ_CALENDAR` (sola lettura, nessun `WRITE_CALENDAR`), chiesto al primo `agenda` con la finestra di sistema, come i contatti. In `scripts/allowed_permissions.txt`.
- `agenda` stampa gli eventi delle prossime 48 ore raggruppati per giorno (`oggi`, `domani`, `gio 24`); `ev <ora> <titolo>` sotto la riga di stato e la fascia notifiche mostra il prossimo.
- Query `CalendarContract.Instances` con colonne esplicite, argomento bindato (`VISIBLE = ?`), solo calendari visibili, su un thread proprio (`CalendarCache`, come `ContactCache`). Nessun titolo o dato del calendario in log o file: l'unico log è il tipo dell'eccezione.
- Aggiornamento: `ContentObserver` su `CalendarContract.CONTENT_URI` (un solo reload dopo una raffica), ricarica al cambio d'ora e in `onStart`; la riga si ricalcola a ogni minuto della riga di stato, quindi passa all'evento dopo quando il primo finisce.
- Evento di tutto il giorno: coppia di mezzanotti UTC, tenuta come data di calendario in ogni fuso. La finestra della query è più larga di un giorno per lato, poi il core tiene solo ciò che finisce dopo ora e inizia entro 48 ore.
- Nella riga un evento con ora vince su uno di tutto il giorno (una festa non nasconde il dentista); un evento già iniziato e non finito conta come prossimo.

## Comandi per l'emulatore (calendario locale, scritto con il WRITE_CALENDAR della shell)

```
adb shell content insert --uri "'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=terminal-test&account_type=LOCAL'" \
  --bind account_name:s:terminal-test --bind account_type:s:LOCAL --bind name:s:terminal-test --bind calendar_displayName:s:terminal-test \
  --bind calendar_color:i:-16776961 --bind calendar_access_level:i:700 --bind visible:i:1 --bind sync_events:i:1 --bind ownerAccount:s:terminal-test
adb shell content insert --uri content://com.android.calendar/events --bind calendar_id:l:<id> --bind title:s:Dentista \
  --bind dtstart:l:<ms> --bind dtend:l:<ms> --bind eventTimezone:s:Europe/Rome --bind allDay:i:0
adb shell content delete --uri "'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=terminal-test&account_type=LOCAL'" --where _id=<id>
```

Gli argomenti di `content` si dividono sugli spazi: titoli di una parola. `CalendarFixture` (androidTest) li esegue; i test creano e rimuovono il proprio calendario, e nessun evento di prova resta sull'AVD.

## Prova (AVD 35)

| Fatto | BASIS |
|---|---|
| `CalendarSourceTest` 7/7 e `AgendaScreenTest` 2/2 verdi, skipped=0 | measured |
| Con permesso revocato `agenda` apre la finestra di sistema, dopo Allow stampa `oggi / 19:37 Dentista / domani / 17:37 Riunione` e la riga `ev 19:37 Dentista` compare sotto la riga di stato (`/tmp/claude-1000/p20-agenda.png`) | measured |
| Telefono reale dell'utente, altri provider (Google Calendar sincronizzato) | unknown |
