package dev.p3p1.cancello

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/** Zona casa, permessi, modalità di test e chiave pubblica. */
class SettingsActivity : ComponentActivity() {

    private lateinit var permissionText: TextView
    private lateinit var latInput: EditText
    private lateinit var lngInput: EditText
    private lateinit var radiusInput: EditText
    private lateinit var modeButton: TextView

    private val requestBasic = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }

    private val requestBackground = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        permissionText = label("", 15f)
        latInput = field("Latitudine")
        lngInput = field("Longitudine")
        radiusInput = field("Raggio in metri")
        modeButton = pill("") { toggleMode() }

        GateSettings.load(this)?.let { (lat, lng, radius) ->
            latInput.setText(lat.toString())
            lngInput.setText(lng.toString())
            radiusInput.setText(radius.toString())
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(20))
            addView(pill("← Indietro") { finish() }, LinearLayout.LayoutParams(-2, -2))
            addView(label("Impostazioni", 28f, bold = true), matchWidth(top = 16))
            addView(panel(
                heading("1. Permessi"),
                permissionText,
                pill("Concedi permessi base") { requestBasicPermissions() },
                pill("Posizione: consenti sempre") {
                    requestBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                },
            ), matchWidth(top = 16))
            addView(panel(
                heading("2. Zona casa"),
                latInput,
                lngInput,
                radiusInput,
                pill("Usa posizione GPS attuale") { saveCurrentLocation() },
                pill("Salva coordinate inserite") { saveCoordinates() },
                pill("Registra zona", primary = true) { registerZone() },
            ), matchWidth(top = 16))
            addView(panel(
                heading("Test"),
                modeButton,
                pill("Simula ingresso in casa") { NotificationHelper.showGateNearby(this@SettingsActivity) },
            ), matchWidth(top = 16))
            addView(panel(
                heading("ESP32"),
                pill("Copia chiave pubblica") { copyPublicKey() },
            ), matchWidth(top = 16))
        }

        val root = ScrollView(this).apply { addView(page) }
        root.padForSystemBars()
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val fine = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        val background = granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        val notifications = granted(Manifest.permission.POST_NOTIFICATIONS)
        permissionText.text = "Posizione precisa: ${yesNo(fine)}\n" +
            "Posizione sempre: ${yesNo(background)}\n" +
            "Notifiche: ${yesNo(notifications)}"
        modeButton.text =
            if (GateSettings.isTestMode(this)) "Modalità: simulazione (tocca per BLE)"
            else "Modalità: ESP32 via BLE (tocca per simulare)"
    }

    private fun granted(permission: String) =
        checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun yesNo(value: Boolean) = if (value) "concessa" else "mancante"

    private fun toggleMode() {
        GateSettings.setTestMode(this, !GateSettings.isTestMode(this))
        refresh()
    }

    private fun registerZone() {
        GateGeofence.register(this) { ok ->
            toast(if (ok) "Zona registrata" else "Registrazione fallita: controlla permessi e coordinate")
        }
    }

    private fun saveCoordinates() {
        val lat = latInput.text.toString().toDoubleOrNull()
        val lng = lngInput.text.toString().toDoubleOrNull()
        val radius = radiusInput.text.toString().toFloatOrNull()
        if (lat == null || lng == null || radius == null ||
            lat !in -90.0..90.0 || lng !in -180.0..180.0 || radius <= 0f
        ) {
            toast("Coordinate o raggio non validi")
            return
        }
        GateSettings.save(this, lat, lng, radius)
        toast("Coordinate salvate: ora registra la zona")
    }

    /** Legge il GPS del telefono (da fermo, possibilmente all'aperto) e lo salva come posizione di casa. */
    private fun saveCurrentLocation() {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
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
                toast("Posizione salvata: ora registra la zona")
            }
            .addOnFailureListener { toast("Errore GPS: ${it.message}") }
    }

    private fun requestBasicPermissions() {
        requestBasic.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        )
    }

    private fun copyPublicKey() {
        KeyStoreSigner.ensureKey()
        val hex = KeyStoreSigner.publicKeyDer().joinToString("") { "%02x".format(it) }
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Chiave pubblica Casa", hex))
        toast("Chiave copiata")
    }

    private fun heading(text: String) = label(text, 13f, R.color.casa_chip_text, bold = true)

    private fun field(hintText: String): EditText = EditText(this).apply {
        hint = hintText
        setTextColor(color(R.color.casa_text))
        setHintTextColor(color(R.color.casa_muted))
        inputType = InputType.TYPE_CLASS_NUMBER or
            InputType.TYPE_NUMBER_FLAG_DECIMAL or
            InputType.TYPE_NUMBER_FLAG_SIGNED
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
