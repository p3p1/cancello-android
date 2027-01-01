package dev.p3p1.cancello

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/** Schermata minima per coordinate, permessi, test e chiave pubblica. */
class MainActivity : ComponentActivity() {

    private lateinit var status: TextView
    private lateinit var latInput: EditText
    private lateinit var lngInput: EditText
    private lateinit var radiusInput: EditText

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
        latInput = numberField("Latitudine cancello")
        lngInput = numberField("Longitudine cancello")
        radiusInput = numberField("Raggio in metri (consigliato 120)")

        GateSettings.load(this)?.let { (lat, lng, radius) ->
            latInput.setText(lat.toString())
            lngInput.setText(lng.toString())
            radiusInput.setText(radius.toString())
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(latInput)
            addView(lngInput)
            addView(radiusInput)
            addView(button("Salva coordinate inserite") { saveCoordinates() })
            addView(button("Usa posizione GPS attuale") { saveCurrentLocation() })
            addView(button("1. Concedi permessi base") { requestBasicPermissions() })
            addView(button("2. Posizione sempre") {
                requestBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            })
            addView(button("3. Registra zona cancello") {
                GateGeofence.register(this@MainActivity) { ok ->
                    toast(if (ok) "Zona registrata" else "Registrazione fallita: controlla coordinate e permessi")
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

    private fun numberField(hint: String): EditText =
        EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or
                InputType.TYPE_NUMBER_FLAG_SIGNED
        }

    private fun button(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }

    private fun saveCoordinates() {
        val lat = latInput.text.toString().toDoubleOrNull()
        val lng = lngInput.text.toString().toDoubleOrNull()
        val radius = radiusInput.text.toString().toFloatOrNull()
        if (lat == null || lng == null || radius == null || lat !in -90.0..90.0 ||
            lng !in -180.0..180.0 || radius <= 0f
        ) {
            toast("Coordinate o raggio non validi")
            return
        }
        GateSettings.save(this, lat, lng, radius)
        toast("Coordinate salvate")
    }

    /** Legge il GPS del telefono (da fermo davanti al cancello) e salva la posizione. */
    private fun saveCurrentLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            toast("Concedi prima la posizione precisa")
            return
        }
        val radius = radiusInput.text.toString().toFloatOrNull() ?: GateSettings.DEFAULT_RADIUS_M
        LocationServices.getFusedLocationProviderClient(this)
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { location ->
                if (location == null) {
                    toast("Posizione non disponibile, riprova all'aperto")
                    return@addOnSuccessListener
                }
                latInput.setText(location.latitude.toString())
                lngInput.setText(location.longitude.toString())
                radiusInput.setText(radius.toString())
                GateSettings.save(this, location.latitude, location.longitude, radius)
                toast("Posizione salvata")
            }
            .addOnFailureListener { toast("Errore GPS: ${it.message}") }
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
        val configured = if (GateSettings.load(this) != null) "ok" else "mancano"
        status.text = "Posizione precisa: ${if (fine) "ok" else "manca"}\n" +
            "Posizione in background: ${if (background) "ok" else "manca"}\n" +
            "Coordinate cancello: $configured"
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
