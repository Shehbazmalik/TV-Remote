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

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null
    private var isAppRegistered = false

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow("Bluetooth ready")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedBtDevice>>(emptyList())
    val pairedDevices: StateFlow<List<PairedBtDevice>> = _pairedDevices.asStateFlow()

    val isHidSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && btAdapter != null

    val isBluetoothEnabled: Boolean
        get() = btAdapter?.isEnabled == true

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
            _statusMessage.value = "Bluetooth HID requires Android 9.0 or newer"
            return
        }
        if (!hasPermissions()) {
            _statusMessage.value = "Grant Bluetooth permission to connect"
            return
        }
        if (btAdapter == null || !btAdapter.isEnabled) {
            _statusMessage.value = "Please turn on Bluetooth"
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
            "Candy TV Remote",
            "Android TV Bluetooth Remote",
            "CandyRemote",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HID_DESCRIPTOR
        )

        val callback = object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                isAppRegistered = registered
                if (registered) {
                    _statusMessage.value = "Select your TV to connect"
                    if (pluggedDevice != null) {
                        connectedHost = pluggedDevice
                        _state.value = ConnectionState.CONNECTED
                        _statusMessage.value = "Connected: ${pluggedDevice.name ?: pluggedDevice.address}"
                    }
                    onReady?.invoke()
                }
            }

            override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        connectedHost = device
                        _state.value = ConnectionState.CONNECTED
                        _statusMessage.value = "Connected: ${device?.name ?: "TV"}"
                    }
                    BluetoothProfile.STATE_CONNECTING -> {
                        _state.value = ConnectionState.CONNECTING
                        _statusMessage.value = "Connecting to ${device?.name ?: "TV"}..."
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        if (connectedHost?.address == device?.address) {
                            connectedHost = null
                        }
                        _state.value = ConnectionState.DISCONNECTED
                        _statusMessage.value = "Disconnected"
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

        initializeProfile {
            val hid = hidDevice ?: return@initializeProfile
            _state.value = ConnectionState.CONNECTING
            _statusMessage.value = "Connecting to ${target.name ?: target.address}..."
            hid.connect(target)
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val host = connectedHost ?: return
        hidDevice?.disconnect(host)
        connectedHost = null
        _state.value = ConnectionState.DISCONNECTED
        _statusMessage.value = "Disconnected"
    }

    fun sendAction(action: RemoteAction): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val hid = hidDevice ?: return false
        val host = connectedHost ?: return false

        // Map to either Keyboard HID (Report 1) or Consumer Control HID (Report 2)
        val keyboardCode = when (action) {
            RemoteAction.DPAD_UP -> 0x52
            RemoteAction.DPAD_DOWN -> 0x51
            RemoteAction.DPAD_LEFT -> 0x50
            RemoteAction.DPAD_RIGHT -> 0x4F
            RemoteAction.DPAD_CENTER -> 0x28 // Enter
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

    fun sendText(text: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        val host = connectedHost ?: return
        scope.launch(Dispatchers.IO) {
            for (ch in text) {
                val pair = charToHid(ch) ?: continue
                sendKeyboardKeySync(hid, host, pair.first, pair.second)
                delay(28)
            }
            sendKeyboardKeySync(hid, host, 0, 0x28) // Enter
        }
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
        delay(35)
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
        '.' -> 0x00 to 0x37
        '-' -> 0x00 to 0x2D
        '_' -> 0x02 to 0x2D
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
        // Composite HID Descriptor: Report ID 1 (Keyboard) + Report ID 2 (Consumer Control)
        private val HID_DESCRIPTOR = byteArrayOf(
            // Keyboard
            0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
            0x09.toByte(), 0x06.toByte(), // Usage (Keyboard)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), 0x01.toByte(), //   Report ID (1)
            0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
            0x19.toByte(), 0xE0.toByte(), //   Usage Minimum (224)
            0x29.toByte(), 0xE7.toByte(), //   Usage Maximum (231)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
            0x75.toByte(), 0x01.toByte(), //   Report Size (1)
            0x95.toByte(), 0x08.toByte(), //   Report Count (8)
            0x81.toByte(), 0x02.toByte(), //   Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01.toByte(), //   Report Count (1)
            0x75.toByte(), 0x08.toByte(), //   Report Size (8)
            0x81.toByte(), 0x01.toByte(), //   Input (Constant)
            0x95.toByte(), 0x06.toByte(), //   Report Count (6)
            0x75.toByte(), 0x08.toByte(), //   Report Size (8)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x25.toByte(), 0x65.toByte(), //   Logical Maximum (101)
            0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
            0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
            0x29.toByte(), 0x65.toByte(), //   Usage Maximum (101)
            0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)
            0xC0.toByte(),                // End Collection

            // Consumer Control (Media, Volume, Power, Home, Back, Voice)
            0x05.toByte(), 0x0C.toByte(), // Usage Page (Consumer)
            0x09.toByte(), 0x01.toByte(), // Usage (Consumer Control)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), 0x02.toByte(), //   Report ID (2)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x03.toByte(), // Logical Maximum (0x03FF)
            0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
            0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(), // Usage Maximum (0x03FF)
            0x75.toByte(), 0x10.toByte(), //   Report Size (16)
            0x95.toByte(), 0x01.toByte(), //   Report Count (1)
            0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)
            0xC0.toByte()                 // End Collection
        )
    }
}
