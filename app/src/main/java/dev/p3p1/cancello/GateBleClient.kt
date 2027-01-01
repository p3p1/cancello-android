package dev.p3p1.cancello

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * Apertura di casa.
 * In modalità test l'apertura è simulata (nessun ESP32 collegato).
 * Fuori dalla modalità test:
 * 1. connessione BLE all'ESP32 (già associato)
 * 2. lettura del nonce dalla caratteristica CHALLENGE
 * 3. firma ECDSA di (nonce || comando) con la chiave nel Keystore
 * 4. scrittura di (comando || firma) sulla caratteristica COMMAND
 */
@SuppressLint("MissingPermission")
object GateBleClient {
    private val main = Handler(Looper.getMainLooper())

    fun openGate(context: Context, source: String = "app", done: (Boolean) -> Unit) {
        val finish: (Boolean) -> Unit = { ok ->
            CommandLog.add(context, source, ok)
            done(ok)
        }

        if (GateSettings.isTestMode(context)) {
            main.postDelayed({ finish(true) }, 300)
            return
        }

        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null || !adapter.isEnabled) {
            finish(false)
            return
        }
        val device = adapter.getRemoteDevice(GateConfig.ESP32_ADDRESS)
        OpenSession(context, device, finish).start()
    }

    private class OpenSession(
        private val context: Context,
        private val device: BluetoothDevice,
        private val done: (Boolean) -> Unit,
    ) : BluetoothGattCallback() {

        private var gatt: BluetoothGatt? = null
        private var finished = false
        private var pendingPayload: ByteArray = byteArrayOf()
        private val timeout = Runnable { finish(false) }

        fun start() {
            main.postDelayed(timeout, GateConfig.BLE_TIMEOUT_MS)
            gatt = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE)
        }

        private fun finish(ok: Boolean) {
            if (finished) return
            finished = true
            main.removeCallbacks(timeout)
            gatt?.close()
            done(ok)
        }

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                gatt.discoverServices()
            } else {
                finish(false)
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val challenge = gatt.getService(GateConfig.SERVICE_UUID)
                ?.getCharacteristic(GateConfig.CHALLENGE_UUID)
            if (status != BluetoothGatt.GATT_SUCCESS || challenge == null) {
                finish(false)
                return
            }
            gatt.readCharacteristic(challenge)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                finish(false)
                return
            }
            val command = GateConfig.CMD_OPEN.toByteArray(Charsets.US_ASCII)
            val signature = KeyStoreSigner.sign(value + command)
            pendingPayload = command + signature
            // La firma supera i 20 byte di default: serve un MTU più ampio
            gatt.requestMtu(GateConfig.MTU)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            val command = gatt.getService(GateConfig.SERVICE_UUID)
                ?.getCharacteristic(GateConfig.COMMAND_UUID)
            if (command == null) {
                finish(false)
                return
            }
            val result = gatt.writeCharacteristic(
                command,
                pendingPayload,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            )
            if (result != BluetoothStatusCodes.SUCCESS) finish(false)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            finish(status == BluetoothGatt.GATT_SUCCESS)
        }
    }
}
