package dev.p3p1.cancello

import android.content.Context
import androidx.core.content.edit

/**
 * Impostazioni salvate sul telefono: posizione di casa, raggio,
 * stato della zona e modalità di test (senza ESP32).
 */
object GateSettings {
    private const val PREFS = "casa_settings"
    private const val KEY_LAT = "lat"
    private const val KEY_LNG = "lng"
    private const val KEY_RADIUS = "radius"
    private const val KEY_TEST = "test_mode"
    private const val KEY_ZONE = "zone_registered"
    const val DEFAULT_RADIUS_M = 120f

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, lat: Double, lng: Double, radiusM: Float) {
        prefs(context).edit {
            putString(KEY_LAT, lat.toString())
            putString(KEY_LNG, lng.toString())
            putFloat(KEY_RADIUS, radiusM)
        }
    }

    /** Posizione salvata, oppure null se non è ancora stata impostata. */
    fun load(context: Context): Triple<Double, Double, Float>? {
        val p = prefs(context)
        val lat = p.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = p.getString(KEY_LNG, null)?.toDoubleOrNull() ?: return null
        return Triple(lat, lng, p.getFloat(KEY_RADIUS, DEFAULT_RADIUS_M))
    }

    /** Di default attiva: finché l'ESP32 non è collegato, l'apertura è simulata. */
    fun isTestMode(context: Context): Boolean = prefs(context).getBoolean(KEY_TEST, true)

    fun setTestMode(context: Context, on: Boolean) {
        prefs(context).edit { putBoolean(KEY_TEST, on) }
    }

    fun isZoneRegistered(context: Context): Boolean = prefs(context).getBoolean(KEY_ZONE, false)

    fun setZoneRegistered(context: Context, on: Boolean) {
        prefs(context).edit { putBoolean(KEY_ZONE, on) }
    }
}
