package com.btguardian.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.btguardian.app.databinding.ActivityMainBinding
import org.json.JSONObject

class MainActivity : AppCompatActivity(), BleManager.Listener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var ble: BleManager

    private var connected = false
    private var authenticated = false
    private val scannedAddresses = HashSet<String>()

    private val btAdapter: BluetoothAdapter?
        get() = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter

    // Action différée en attendant les permissions / le Bluetooth.
    private var pendingAction: (() -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            pendingAction?.invoke()
            pendingAction = null
        } else {
            Toast.makeText(this, "Permissions Bluetooth refusées", Toast.LENGTH_LONG).show()
        }
    }

    private val enableBtLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (btAdapter?.isEnabled == true) {
            pendingAction?.invoke()
            pendingAction = null
        } else {
            Toast.makeText(this, "Bluetooth requis", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ble = BleManager(this, this)
        bondingUi()
        setControlsEnabled(false)
    }

    private fun bondingUi() {
        binding.authButton.setOnClickListener {
            val pin = binding.pinInput.text?.toString().orEmpty()
            if (pin.length != 6) {
                Toast.makeText(this, "Le PIN doit faire 6 chiffres", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (connected) ble.sendPin(pin) else
                Toast.makeText(this, "Connectez d'abord le boîtier", Toast.LENGTH_SHORT).show()
        }

        binding.scanButton.setOnClickListener {
            withBluetooth {
                scannedAddresses.clear()
                binding.connectionStatus.text = "Recherche du boîtier (rayon 20 m)…"
                ble.startScan()
            }
        }

        binding.volumeSeekBar.setOnSeekBarChangeListener(
            object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                    updateVolumeLabel(p)
                }
                override fun onStartTrackingTouch(s: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(s: android.widget.SeekBar?) {
                    if (connected && authenticated) {
                        ble.sendVolume(binding.volumeSeekBar.progress)
                    }
                }
            }
        )

        binding.applyVolumeButton.setOnClickListener {
            if (connected && authenticated) {
                ble.sendVolume(binding.volumeSeekBar.progress)
            } else {
                Toast.makeText(this, "Authentifiez-vous d'abord", Toast.LENGTH_SHORT).show()
            }
        }

        binding.lockSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (connected && authenticated) ble.sendLock(isChecked)
        }

        binding.powerSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (connected && authenticated) ble.sendRelay(isChecked) else {
                binding.powerSwitch.isChecked = false
                Toast.makeText(this, "Authentifiez-vous d'abord", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateVolumeLabel(v: Int) {
        val percent = (v * 100) / GattAttributes.VOLUME_MAX
        binding.volumeLabel.text = "$v / ${GattAttributes.VOLUME_MAX}  ·  $percent %"
    }

    private fun setControlsEnabled(enabled: Boolean) {
        binding.applyVolumeButton.isEnabled = enabled
        binding.lockSwitch.isEnabled = enabled
        binding.powerSwitch.isEnabled = enabled
    }

    // ----- Permissions & Bluetooth -----

    private fun withBluetooth(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !hasPermissions(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        ) {
            pendingAction = action
            permissionLauncher.launch(
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            )
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            !hasPermissions(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        ) {
            pendingAction = action
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
            return
        }
        if (btAdapter?.isEnabled != true) {
            pendingAction = action
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        action()
    }

    private fun hasPermissions(vararg perms: String): Boolean =
        perms.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    // ----- BleManager.Listener -----

    @SuppressLint("MissingPermission")
    override fun onScanResult(device: BluetoothDevice, rssi: Int) {
        if (scannedAddresses.contains(device.address)) return
        scannedAddresses.add(device.address)
        ble.stopScan()
        binding.connectionStatus.text = "Boîtier détecté, connexion…"
        binding.deviceInfo.text = "Adresse : ${device.address}  ·  RSSI : $rssi dBm"
        ble.connect(device)
    }

    override fun onConnected() {
        connected = true
        authenticated = false
        runOnUiThread {
            binding.connectionStatus.text = "Connecté — authentification requise"
            Toast.makeText(this, "Connecté. Saisissez le PIN.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDisconnected() {
        connected = false
        authenticated = false
        runOnUiThread {
            binding.connectionStatus.text = "Déconnecté"
            setControlsEnabled(false)
            binding.authButton.isEnabled = true
        }
    }

    override fun onAuthenticated(ok: Boolean) {
        authenticated = ok
        runOnUiThread {
            if (ok) {
                binding.connectionStatus.text = "Authentifié ✓"
                binding.authButton.isEnabled = false
                setControlsEnabled(true)
                ble.readVolume()
                Toast.makeText(this, "Authentification réussie", Toast.LENGTH_SHORT).show()
            } else {
                binding.connectionStatus.text = "PIN incorrect"
                Toast.makeText(this, "Code PIN incorrect", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onStatusUpdate(json: String) {
        runOnUiThread { applyStatus(json) }
    }

    private fun applyStatus(json: String) {
        binding.statusText.text = json
        try {
            val o = JSONObject(json)
            val auth = o.optInt("auth", 0) == 1
            val relay = o.optInt("relay", 0) == 1
            val lock = o.optInt("lock", 1) == 1
            val vol = o.optInt("vol", GattAttributes.DEFAULT_VOLUME)
            val a2dp = o.optInt("a2dp", 0) == 1

            authenticated = auth
            setControlsEnabled(auth)
            binding.lockSwitch.isChecked = lock
            binding.powerSwitch.isChecked = relay
            if (binding.volumeSeekBar.progress != vol) {
                binding.volumeSeekBar.progress = vol
                updateVolumeLabel(vol)
            }
            binding.connectionStatus.text =
                if (a2dp) "Connecté · enceinte A2DP liée" else "Connecté · enceinte A2DP non liée"
        } catch (_: Exception) {
            // JSON illisible : on garde la chaîne brute.
        }
    }

    override fun onVolumeRead(volume: Int) {
        runOnUiThread {
            binding.volumeSeekBar.progress = volume
            updateVolumeLabel(volume)
        }
    }

    override fun onError(message: String) {
        runOnUiThread {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        ble.disconnect()
        super.onDestroy()
    }
}
