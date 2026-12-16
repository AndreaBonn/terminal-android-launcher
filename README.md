# Terminal Launcher

Launcher Home per Android che si presenta come un terminale: si scrive il nome di un'app e si apre.
Niente icone, niente rete, nessuna modifica al modo in cui le app si aprono o si proteggono.

Progetto personale. Requisiti: Android 8.0 (API 26) o successivo, JDK 17+, Android SDK con platform 37.

## Prima di tutto: come tornare indietro

Il launcher del produttore resta installato e abilitato. Non disattivarlo e non nasconderlo mai: è la via di
uscita se Terminal Launcher non parte.

- Dal telefono: tendina > Impostazioni > App > App predefinite > App Home, e scegli il launcher di prima.
- Dal PC, con il telefono collegato: `make home` apre quella stessa pagina; `make uninstall` toglie Terminal
  Launcher e Android torna da solo al launcher del produttore.

## Installare e scegliere come Home

1. Sul telefono attiva Opzioni sviluppatore > Debug USB, collega il cavo e conferma l'impronta RSA di adb.
2. `make install` compila l'APK di debug e lo installa.
3. `make home` apre la pagina "App Home": scegli Terminal Launcher.
4. `make home-status` stampa l'attività che risponde al tasto Home: deve essere
   `com.github.terminallauncher/.MainActivity`.

Dopo la prima installazione prova i gesti (Home, Indietro, App recenti, tendina, impostazioni rapide) e compila
[docs/non-regressione.md](docs/non-regressione.md): una voce rossa blocca l'uso quotidiano finché non è capita.

## Comandi di sviluppo

| Comando | Cosa fa |
|---|---|
| `make setup` | compila l'APK di debug |
| `make test` | test JVM del nucleo |
| `make lint` | Android lint e controllo degli invarianti (`scripts/check_invariants.sh`) |
| `make limits` | nessun file Kotlin oltre 300 righe |
| `make perms` | permessi del manifest unito, fallisce su ciò che non è in `scripts/allowed_permissions.txt` |
| `make crashes` | crash del launcher registrati dal telefono, atteso 0 |
| `make install`, `make uninstall`, `make home`, `make home-status` | installazione e scelta della Home |

Con telefono ed emulatore collegati insieme, scegli il dispositivo con `ANDROID_SERIAL=<seriale> make ...`.
