package dev.p3p1.cancello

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
import android.content.Intent

/**
 * Interfaccia Android Auto, categoria IoT.
 * Stessa logica BLE dell'app sul telefono.
 */
class GateCarAppService : CarAppService() {

    // TODO: prima della pubblicazione sostituire con un validator restrittivo
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = GateScreen(carContext)
    }
}

class GateScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val icon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_gate)).build()

        val openItem = GridItem.Builder()
            .setTitle("Apri cancello")
            .setImage(icon, GridItem.IMAGE_TYPE_ICON)
            .setOnClickListener {
                GateBleClient.openGate(carContext) { ok ->
                    CarToast.makeText(
                        carContext,
                        if (ok) "Comando inviato" else "Cancello non raggiungibile",
                        CarToast.LENGTH_SHORT
                    ).show()
                }
            }
            .build()

        return GridTemplate.Builder()
            .setTitle("Cancello")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(ItemList.Builder().addItem(openItem).build())
            .build()
    }
}
