package com.candyremote.tv.core.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.PairedBtDevice
import com.candyremote.tv.model.RemoteAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

class BluetoothRemoteEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val btAdapter: BluetoothAdapter? = btManager?.adapter
    private val prefs = context.getSharedPreferences("bt_tv_prefs", Context.MODE_PRIVATE)

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null
    private var isAppRegistered = false

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow("No Bluetooth TV saved")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedBtDevice>>(emptyList())
    val pairedDevices: StateFlow<List<PairedBtDevice>> = _pairedDevices.asStateFlow()

    private val _savedDevice = MutableStateFlow<PairedBtDevice?>(loadSavedDevice())
    val savedDevice: StateFlow<PairedBtDevice?> = _savedDevice.asStateFlow()

    val isHidSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && btAdapter != null

    init {
        _savedDevice.value?.let { dev ->
            _statusMessage.value = "Saved: ${dev.name}"
        }
    }

    private fun loadSavedDevice(): PairedBtDevice? {
        val addr = prefs.getString("bt_addr", null) ?: return null
        val name = prefs.getString("bt_name", "Bluetooth TV") ?: "Bluetooth TV"
        return PairedBtDevice(name = name, address = addr)
    }

    private fun saveDevicePermanently(name: String, address: String) {
        prefs.edit()
            .putString("bt_addr", address)
            .putString("bt_name", name)
            .apply()
        _savedDevice.value = PairedBtDevice(name, address)
    }

    fun forgetSavedDevice() {
        prefs.edit().clear().apply()
        _savedDevice.value = null
        disconnect()
        _statusMessage.value = "Bluetooth TV deleted"
    }

    fun reconnectIfSaved() {
        val saved = _savedDevice.value ?: return
        if (_state.value == ConnectionState.CONNECTED || _state.value == ConnectionState.CONNECTING) return
        if (!isHidSupported || !hasPermissions() || btAdapter?.isEnabled != true) return
        connectToDevice(saved.address)
    }

    fun hasPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        if (!hasPermissions() || btAdapter == null) return
        val devices = btAdapter.bondedDevices?.map {
            PairedBtDevice(name = it.name ?: "Bluetooth Device", address = it.address)
        }?.sortedBy { it.name } ?: emptyList()
        _pairedDevices.value = devices
    }

    @SuppressLint("MissingPermission")
    fun initializeProfile(onReady: (() -> Unit)? = null) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.value = ConnectionState.ERROR
            _statusMessage.value = "Bluetooth HID requires Android 9.0+"
            return
        }
        if (!hasPermissions()) {
            _statusMessage.value = "Grant Bluetooth permission"
            return
        }
        if (btAdapter == null || !btAdapter.isEnabled) {
            _statusMessage.value = "Turn on Bluetooth"
            return
        }

        refreshPairedDevices()
        if (hidDevice != null && isAppRegistered) {
            onReady?.invoke()
            return
        }

        btAdapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile != BluetoothProfile.HID_DEVICE) return
                val hid = proxy as BluetoothHidDevice
                hidDevice = hid
                registerHidApp(hid, onReady)
            }

            override fun onServiceDisconnected(profile: Int) {
                if (profile == BluetoothProfile.HID_DEVICE) {
                    hidDevice = null
                    isAppRegistered = false
                    connectedHost = null
                    _state.value = ConnectionState.DISCONNECTED
                }
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    @SuppressLint("MissingPermission")
    private fun registerHidApp(hid: BluetoothHidDevice, onReady: (() -> Unit)?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Universal TV Remote",
            "Android TV Bluetooth Remote",
            "UniversalRemote",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HID_DESCRIPTOR
        )

        val callback = object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                isAppRegistered = registered
                if (registered) {
                    if (pluggedDevice != null) {
                        val name = pluggedDevice.name ?: pluggedDevice.address
                        connectedHost = pluggedDevice
                        _state.value = ConnectionState.CONNECTED
                        _statusMessage.value = name
                        saveDevicePermanently(name, pluggedDevice.address)
                    } else if (_savedDevice.value == null) {
                        _statusMessage.value = "Select your TV"
                    }
                    onReady?.invoke()
                }
            }

            override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        val name = device?.name ?: device?.address ?: "Bluetooth TV"
                        connectedHost = device
                        _state.value = ConnectionState.CONNECTED
                        _statusMessage.value = name
                        if (device != null) {
                            saveDevicePermanently(name, device.address)
                        }
                    }
                    BluetoothProfile.STATE_CONNECTING -> {
                        _state.value = ConnectionState.CONNECTING
                        _statusMessage.value = "Connecting ${device?.name ?: "TV"}..."
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        if (connectedHost?.address == device?.address) {
                            connectedHost = null
                        }
                        _state.value = ConnectionState.DISCONNECTED
                        _statusMessage.value = _savedDevice.value?.let { "Saved: ${it.name}" } ?: "Disconnected"
                    }
                }
            }
        }

        hid.registerApp(sdp, null, null, Executors.newSingleThreadExecutor(), callback)
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (!hasPermissions() || btAdapter == null) return
        val target = btAdapter.bondedDevices?.firstOrNull { it.address == address } ?: return
        val targetName = target.name ?: target.address
        // Enforce one TV at a time: save & switch cleanly
        saveDevicePermanently(targetName, target.address)

        initializeProfile {
            val hid = hidDevice ?: return@initializeProfile
            if (connectedHost != null && connectedHost?.address != target.address) {
                connectedHost?.let { hid.disconnect(it) }
            }
            _state.value = ConnectionState.CONNECTING
            _statusMessage.value = "Connecting $targetName..."
            hid.connect(target)
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val host = connectedHost ?: run {
            _state.value = ConnectionState.DISCONNECTED
            return
        }
        hidDevice?.disconnect(host)
        connectedHost = null
        _state.value = ConnectionState.DISCONNECTED
        _statusMessage.value = _savedDevice.value?.let { "Saved: ${it.name}" } ?: "Disconnected"
    }

    fun sendAction(action: RemoteAction): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val hid = hidDevice ?: return false
        val host = connectedHost ?: return false

        val keyboardCode = when (action) {
            RemoteAction.DPAD_UP -> 0x52
            RemoteAction.DPAD_DOWN -> 0x51
            RemoteAction.DPAD_LEFT -> 0x50
            RemoteAction.DPAD_RIGHT -> 0x4F
            RemoteAction.DPAD_CENTER -> 0x28
            RemoteAction.NUM_0 -> 0x27
            RemoteAction.NUM_1 -> 0x1E
            RemoteAction.NUM_2 -> 0x1F
            RemoteAction.NUM_3 -> 0x20
            RemoteAction.NUM_4 -> 0x21
            RemoteAction.NUM_5 -> 0x22
            RemoteAction.NUM_6 -> 0x23
            RemoteAction.NUM_7 -> 0x24
            RemoteAction.NUM_8 -> 0x25
            RemoteAction.NUM_9 -> 0x26
            else -> null
        }

        if (keyboardCode != null) {
            sendKeyboardKey(hid, host, 0, keyboardCode)
            return true
        }

        val consumerUsage = when (action) {
            RemoteAction.POWER -> 0x0030
            RemoteAction.MENU, RemoteAction.SETTINGS -> 0x0040
            RemoteAction.CH_UP -> 0x009C
            RemoteAction.CH_DOWN -> 0x009D
            RemoteAction.FAST_FORWARD -> 0x00B3
            RemoteAction.REWIND -> 0x00B4
            RemoteAction.PLAY_PAUSE -> 0x00CD
            RemoteAction.ASSISTANT -> 0x00CF
            RemoteAction.MUTE -> 0x00E2
            RemoteAction.VOL_UP -> 0x00E9
            RemoteAction.VOL_DOWN -> 0x00EA
            RemoteAction.SEARCH -> 0x0221
            RemoteAction.HOME -> 0x0223
            RemoteAction.BACK -> 0x0224
            else -> null
        } ?: return false

        sendConsumerKey(hid, host, consumerUsage)
        return true
    }

    fun sendText(text: String, pressEnter: Boolean = true) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        val host = connectedHost ?: return
        scope.launch(Dispatchers.IO) {
            for (ch in text) {
                val pair = charToHid(ch) ?: continue
                sendKeyboardKeySync(hid, host, pair.first, pair.second)
                delay(24)
            }
            if (pressEnter) {
                sendKeyboardKeySync(hid, host, 0, 0x28)
            }
        }
    }

    fun sendBackspace() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        val host = connectedHost ?: return
        sendKeyboardKey(hid, host, 0, 0x2A)
    }

    fun sendEnter() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        val host = connectedHost ?: return
        sendKeyboardKey(hid, host, 0, 0x28)
    }

    @SuppressLint("MissingPermission")
    private fun sendKeyboardKey(hid: BluetoothHidDevice, host: BluetoothDevice, mod: Int, key: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        scope.launch(Dispatchers.IO) {
            sendKeyboardKeySync(hid, host, mod, key)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun sendKeyboardKeySync(
        hid: BluetoothHidDevice,
        host: BluetoothDevice,
        mod: Int,
        key: Int
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        hid.sendReport(host, 1, byteArrayOf(mod.toByte(), 0x00, key.toByte(), 0, 0, 0, 0, 0))
        delay(30)
        hid.sendReport(host, 1, ByteArray(8))
    }

    @SuppressLint("MissingPermission")
    private fun sendConsumerKey(hid: BluetoothHidDevice, host: BluetoothDevice, usage: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        scope.launch(Dispatchers.IO) {
            val lo = (usage and 0xFF).toByte()
            val hi = ((usage shr 8) and 0xFF).toByte()
            hid.sendReport(host, 2, byteArrayOf(lo, hi))
            delay(40)
            hid.sendReport(host, 2, byteArrayOf(0, 0))
        }
    }

    private fun charToHid(c: Char): Pair<Int, Int>? = when (c) {
        in 'a'..'z' -> 0x00 to (0x04 + (c - 'a'))
        in 'A'..'Z' -> 0x02 to (0x04 + (c - 'A'))
        in '1'..'9' -> 0x00 to (0x1E + (c - '1'))
        '0' -> 0x00 to 0x27
        ' ' -> 0x00 to 0x2C
        '-' -> 0x00 to 0x2D
        '_' -> 0x02 to 0x2D
        '=' -> 0x00 to 0x2E
        '+' -> 0x02 to 0x2E
        '/' -> 0x00 to 0x38
        '?' -> 0x02 to 0x38
        '.' -> 0x00 to 0x37
        ',' -> 0x00 to 0x36
        ':' -> 0x02 to 0x33
        ';' -> 0x00 to 0x33
        '@' -> 0x02 to 0x1F
        '!' -> 0x02 to 0x1E
        '#' -> 0x02 to 0x20
        '$' -> 0x02 to 0x21
        '%' -> 0x02 to 0x22
        '&' -> 0x02 to 0x24
        '*' -> 0x02 to 0x25
        '(' -> 0x02 to 0x26
        ')' -> 0x02 to 0x27
        '\n' -> 0x00 to 0x28
        else -> null
    }

    @SuppressLint("MissingPermission")
    fun release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                hidDevice?.unregisterApp()
                hidDevice?.let { btAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private val HID_DESCRIPTOR = byteArrayOf(
            0x05.toByte(), 0x01.toByte(),
            0x09.toByte(), 0x06.toByte(),
            0xA1.toByte(), 0x01.toByte(),
            0x85.toByte(), 0x01.toByte(),
            0x05.toByte(), 0x07.toByte(),
            0x19.toByte(), 0xE0.toByte(),
            0x29.toByte(), 0xE7.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x25.toByte(), 0x01.toByte(),
            0x75.toByte(), 0x01.toByte(),
            0x95.toByte(), 0x08.toByte(),
            0x81.toByte(), 0x02.toByte(),
            0x95.toByte(), 0x01.toByte(),
            0x75.toByte(), 0x08.toByte(),
            0x81.toByte(), 0x01.toByte(),
            0x95.toByte(), 0x06.toByte(),
            0x75.toByte(), 0x08.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x25.toByte(), 0x65.toByte(),
            0x05.toByte(), 0x07.toByte(),
            0x19.toByte(), 0x00.toByte(),
            0x29.toByte(), 0x65.toByte(),
            0x81.toByte(), 0x00.toByte(),
            0xC0.toByte(),

            0x05.toByte(), 0x0C.toByte(),
            0x09.toByte(), 0x01.toByte(),
            0xA1.toByte(), 0x01.toByte(),
            0x85.toByte(), 0x02.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x26.toByte(), 0xFF.toByte(), 0x03.toByte(),
            0x19.toByte(), 0x00.toByte(),
            0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(),
            0x75.toByte(), 0x10.toByte(),
            0x95.toByte(), 0x01.toByte(),
            0x81.toByte(), 0x00.toByte(),
            0xC0.toByte()
        )
    }
}
