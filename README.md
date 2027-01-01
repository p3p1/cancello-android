# Cancello Android

App Android (minimo Android 15, API 35) che:

- registra una zona attorno al cancello con il Geofencing di Google Play Services;
- mostra la notifica "Sei vicino al cancello" con il pulsante Apri;
- invia il comando all'ESP32 in auto via BLE, firmato con ECDSA P-256;
- offre la stessa azione su Android Auto (categoria IoT).

## Protocollo

1. Il telefono si connette all'ESP32 (già associato in fase di provisioning).
2. Legge il nonce casuale dalla caratteristica `CHALLENGE`.
3. Firma `nonce || "OPEN"` con la chiave privata nell'Android Keystore (non esportabile).
4. Scrive `"OPEN" || firma` sulla caratteristica `COMMAND`.
5. L'ESP32 verifica la firma con la chiave pubblica del telefono, controlla che il nonce sia valido e monouso, poi aziona il pulsante del telecomando.

Sull'ESP32 non ci sono segreti: solo le due chiavi pubbliche dei telefoni autorizzati. Il filtro sui dispositivi è quindi crittografico, non basato sul MAC.

## Configurazione prima del test

1. In `GateConfig.kt` inserire `GATE_LAT`, `GATE_LNG`, `GATE_RADIUS_M` (consigliato 120) e `ESP32_ADDRESS`.
2. Aprire l'app sul telefono, premere "4. Mostra chiave pubblica" e copiare la chiave nel firmware (una per telefono).
3. Concedere i permessi con i pulsanti 1 e 2, poi premere "3. Registra zona cancello".
4. Con il pulsante "5. Test apertura" si verifica il flusso BLE senza aspettare la zona.

## Build

Il progetto non include il wrapper Gradle. Aprirlo con Android Studio (Ladybug o successivo) e scegliere Sync, oppure generarlo con `gradle wrapper`.

## Da completare

- Coordinate reali del cancello e raggio.
- Indirizzo BLE statico e UUID definitivi, da allineare al firmware ESP32.
- Firmware ESP32 (ESP-IDF): server BLE, verifica ECDSA, lista di due chiavi pubbliche, nonce monouso.
- Validator Android Auto restrittivo prima della pubblicazione.
- Test su Desktop Head Unit (Android Studio) e misura del consumo.
