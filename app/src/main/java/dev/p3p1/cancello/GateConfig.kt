package dev.p3p1.cancello

import java.util.UUID

/**
 * Parametri di configurazione. "Casa" è l'unica zona: cancello e abitazione
 * coincidono, quindi un solo geofence e un solo raggio.
 */
object GateConfig {
    const val GEOFENCE_ID = "casa"
    const val NOTIF_CHANNEL = "casa"
    const val DEVICE_NAME = "Casa-ESP32"

    // Indirizzo BLE random statico dell'ESP32 (deve coincidere con il firmware)
    const val ESP32_ADDRESS = "C0:DE:00:00:00:01"

    // UUID di servizio e caratteristiche (devono coincidere con il firmware)
    val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val CHALLENGE_UUID: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
    val COMMAND_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")

    const val CMD_OPEN = "OPEN"
    const val MTU = 128
    const val BLE_TIMEOUT_MS = 10_000L
}
