package com.btguardian.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log

/**
 * Gestionnaire BLE : scan de proximité (~20 m, RSSI >= -80 dBm) puis
 * connexion GATT au boîtier ESP32 et commandes (PIN, volume, verrou, relais).
 */
class BleManager(
    private val context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onScanResult(device: BluetoothDevice, rssi: Int)
        fun onConnected()
        fun onDisconnected()
        fun onAuthenticated(ok: Boolean)
        fun onStatusUpdate(json: String)
        fun onVolumeRead(volume: Int)
        fun onError(message: String)
    }

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager.adapter
    private val scanner: BluetoothLeScanner?
        get() = adapter?.bluetoothLeScanner

    private var gatt: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    val isBluetoothEnabled: Boolean
        get() = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan() {
        val sc = scanner ?: run {
            listener.onError("Bluetooth indisponible")
            return
        }
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(GattAttributes.SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val rssi = result.rssi
                // Filtre de proximité : seuil -80 dBm ≈ 20 m en champ libre.
                if (rssi >= -80) {
                    listener.onScanResult(result.device, rssi)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                listener.onError("Échec du scan BLE : $errorCode")
            }
        }
        sc.startScan(listOf(filter), settings, scanCallback)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanCallback?.let { scanner?.stopScan(it) }
        scanCallback = null
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        stopScan()
        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
    }

    @SuppressLint("MissingPermission")
    private fun write(charUuid: UUID, value: ByteArray) {
        val g = gatt ?: run {
            listener.onError("Non connecté")
            return
        }
        val svc = g.getService(GattAttributes.SERVICE_UUID) ?: run {
            listener.onError("Service introuvable")
            return
        }
        val ch = svc.getCharacteristic(charUuid) ?: run {
            listener.onError("Caractéristique introuvable")
            return
        }
        ch.value = value
        g.writeCharacteristic(ch)
    }

    fun sendPin(pin: String) = write(GattAttributes.CHAR_PIN, pin.toByteArray())
    fun sendVolume(volume: Int) =
        write(GattAttributes.CHAR_VOLUME, byteArrayOf(volume.toByte()))

    fun sendLock(enabled: Boolean) =
        write(GattAttributes.CHAR_LOCK, byteArrayOf(if (enabled) 1 else 0))

    fun sendRelay(on: Boolean) =
        write(GattAttributes.CHAR_RELAY, byteArrayOf(if (on) 1 else 0))

    @SuppressLint("MissingPermission")
    fun readVolume() {
        val g = gatt ?: return
        val svc = g.getService(GattAttributes.SERVICE_UUID) ?: return
        val ch = svc.getCharacteristic(GattAttributes.CHAR_VOLUME) ?: return
        g.readCharacteristic(ch)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                mainHandler.post { listener.onConnected() }
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                mainHandler.post { listener.onDisconnected() }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post { listener.onError("Découverte de services échouée") }
                return
            }
            // Active les notifications sur le caractère d'état.
            val statusCh = g.getService(GattAttributes.SERVICE_UUID)
                ?.getCharacteristic(GattAttributes.CHAR_STATUS)
            statusCh?.let {
                g.setCharacteristicNotification(it, true)
                val cccd = it.getDescriptor(GattAttributes.CCCD_UUID)
                cccd?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                g.writeDescriptor(cccd)
            }
            // Lit le volume calibré courant.
            readVolume()
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post {
                    listener.onError("Échec d'écriture ${characteristic.uuid}")
                }
            }
        }

        // Variante dépréciée (Android < 13) — gardée pour la compatibilité.
        @Deprecated("Utilisé sur Android < 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) { /* voir surcharge ci-dessus sur API 33+ */ }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            handleRead(characteristic, status)
        }

        @Deprecated("Utilisé sur Android < 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            handleRead(characteristic, BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleChanged(characteristic, value)
        }

        @Deprecated("Utilisé sur Android < 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            handleChanged(characteristic, characteristic.value ?: byteArrayOf())
        }

        private fun handleRead(
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (characteristic.uuid == GattAttributes.CHAR_VOLUME &&
                status == BluetoothGatt.GATT_SUCCESS
            ) {
                val v = characteristic.value?.firstOrNull()?.toInt()?.and(0xFF) ?: 0
                mainHandler.post { listener.onVolumeRead(v) }
            }
        }

        private fun handleChanged(
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            val str = String(value)
            mainHandler.post {
                when (characteristic.uuid) {
                    GattAttributes.CHAR_STATUS -> listener.onStatusUpdate(str)
                    GattAttributes.CHAR_PIN ->
                        listener.onAuthenticated(str.trim() == "OK")
                    else -> { /* ignoré */ }
                }
            }
        }
    }
}
