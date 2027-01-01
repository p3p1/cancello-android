package dev.p3p1.cancello

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts

/** Schermata minima per i passaggi di configurazione e i test. */
class MainActivity : Activity() {

    private lateinit var status: TextView

    private val requestBasic = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { updateStatus() }

    private val requestBackground = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { updateStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KeyStoreSigner.ensureKey()

        status = TextView(this).apply { setTextIsSelectable(true) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(button("1. Concedi permessi base") { requestBasicPermissions() })
            addView(button("2. Posizione sempre") {
                requestBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            })
            addView(button("3. Registra zona cancello") {
                GateGeofence.register(this@MainActivity) { ok ->
                    toast(if (ok) "Zona registrata" else "Registrazione fallita")
                }
            })
            addView(button("4. Mostra chiave pubblica") {
                status.text = KeyStoreSigner.publicKeyDer()
                    .joinToString("") { "%02x".format(it) }
            })
            addView(button("5. Test apertura") {
                GateBleClient.openGate(this@MainActivity) { ok ->
                    NotificationHelper.showResult(this@MainActivity, ok)
                    toast(if (ok) "Comando inviato" else "Cancello non raggiungibile")
                }
            })
        }
        setContentView(root)
        updateStatus()
    }

    private fun button(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }

    private fun requestBasicPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
        if (Build.VERSION.SDK_INT >= 33) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        requestBasic.launch(permissions.toTypedArray())
    }

    private fun updateStatus() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val background = checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        status.text = "Posizione precisa: ${if (fine) "ok" else "manca"}\n" +
            "Posizione in background: ${if (background) "ok" else "manca"}"
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
