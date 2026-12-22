[English](./SECURITY.md) | **Italiano**

# Politica di sicurezza

## Versioni supportate

Il progetto è in sviluppo attivo. Non esistono tag di versione. Gli aggiornamenti di sicurezza si applicano all'ultimo commit del ramo predefinito.

## Segnalare una vulnerabilità

Per segnalare una vulnerabilità usa [GitHub Security Advisories](https://github.com/AndreaBonn/terminal-android-launcher/security/advisories/new).

Includi:

- Descrizione della vulnerabilità
- Passi per riprodurla
- Comportamento atteso e comportamento osservato
- Impatto (cosa potrebbe ottenere un attaccante)

<!-- TODO: chiedere al maintainer i tempi di risposta reali; qui non si promette alcun SLA. -->
La divulgazione pubblica coordinata avviene dopo il rilascio della correzione.

## Misure di sicurezza implementate

Ogni voce è stata controllata sul repository. `make perms` e `scripts/check_invariants.sh` sono stati eseguiti sulla build di debug e sono passati.

- **Nessun permesso INTERNET**: il manifest unito dell'APK di debug elenca solo i permessi di `scripts/allowed_permissions.txt` e `make perms` fallisce su qualunque altro (`scripts/check_perms.sh:16-22`). INTERNET non è in quell'elenco.
- **Nessun backup**: `android:allowBackup="false"` (`app/src/main/AndroidManifest.xml:40`) e una regola per Android 12+ che esclude backup cloud e trasferimento fra dispositivi (`app/src/main/res/xml/data_extraction_rules.xml`). `make perms` fallisce se allowBackup non è false (`scripts/check_perms.sh:24-26`).
- **Contatti e calendario in sola lettura**: sono dichiarati solo `READ_CONTACTS` e `READ_CALENDAR`, nessun permesso di scrittura (`app/src/main/AndroidManifest.xml:14,17`). Entrambi sono chiesti a runtime al primo uso.
- **La disinstallazione passa dal sistema**: `disinstalla` usa `REQUEST_DELETE_PACKAGES` e apre la conferma di sistema; il commento nel manifest dice che nulla viene rimosso in silenzio (`app/src/main/AndroidManifest.xml:6-7`).
- **Nessun broadcast, un solo punto per avviare attività**: `scripts/check_invariants.sh` fallisce su `sendBroadcast` ovunque e su `startActivity` fuori da `platform/SystemIntents.kt` (`scripts/check_invariants.sh:49-52`).
- **Il microfono chiede prima**: `RECORD_AUDIO` si chiede alla prima pressione del pulsante microfono, mai in background (`app/src/main/AndroidManifest.xml:8-9`).

Non verificato: il comportamento del servizio di ascolto delle notifiche (`platform.NotificationRowsListener`, esportato nel manifest alla riga 66) non è stato sottoposto ad audit per questo documento.

## Best practice per gli utenti

- Tieni abilitato il launcher del produttore: è la via di recupero se Terminal Launcher non parte.
- Concedi l'accesso alle notifiche, ai contatti e al calendario solo se usi i comandi che li richiedono (`notifiche`, `chiama`/`sms`/comandi di chat, `agenda`).

## Fuori ambito

Non sono considerati vulnerabilità per questo progetto:

- Attacchi di ingegneria sociale
- Attacchi fisici al dispositivo
- Vulnerabilità di dipendenze di terze parti già divulgate pubblicamente (vanno segnalate al maintainer a monte)
- Qualunque scenario che richieda Debug USB attivo e il computer autorizzato dal telefono

---

[Torna al README](./README.it.md)
