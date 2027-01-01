package dev.p3p1.cancello

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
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

/** Schermata principale: stato, apertura, cronologia, zona casa, test e permessi. */
class MainActivity : ComponentActivity() {

    private lateinit var stateText: TextView
    private lateinit var logText: TextView
    private lateinit var keyText: TextView
    private lateinit var latInput: EditText
    private lateinit var lngInput: EditText
    private lateinit var radiusInput: EditText
    private lateinit var modeButton: Button

    private val requestBasic = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }

    private val requestBackground = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KeyStoreSigner.ensureKey()

        stateText = body()
        logText = body()
        keyText = body().apply { setTextIsSelectable(true) }
        latInput = numberField("Latitudine")
        lngInput = numberField("Longitudine")
        radiusInput = numberField("Raggio in metri")
        modeButton = button("") { toggleMode() }

        GateSettings.load(this)?.let { (lat, lng, radius) ->
            latInput.setText(lat.toString())
            lngInput.setText(lng.toString())
            radiusInput.setText(radius.toString())
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(title("Casa"))
            addView(section("Stato"))
            addView(stateText)
            addView(button("Apri casa") { openHome() })
            addView(section("Ultimi comandi"))
            addView(logText)
            addView(section("Zona casa"))
            addView(latInput)
            addView(lngInput)
            addView(radiusInput)
            addView(button("Salva coordinate inserite") { saveCoordinates() })
            addView(button("Usa posizione GPS attuale") { saveCurrentLocation() })
            addView(button("Registra zona") {
                GateGeofence.register(this@MainActivity) { ok ->
                    toast(if (ok) "Zona registrata" else "Registrazione fallita")
                    refresh()
                }
            })
            addView(section("Test"))
            addView(modeButton)
            addView(button("Simula ingresso in casa") { NotificationHelper.showGateNearby(this@MainActivity) })
            addView(section("Permessi"))
            addView(button("Concedi permessi base") { requestBasicPermissions() })
            addView(button("Posizione sempre") {
                requestBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            })
            addView(section("Chiave pubblica per il firmware"))
            addView(button("Mostra chiave") {
                keyText.text = KeyStoreSigner.publicKeyDer().joinToString("") { "%02x".format(it) }
            })
            addView(keyText)
        }

        setContentView(ScrollView(this).apply { addView(content) })
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val background = checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val zone = if (GateSettings.isZoneRegistered(this)) "registrata" else "non registrata"
        val mode = if (GateSettings.isTestMode(this)) "simulazione, ESP32 non collegato" else "ESP32 via BLE"
        stateText.text = "Zona casa: $zone\n" +
            "Posizione precisa: ${if (fine) "ok" else "manca"}\n" +
            "Posizione in background: ${if (background) "ok" else "manca"}\n" +
            "Modalità: $mode"
        logText.text = CommandLog.recent(this).ifEmpty { listOf("Nessun comando") }.joinToString("\n")
        modeButton.text = if (GateSettings.isTestMode(this)) "Passa ad ESP32 via BLE" else "Torna alla simulazione"
    }

    private fun openHome() {
        GateBleClient.openGate(this, "app") { ok ->
            toast(if (ok) "Comando inviato" else "Comando non riuscito")
            refresh()
        }
    }

    private fun toggleMode() {
        GateSettings.setTestMode(this, !GateSettings.isTestMode(this))
        refresh()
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
        toast("Coordinate salvate: registra di nuovo la zona")
        refresh()
    }

    /** Legge il GPS del telefono (da fermo, possibilmente all'aperto) e lo salva come posizione di casa. */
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
                toast("Posizione salvata: registra di nuovo la zona")
                refresh()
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

    private fun title(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 24f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, 0, 0, 24)
    }

    private fun section(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.START
        setPadding(0, 32, 0, 8)
    }

    private fun body(): TextView = TextView(this).apply {
        textSize = 16f
        setPadding(0, 8, 0, 16)
    }

    private fun button(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }

    private fun numberField(hint: String): EditText =
        EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or
                InputType.TYPE_NUMBER_FLAG_SIGNED
        }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
