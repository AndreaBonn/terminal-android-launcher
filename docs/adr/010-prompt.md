# ADR 010 - Prompt personale: utente e host

Stato: accettata (T1801-T1803, 2026-12-22). Il numero è 010 perché `assets/tasks.md` riserva 009 allo sfondo (T1701).

## Decisione

Il default del prompt è `{utente}@{host}:~$`. L'utente lo sceglie con la domanda del primo avvio o con `utente <nome>`;
l'host è il nome del dispositivo. Nessun nome scritto nel codice: senza nome il prompt mostra `user`, senza nome del
dispositivo leggibile mostra `android` (`user@android:~$`, il ripiego chiesto dall'utente).

## La prova sull'AVD (T1801)

AVD `terminal-launcher` (API 35). `DeviceNameTest` (strumentato, nessun permesso nel manifest) legge
`Settings.Global.getString(resolver, DEVICE_NAME)` e lo confronta con `settings get global device_name`.

| Fatto | Fonte | BASIS |
|---|---|---|
| `DEVICE_NAME` è leggibile da un'app senza permessi su API 35 e vale `sdk_gphone64_x86_64`, uguale a `adb shell settings get global device_name` | `DeviceNameTest` verde, `settings get` | measured |
| Host disegnato: `sdk-gphone64-x86-64` (underscore a `-`, 20 caratteri) | screenshot `p18-prompt.png` | measured |
| Lettura sul Pixel 8 Pro dell'utente | T1801b | unknown |
| API 37 | nessuna immagine accesa | unknown |

`platform/DeviceName.kt` cattura `SecurityException` e torna `null` (host `android`): se un telefono lo negasse, il
ripiego è quello deciso dall'utente.

## Conseguenze

- Un `settings.json` col vecchio default fisso diventa il default nuovo; un prompt personalizzato non si tocca.
- La domanda si fa una volta (`userAsked`), anche saltandola con Invio; la risposta non passa dal dispatcher né dalla cronologia.
- I test strumentati che scrivono comandi nell'Activity reale preparano prima `userAsked=true` (`NameAsked`), altrimenti la prima riga sarebbe presa per il nome.
- `deviceName` è una lettura di `Settings.Global`, in cache nel processo di sistema e senza I/O su disco dell'app, fatta una volta nel costruttore del ViewModel sul main thread; non si è spostata altrove. Ogni `RuntimeException` del resolver dà host `android`.
- Se la prima riga dopo la domanda è un comando noto, un alias o non è un nome valido, la domanda si chiude senza nome (`userAsked=true`) e la riga va al dispatcher; lo stesso vale per un comando detto a voce. Solo un nome valido che non è un comando diventa il nome.
