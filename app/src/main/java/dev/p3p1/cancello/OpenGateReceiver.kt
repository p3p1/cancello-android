package dev.p3p1.cancello

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Gestisce il pulsante "Apri" della notifica. */
class OpenGateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        GateBleClient.openGate(context, "notifica") { ok ->
            NotificationHelper.showResult(context, ok)
            pending.finish()
        }
    }
}
