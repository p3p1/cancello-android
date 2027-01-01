package dev.p3p1.cancello

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/** Registra e rimuove la zona "casa" con il Geofencing di Google. */
object GateGeofence {

    @SuppressLint("MissingPermission")
    fun register(context: Context, onResult: (Boolean) -> Unit) {
        val (lat, lng, radius) = GateSettings.load(context) ?: run {
            GateSettings.setZoneRegistered(context, false)
            onResult(false)
            return
        }
        val geofence = Geofence.Builder()
            .setRequestId(GateConfig.GEOFENCE_ID)
            .setCircularRegion(lat, lng, radius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
            .build()

        val request = GeofencingRequest.Builder()
            .addGeofence(geofence)
            .build()

        LocationServices.getGeofencingClient(context)
            .addGeofences(request, pendingIntent(context))
            .addOnSuccessListener {
                GateSettings.setZoneRegistered(context, true)
                onResult(true)
            }
            .addOnFailureListener {
                GateSettings.setZoneRegistered(context, false)
                onResult(false)
            }
    }

    fun unregister(context: Context) {
        LocationServices.getGeofencingClient(context).removeGeofences(pendingIntent(context))
        GateSettings.setZoneRegistered(context, false)
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java)
        // Play Services deve poter scrivere nell'intent: serve FLAG_MUTABLE
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }
}
