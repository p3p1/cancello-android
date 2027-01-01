package dev.p3p1.cancello

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Dopo il riavvio le zone del Geofencing vanno registrate di nuovo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            GateGeofence.register(context) { /* esito ignorato al boot */ }
        }
    }
}
