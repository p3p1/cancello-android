package dev.p3p1.cancello

import java.util.UUID

/**
 * Parametri di configurazione. I valori segnaposto vanno sostituiti
 * prima del primo test reale.
 */
object GateConfig {
    // Coordinate del cancello (SEGNAPOSTO: inserire i valori reali)
    const val GATE_LAT = 0.0
    const val GATE_LNG = 0.0
    const val GATE_RADIUS_M = 120f

    // Indirizzo BLE random statico dell'ESP32 in auto (SEGNAPOSTO)
    const val ESP32_ADDRESS = "C0:DE:00:00:00:01"

    // UUID del servizio e delle caratteristiche (devono coincidere con il firmware)
    val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val CHALLENGE_UUID: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
    val COMMAND_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")

    const val CMD_OPEN = "OPEN"
    const val MTU = 128
    const val BLE_TIMEOUT_MS = 10_000L

    const val GEOFENCE_ID = "cancello"
    const val NOTIF_CHANNEL = "cancello"
}
