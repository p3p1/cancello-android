package dev.p3p1.cancello

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

/** Schermata principale: apertura in primo piano, stato, cronologia, zona casa e impostazioni avanzate. */
class MainActivity : ComponentActivity() {

    private lateinit var subtitleText: TextView
    private lateinit var stateText: TextView
    private lateinit var logText: TextView
    private lateinit var keyText: TextView
    private lateinit var latInput: EditText
    private lateinit var lngInput: EditText
    private lateinit var radiusInput: EditText
    private lateinit var openButton: MaterialButton
    private lateinit var modeButton: MaterialButton

    private val requestBasic = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }

    private val requestBackground = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KeyStoreSigner.ensureKey()

        subtitleText = text(15f, secondary = true)
        stateText = text(15f)
        logText = text(14f, secondary = true)
        keyText = text(12f, secondary = true).apply { setTextIsSelectable(true) }
        latInput = numberField("Latitudine")
        lngInput = numberField("Longitudine")
        radiusInput = numberField("Raggio in metri")
        openButton = filled("Apri casa") { openHome() }
        modeButton = outlined("") { toggleMode() }

        GateSettings.load(this)?.let { (lat, lng, radius) ->
            latInput.setText(lat.toString())
            lngInput.setText(lng.toString())
            radiusInput.setText(radius.toString())
        }

        val page = column().apply {
            addView(header())
            addView(card(
                section("Apri"),
                openButton,
                subtitleText,
            ))
            addView(card(
                section("Stato"),
                stateText,
            ))
            addView(card(
                section("Ultimi comandi"),
                logText,
            ))
            addView(card(
                section("Zona casa"),
                latInput,
                lngInput,
                radiusInput,
                outlined("Usa posizione GPS attuale") { saveCurrentLocation() },
                outlined("Salva coordinate inserite") { saveCoordinates() },
                filled("Registra zona") {
                    GateGeofence.register(this@MainActivity) { ok ->
                        toast(if (ok) "Zona registrata" else "Registrazione fallita")
                        refresh()
                    }
                },
            ))
            addView(card(
                section("Impostazioni"),
                outlined("Concedi permessi base") { requestBasicPermissions() },
                outlined("Posizione sempre") {
                    requestBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                },
                modeButton,
                outlined("Simula ingresso in casa") { NotificationHelper.showGateNearby(this@MainActivity) },
                outlined("Mostra chiave per il firmware") {
                    keyText.text = KeyStoreSigner.publicKeyDer().joinToString("") { "%02x".format(it) }
                },
                keyText,
            ))
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.casa_surface))
            addView(page)
        })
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
        val registered = GateSettings.isZoneRegistered(this)
        val test = GateSettings.isTestMode(this)

        subtitleText.text = when {
            !registered -> "Registra la zona per ricevere l'avviso di arrivo"
            test -> "Modalità simulazione: il comando non raggiunge il cancello"
            else -> "Pronta: il comando passa per l'ESP32 via BLE"
        }
        stateText.text = listOf(
            "Zona casa: " + if (registered) "registrata" else "non registrata",
            "Posizione precisa: " + if (fine) "concessa" else "mancante",
            "Posizione sempre: " + if (background) "concessa" else "mancante",
            "Modalità: " + if (test) "simulazione" else "ESP32 via BLE",
        ).joinToString("\n")
        logText.text = CommandLog.recent(this).ifEmpty { listOf("Nessun comando") }.joinToString("\n")
        modeButton.text = if (test) "Passa ad ESP32 via BLE" else "Torna alla simulazione"
    }

    private fun openHome() {
        openButton.isEnabled = false
        GateBleClient.openGate(this, "app") { ok ->
            openButton.isEnabled = true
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

    // ---- Costruzione della schermata ----

    private fun column(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(24), dp(16), dp(32))
    }

    private fun header(): TextView = TextView(this).apply {
        text = "Casa"
        textSize = 30f
        setTextColor(ContextCompat.getColor(this@MainActivity, R.color.casa_primary))
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(dp(4), 0, 0, dp(12))
    }

    private fun card(vararg children: android.view.View): MaterialCardView {
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            children.forEach { child ->
                addView(child, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) })
            }
        }
        return MaterialCardView(this).apply {
            radius = dp(16).toFloat()
            cardElevation = dp(1).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
            addView(inner)
        }
    }

    private fun section(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        setTextColor(ContextCompat.getColor(this@MainActivity, R.color.casa_primary))
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        gravity = Gravity.START
    }

    private fun text(size: Float, secondary: Boolean = false): TextView = TextView(this).apply {
        textSize = size
        if (secondary) alpha = 0.75f
    }

    private fun filled(label: String, onClick: () -> Unit): MaterialButton =
        MaterialButton(this).apply {
            text = label
            textSize = 17f
            minimumHeight = dp(56)
            setOnClickListener { onClick() }
        }

    private fun outlined(label: String, onClick: () -> Unit): MaterialButton =
        MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = label
            minimumHeight = dp(48)
            setOnClickListener { onClick() }
        }

    private fun numberField(hint: String): EditText =
        EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or
                InputType.TYPE_NUMBER_FLAG_SIGNED
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
