<div align="center">

[![CI](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml/badge.svg)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![Tests](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/AndreaBonn/terminal-android-launcher/main/badges/test-badge.json)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![Coverage](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/AndreaBonn/terminal-android-launcher/main/badges/coverage-badge.json)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![Android Lint](https://img.shields.io/badge/lint-Android%20Lint-3DDC84?logo=android&logoColor=white)](https://github.com/AndreaBonn/terminal-android-launcher/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Security policy](https://img.shields.io/badge/security-policy-brightgreen.svg)](./SECURITY.it.md)

</div>

[English](./README.md) | **Italiano**

# Terminal Launcher

Una Home per Android che si presenta come un terminale: si scrive il nome di un'app e si apre. Solo testo, niente icone da cercare e nessun permesso INTERNET.

![Terminal Launcher sull'emulatore Android: l'elenco stampato dal comando widget aggiungi, con righe numerate raggruppate per app, e i pulsanti dei comandi sopra il prompt](./docs/assets/widget-add-list.png)

Lo screenshot è preso dall'emulatore Android (AVD `terminal-launcher`, Android 15). Interfaccia e parole dei comandi sono in italiano.

## Il primo minuto

Quando Terminal Launcher è la tua Home (vedi [Installazione](#installazione)), il tasto Home mostra un prompt.

1. Scrivi una parte del nome di un'app, per esempio `cam`. Il testo grigio completa la parola; i pulsanti sopra il prompt propongono comandi e app. Toccane uno, oppure premi Invio.
2. Scrivi `ls` per stampare tutte le app in un elenco numerato. Tocca una riga per aprire quell'app, oppure scrivi `apri 3` per aprire la numero 3.
3. Scrivi un comando senza altro, per esempio `tema` o `sfondo`. Invece di un errore ottieni un menu delle azioni possibili. Tocca una riga.
4. Scrivi `aiuto` per l'elenco dei comandi, oppure `aiuto widget` per un comando solo, con esempi.

Le righe che si limitano a mostrare qualcosa (aprire un'app, stampare un elenco) partono appena le tocchi. Quelle che cambiano o cancellano qualcosa (`widget rimuovi 2`, `rm alert 2`, `disinstalla`) mettono il comando nel prompt e aspettano Invio.

Widget: `widget` apre la pagina dei widget, che ha sempre una riga `[+ aggiungi]`. `widget aggiungi` stampa i widget installabili raggruppati per app; tocca una riga, oppure scrivi `widget aggiungi 3`. Per toglierne uno, tienilo premuto sulla pagina dei widget e tocca `[rimuovi]`: il comando finisce nel prompt e parte quando premi Invio.

## Prima di tutto: come tornare indietro

Il launcher del produttore resta installato e abilitato. Non disattivarlo e non nasconderlo: è la via di uscita se Terminal Launcher non parte.

- Dal telefono: tendina > Impostazioni > App > App predefinite > App Home, e scegli il launcher di prima.
- Dal PC, con il telefono collegato: `make home` apre quella stessa pagina; `make uninstall` toglie Terminal Launcher e Android torna da solo al launcher del produttore.

## Funzioni

- Apre le app per nome, anche con errori di battitura (`apri <app>`, o solo il nome).
- Elenchi numerati e toccabili: `ls`, `cronologia`, `fav`, `notifiche`, contatti, widget.
- Pulsanti dei sottocomandi e completamento in grigio per i comandi che ne hanno (`widget`, `tema`, `vpn`, `profilo`, `notifiche` e altri).
- Chiamate, messaggi e chat dal prompt (`chiama`, `sms`, `whatsapp`, `telegram`, `signal`) e bozze di email (`gmail`, `protonmail`, `outlook`). Aprono il compositore, il messaggio o la bozza: niente viene inviato o chiamato al posto tuo.
- `agenda` (prossime 48 ore), `timer`, `sveglia`, `calc`, `naviga`, `cerca`, `sysinfo`.
- Pagina dei widget, controllo del profilo di lavoro e dello spazio privato, temi (`verde`, `ambra`, `mono`), prompt personalizzabile, alias, sfondo del blocco schermo in stile terminale.
- Pulsante microfono a pressione continua per i comandi vocali. I comandi che cambiano o cancellano qualcosa aspettano Invio anche se detti a voce.

L'elenco completo dei comandi, con uso ed esempi, è nell'app (`aiuto`) e in [HelpTable.kt](./app/src/main/kotlin/com/github/terminallauncher/core/HelpTable.kt).

## Stack tecnologico

- Kotlin, Jetpack Compose, Gradle (Android Gradle Plugin con il plugin Kotlin Compose)
- `minSdk` 26 (Android 8.0), `targetSdk` e `compileSdk` 37, compatibilità Java 17 per sorgenti e target
- Test unitari JUnit sulla JVM, test strumentati sull'emulatore

## Architettura

Il codice in `app/src/main/kotlin/com/github/terminallauncher/` ha tre livelli:

- `core/`: Kotlin puro, nessun import `android.*`. Parser dei comandi, tabella dei comandi, completamento, aiuto, cronologia, temi.
- `platform/`: tutto ciò che parla con Android (app del launcher, intent, file, contatti, notifiche).
- `ui/`: schermate Compose.

## Prerequisiti

- Android 8.0 (API 26) o successivo sul telefono
- JDK 17 o successivo
- Android SDK con platform 37
- `adb` e un telefono con Debug USB attivo, oppure un emulatore

## Installazione

1. Sul telefono attiva Opzioni sviluppatore > Debug USB, collega il cavo e conferma l'impronta RSA di adb.
2. `make install` compila l'APK di debug e lo installa.
3. `make home` apre la pagina "App Home": scegli Terminal Launcher.
4. `make home-status` stampa l'attività che risponde al tasto Home: deve essere `com.github.terminallauncher/.MainActivity`.

Dopo la prima installazione prova i gesti (Home, Indietro, App recenti, tendina, impostazioni rapide) e compila [docs/non-regressione.md](./docs/non-regressione.md): una voce rossa blocca l'uso quotidiano finché non è capita.

Con telefono ed emulatore collegati insieme, scegli il dispositivo con `ANDROID_SERIAL=<seriale> make ...`.

## Esecuzione locale

| Comando | Cosa fa |
|---|---|
| `make setup` | compila l'APK di debug |
| `make test` | test JVM del nucleo |
| `make lint` | limiti dimensionali, Android lint e controllo degli invarianti (`scripts/check_invariants.sh`) |
| `make limits` | nessun file Kotlin oltre 300 righe |
| `make perms` | permessi del manifest unito, fallisce su ciò che non è in `scripts/allowed_permissions.txt` |
| `make crashes` | crash del launcher registrati dal telefono, atteso 0 |
| `make release` | APK di release firmato, copiato in `dist/` (servono le proprietà Gradle `TL_KEYSTORE_*` e `TL_KEY_*`) |
| `make install`, `make uninstall`, `make home`, `make home-status` | installazione e scelta della Home |

I test strumentati si lanciano con `./gradlew connectedDebugAndroidTest` su un emulatore avviato.

## Struttura del repository

```text
app/src/main/        codice del launcher (core, platform, ui) e manifest
app/src/test/        test JVM del nucleo
app/src/androidTest/ test strumentati per l'emulatore
scripts/             controlli di invarianti, dimensioni e permessi
docs/                note sul telefono, analisi di prodotto, ADR, report attività
docs/adr/            un record di decisione per funzione (profili, widget, contatti, notifiche...)
docs/assets/         immagini usate da questo README
specs/               spec, piano e task del lavoro sui comandi usabili
```

## Testing

I test JUnit sulla JVM stanno in `app/src/test/` e si lanciano con `make test`. I test strumentati stanno in `app/src/androidTest/` e girano sull'emulatore con `./gradlew connectedDebugAndroidTest`. `make lint` esegue anche `scripts/check_invariants.sh`, che fallisce se il launcher chiama `sendBroadcast` ovunque, o `startActivity` fuori da `platform/SystemIntents.kt` (lo script ha un suo test, `scripts/test_check_invariants.sh`).

## Sicurezza

Terminal Launcher non dichiara il permesso INTERNET. Per segnalare una vulnerabilità, consulta [SECURITY.it.md](./SECURITY.it.md).

## Licenza

Distribuito con licenza [Apache 2.0](LICENSE). Le librerie incluse nell'app (AndroidX, Jetpack Compose, kotlinx.coroutines) hanno la stessa licenza.

## Sostieni il progetto

Terminal Launcher è gratuito. Se ti è utile e vuoi contribuire, puoi lasciare un'offerta tramite PayPal. L'importo lo scegli tu ed è del tutto facoltativo.

<div align="center">

[![Dona con PayPal](https://img.shields.io/badge/Dona-PayPal-00457C?logo=paypal&logoColor=white&style=for-the-badge)](https://paypal.me/AndreaBonacci19)

</div>
