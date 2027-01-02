# Casa: app Android e firmware ESP32-C3

Un'unica zona, "Casa": cancello e abitazione coincidono, con un solo raggio.

- **App Android** (minimo Android 14, API 34): geofence di Google Play Services, notifica "Sei vicino a casa" con il pulsante Apri, interfaccia Android Auto (categoria IoT), cronologia dei comandi, modalità test.
- **Firmware ESP32-C3 Super Mini** (ESP-IDF, NimBLE): server BLE con nonce monouso, verifica ECDSA P-256 con due chiavi pubbliche, impulso sul pulsante del telecomando, console di test via USB.

## Stato

- L'app è completa, tranne il collegamento BLE con l'ESP32, che si attiva quando la "Modalità test" viene disattivata.
- Il firmware è pronto, ma non ancora collaudato sulla board.

## Prima del primo test a casa

1. Nell'app, premere **Usa posizione GPS attuale** (da fermo, in casa), poi **Registra zona**.
2. Premere **Mostra chiave** e copiare la chiave pubblica (una per telefono).
3. Collegare l'ESP32-C3 via USB e aprire il monitor seriale:
   - `idf.py set-target esp32c3`
   - `idf.py build flash monitor`
4. Nella console registrare le chiavi:
   - `pubkey 0 <hex del primo telefono>`
   - `pubkey 1 <hex del secondo telefono>`
5. Controllare con `status`: la simulazione del relè deve essere **ON** (default).
6. Con `open` il LED di bordo lampeggia: è l'impulso simulato.
7. Collegare l'optoaccoppiatore al GPIO4 solo dopo aver verificato il punto 6. Poi con `dryrun off` l'impulso andrà al pulsante del telecomando.

## Comandi della console

| Comando | Effetto |
| --- | --- |
| `help` | elenca i comandi |
| `status` | stato della simulazione e delle chiavi |
| `pubkey <0\|1> <hex>` | registra la chiave pubblica di un telefono |
| `pubkey clear <0\|1>` | rimuove una chiave |
| `nonce` | genera un nonce di prova |
| `dryrun on\|off` | simulazione (LED) o pulsante reale (GPIO4) |
| `open` | prova locale dell'impulso |
| `reboot` | riavvio |

## Connessione e sicurezza

- Il telefono e l'ESP32 si associano una sola volta (bonding cifrato).
- Ogni comando richiede un nonce fresco (validità 30 secondi, monouso) e una firma ECDSA del telefono.
- Sull'ESP32 non ci sono segreti: solo le chiavi pubbliche dei due telefoni.
- Dopo cinque firme sbagliate in un minuto, l'ESP32 non accetta comandi per un po'.

## Aggiornamento via Wi-Fi (OTA)

1. Una volta sola, dalla console USB: `otapass <password>` (almeno 8 caratteri, senza spazi).
2. Tieni premuto **BOOT** per 3 secondi (a scheda già accesa): il LED lampeggia.
3. Collegati alla rete `Casa-OTA` e apri `http://192.168.4.1`.
4. Carica `casa_esp32c3.bin` (**non** il file `-completo.bin`).

La rete resta attiva 5 minuti. Se il nuovo firmware si riavvia nei primi 30 secondi, torna il precedente.

## Build

- **App**: il workflow `android.yml` compila l'APK debug a ogni push.
- **Firmware**: il workflow `firmware.yml` compila il firmware ESP-IDF v5.3 per esp32c3 e carica i `.bin`.

Da verificare al primo build: la chiave `CONFIG_BT_NIMBLE_*` e i nomi delle API NimBLE, che possono cambiare tra versioni di ESP-IDF.
