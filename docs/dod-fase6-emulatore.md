# DoD fase 6 (widget) sull'emulatore

Eseguita il 2026-12-16 sull'AVD `terminal-launcher` (Android 15) con Terminal Launcher come Home, al posto della
prova sul telefono.

| Prova | Osservato |
|---|---|
| `widget aggiungi` senza nome | elenco dei widget installati |
| `widget aggiungi digital` senza consenso, dialogo annullato | `widget non aggiunto: permesso negato`, nessun id rimasto |
| consenso (`appwidget grantbind`, sull'AVD al posto del tocco su "consenti") e configurazione accettata | `widget aggiunto: Digital`, orologio disegnato nel pannello |
| due widget reali: `Analog` (con configurazione) e `Calendar month view` | entrambi visibili, il pannello si ferma a metà schermo e scorre |
| tastiera aperta | il prompt resta visibile sotto il pannello |
| riavvio del processo del launcher | i widget tornano |
| app del widget disinstallata (`pm uninstall -k --user 0 com.google.android.deskclock`) | `widget tolto: com.google.android.deskclock non è più installata`, `widgets.json` aggiornato |
| `make perms` | nessun permesso nuovo, `allowBackup=false` |

Da vedere sul telefono: widget di app dell'utente e il tocco reale su "consenti" nel dialogo di sistema.
