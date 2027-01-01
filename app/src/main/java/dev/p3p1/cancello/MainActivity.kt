package dev.p3p1.cancello

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity

/** Schermata principale: un grande pulsante, lo stato della zona e gli ultimi comandi. */
class MainActivity : ComponentActivity() {

    private lateinit var modeChip: TextView
    private lateinit var zoneText: TextView
    private lateinit var logBox: LinearLayout
    private lateinit var openButton: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KeyStoreSigner.ensureKey()

        val settings = ImageButton(this).apply {
            setImageResource(R.drawable.ic_tune)
            contentDescription = "Impostazioni"
            background = ripple(rounded(R.color.casa_card, 24))
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Casa", 28f, bold = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(settings, LinearLayout.LayoutParams(dp(48), dp(48)))
        }

        modeChip = label("Modalità simulazione", 13f, R.color.casa_chip_text, bold = true).apply {
            background = rounded(R.color.casa_chip, 20)
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }

        openButton = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            contentDescription = "Apri casa"
            background = ripple(GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color(R.color.casa_accent))
            })
            addView(View(this@MainActivity).apply { setBackgroundResource(R.drawable.ic_home_dark) },
                LinearLayout.LayoutParams(dp(56), dp(56)))
            addView(label("Apri", 28f, R.color.casa_on_accent, bold = true).apply { gravity = Gravity.CENTER },
                matchWidth(top = 8))
            setOnClickListener { openHome() }
        }
        val ring = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), color(R.color.casa_ring))
            }
            addView(openButton, FrameLayout.LayoutParams(dp(232), dp(232), Gravity.CENTER))
        }

        zoneText = label("", 15f, R.color.casa_muted).apply { gravity = Gravity.CENTER }

        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(ring, LinearLayout.LayoutParams(dp(272), dp(272)))
            addView(zoneText, matchWidth(top = 28))
        }

        logBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val history = panel(label("Ultimi comandi", 13f, R.color.casa_muted, bold = true), logBox)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(20))
            addView(header, matchWidth())
            addView(modeChip, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) })
            addView(center, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(history, matchWidth(top = 16))
        }

        val root = ScrollView(this).apply {
            isFillViewport = true
            addView(page)
        }
        root.padForSystemBars()
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        modeChip.visibility = if (GateSettings.isTestMode(this)) View.VISIBLE else View.INVISIBLE
        val zone = GateSettings.load(this)
        zoneText.text = if (zone != null && GateSettings.isZoneRegistered(this)) {
            val (_, _, radius) = zone
            "Zona attiva · raggio ${radius.toInt()} m"
        } else {
            "Zona non registrata · apri le impostazioni"
        }

        logBox.removeAllViews()
        val entries = CommandLog.recent(this, 3)
        if (entries.isEmpty()) {
            logBox.addView(label("Nessun comando", 15f, R.color.casa_muted))
        }
        entries.forEach { entry ->
            val result = entry.substringAfterLast(" · ")
            val info = entry.substringBeforeLast(" · ")
            val row = LinearLayout(this).apply {
                addView(label(info, 15f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(label(result, 15f,
                    if (result == "Aperto") R.color.casa_ok else R.color.casa_error, bold = true))
            }
            logBox.addView(row, matchWidth(top = 6))
        }
    }

    private fun openHome() {
        openButton.isEnabled = false
        openButton.alpha = 0.6f
        GateBleClient.openGate(this, "app") { ok ->
            runOnUiThread {
                openButton.isEnabled = true
                openButton.alpha = 1f
                Toast.makeText(
                    this,
                    if (ok) "Comando inviato" else "Comando non riuscito",
                    Toast.LENGTH_SHORT
                ).show()
                refresh()
            }
        }
    }
}
