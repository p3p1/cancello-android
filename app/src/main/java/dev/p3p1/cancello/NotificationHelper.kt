package dev.p3p1.cancello

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat

object NotificationHelper {
    private const val ID_NEARBY = 1
    private const val ID_RESULT = 2

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(GateConfig.NOTIF_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    GateConfig.NOTIF_CHANNEL,
                    "Cancello",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
    }

    /** Notifica "sei vicino al cancello" con il pulsante Apri. */
    fun showGateNearby(context: Context) {
        ensureChannel(context)
        val openIntent = Intent(context, OpenGateReceiver::class.java)
        val openPending = PendingIntent.getBroadcast(
            context, 0, openIntent, PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, GateConfig.NOTIF_CHANNEL)
            .setSmallIcon(R.drawable.ic_gate)
            .setContentTitle("Cancello")
            .setContentText("Sei vicino al cancello")
            .setAutoCancel(true)
            .addAction(0, "Apri", openPending)
            .build()
        post(context, ID_NEARBY, notification)
    }

    fun showResult(context: Context, ok: Boolean) {
        ensureChannel(context)
        val text = if (ok) "Comando inviato" else "Cancello non raggiungibile"
        val notification = NotificationCompat.Builder(context, GateConfig.NOTIF_CHANNEL)
            .setSmallIcon(R.drawable.ic_gate)
            .setContentTitle("Cancello")
            .setContentText(text)
            .setTimeoutAfter(5_000)
            .build()
        post(context, ID_RESULT, notification)
    }

    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            context.getSystemService(NotificationManager::class.java).notify(id, notification)
        }
    }
}
