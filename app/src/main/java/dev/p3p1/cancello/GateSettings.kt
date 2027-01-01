package dev.p3p1.cancello

import android.content.Context
import androidx.core.content.edit

/**
 * Coordinate e raggio del cancello, salvati sul telefono e inseriti dall'app.
 * Non vanno nel firmware: il geofence è calcolato dal telefono.
 */
object GateSettings {
    private const val PREFS = "cancello_settings"
    private const val KEY_LAT = "gate_lat"
    private const val KEY_LNG = "gate_lng"
    private const val KEY_RADIUS = "gate_radius"
    const val DEFAULT_RADIUS_M = 120f

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, lat: Double, lng: Double, radiusM: Float) {
        prefs(context).edit {
            putString(KEY_LAT, lat.toString())
            putString(KEY_LNG, lng.toString())
            putFloat(KEY_RADIUS, radiusM)
        }
    }

    /** Coordinate salvate, oppure null se non sono ancora state inserite. */
    fun load(context: Context): Triple<Double, Double, Float>? {
        val p = prefs(context)
        val lat = p.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = p.getString(KEY_LNG, null)?.toDoubleOrNull() ?: return null
        val radius = p.getFloat(KEY_RADIUS, 120f)
        return Triple(lat, lng, radius)
    }
}
