# Report attività

## 2026-12-16 - Notte: implementazione del piano v1 (fasi 1-7)

Branch `plan-development`, commit atomici, prove sull'emulatore `terminal-launcher` (Android 15) al posto del
telefono per scelta dell'utente.

**Fatto**
- Fase 1, nucleo terminale: launcher Home installabile, catalogo di tutte le app di tutti i profili (lavoro,
  Spazio privato, clone), lancio con il solo `startMainActivity`, `info`, `disinstalla`, `impostazioni`,
  `profilo`, `privato`, completamento, cronologia, `aiuto sistema`, Makefile con controllo degli invarianti.
- Fase 2, personalizzazione: JetBrains Mono, temi `verde`/`ambra`/`mono` in OKLCH con contrasto misurato,
  `prompt`, cursore a blocco, effetto di avvio, stati e gate visivo con render a 375 e 1280 dp.
- Fase 3, alias verso app e link con validazione degli schemi pericolosi e delle password negli URI.
- Fase 4, riga di stato con ora, data e batteria.
- Fase 5, scorciatoie delle app (`sc`).
- Fase 6, widget in un pannello comprimibile, con consenso e configurazione di sistema.
- Fase 7, `vpn su`/`giu`/`nord` verso Tailscale e NordVPN, senza permessi nuovi.
- Quattro review di fine fase con `code-reviewer`: i finding sono stati corretti come voci B del piano, con
  test che falliscono prima della correzione.

**Verifica**: 195 test JVM e 42 test strumentati verdi sull'AVD; `make lint`, `limits`, `perms` verdi.

**Aperto**
- B5: fix pronto in `.pilota/B5-application-owner.patch` (catalogo che si ferma dopo una ricreazione
  dell'Activity), test di ricreazione senza verdetto stabile.
- T701b e T703: prova di Tailscale e NordVPN, assenti sull'emulatore.
- Voci verificabili solo sul telefono, elencate nei verbali `docs/dod-fase*-emulatore.md`.
