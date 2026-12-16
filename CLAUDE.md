# Terminal Launcher

Launcher Home Android a riga di comando, solo testo, senza permesso INTERNET.

## Struttura

- `app/src/main/kotlin/com/github/terminallauncher/`
  - `core/`: Kotlin puro, nessun import `android.*`, testato con JUnit sulla JVM (`app/src/test/`)
  - `platform/`: I/O Android (LauncherApps, intent, file), testato sull'emulatore (`app/src/androidTest/`)
  - `ui/`: Compose
- Piano e task: `assets/plan.md`, `assets/tasks.md` (fuori da git per scelta dell'utente)

## Comandi

- `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, `./gradlew connectedDebugAndroidTest`
- AVD di sviluppo: `terminal-launcher` (Android 15, API 35)

## Invarianti (assets/plan.md)

- I1 un solo `startMainActivity`, in `platform/AppLauncher.kt`
- I2 niente INTERNET, `allowBackup=false`
- I4 `startActivity(` solo in `platform/SystemIntents.kt`, mai `sendBroadcast(`
  (anche `startShortcut` solo in `platform/LauncherShortcutSource.kt`, `startIntentSender` solo in
  `platform/ProfileManager.kt`; controllati da `scripts/check_invariants.sh`, testato da `scripts/test_check_invariants.sh`)
- I5 niente keyguard, biometria, accessibilità, overlay

## Convenzioni

Comandi e messaggi utente in italiano (A7); codice, commenti e commit in inglese. File <= 300 righe,
funzioni <= 30 righe.
