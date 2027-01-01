package dev.p3p1.cancello

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat

/** Interfaccia Android Auto, categoria IoT. Usa la stessa logica di apertura del telefono. */
class GateCarAppService : CarAppService() {

    // TODO: prima della pubblicazione sostituire con un validator restrittivo
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = HomeScreen(carContext)
    }
}

class HomeScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val icon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_gate)).build()
        val zoneIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_zone)).build()
        val registered = GateSettings.isZoneRegistered(carContext)
        val test = GateSettings.isTestMode(carContext)

        val openItem = GridItem.Builder()
            .setTitle("Apri casa")
            .setText(if (test) "Simulazione" else "ESP32 via BLE")
            .setImage(icon, GridItem.IMAGE_TYPE_ICON)
            .setOnClickListener {
                GateBleClient.openGate(carContext, "auto") { ok ->
                    CarToast.makeText(
                        carContext,
                        if (ok) "Comando inviato" else "Comando non riuscito",
                        CarToast.LENGTH_SHORT
                    ).show()
                    invalidate()
                }
            }
            .build()

        val statusItem = GridItem.Builder()
            .setTitle("Zona casa")
            .setText(if (registered) "Registrata" else "Non registrata")
            .setImage(zoneIcon, GridItem.IMAGE_TYPE_ICON)
            .setOnClickListener { invalidate() }
            .build()

        return GridTemplate.Builder()
            .setTitle("Casa")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(ItemList.Builder().addItem(openItem).addItem(statusItem).build())
            .build()
    }
}
