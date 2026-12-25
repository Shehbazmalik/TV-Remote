package com.candyremote.tv.core.wifi

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.DiscoveredTv
import com.candyremote.tv.model.RemoteAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket

class WifiRemoteEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val certManager = TlsCertManager(context)
    private val prefs = context.getSharedPreferences("wifi_tv_prefs", Context.MODE_PRIVATE)

    private var multicastLock: WifiManager.MulticastLock? = null
    private val discoveryListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val isResolving = AtomicBoolean(false)
    private val listMutex = Mutex()
    private var scanJob: Job? = null

    private var pairingSocket: SSLSocket? = null
    private var pairingInput: InputStream? = null
    private var pairingOutput: OutputStream? = null
    private var pairingServerCert: X509Certificate? = null
    private var pairingTargetTv: DiscoveredTv? = null

    private var remoteSocket: SSLSocket? = null
    private var remoteOutput: OutputStream? = null
    private var remoteReadJob: Job? = null
    private val writeMutex = Mutex()

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusMessage = MutableStateFlow("Tap Connect to find your TV")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private val _connectedTvName = MutableStateFlow<String?>(null)
    val connectedTvName: StateFlow<String?> = _connectedTvName.asStateFlow()

    fun getLastPairedTv(): DiscoveredTv? {
        val host = prefs.getString("last_host", null) ?: return null
        val name = prefs.getString("last_name", "Android TV") ?: "Android TV"
        val port = prefs.getInt("last_port", 6466)
        return DiscoveredTv(name = name, host = host, port = port)
    }

    private fun saveLastPairedTv(tv: DiscoveredTv) {
        prefs.edit()
            .putString("last_host", tv.host)
            .putString("last_name", tv.name)
            .putInt("last_port", tv.port)
            .apply()
    }

    fun startDiscovery() {
        stopDiscovery()
        _discoveredTvs.value = emptyList()
        _isScanning.value = true
        if (_state.value != ConnectionState.CONNECTED) {
            _state.value = ConnectionState.DISCOVERING
        }
        _statusMessage.value = "Scanning Wi-Fi for TVs..."

        try {
            multicastLock = wifiManager?.createMulticastLock("universal_tv_nsd")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        } catch (_: Exception) {
        }

        // 1. mDNS / NSD discovery for Android TV Remote v2 + Google Cast
        startNsdForService("_androidtvremote2._tcp.")
        startNsdForService("_googlecast._tcp.")

        // 2. Fast parallel LAN subnet scan on port 6466 (works even when mDNS is blocked)
        scanJob = scope.launch(Dispatchers.IO) {
            val localIp = findLocalWifiIpv4()
            if (localIp != null) {
                val prefix = localIp.substringBeforeLast('.') + "."
                val semaphore = Semaphore(48)
                val jobs = (1..254).mapNotNull { hostNum ->
                    val candidate = "$prefix$hostNum"
                    if (candidate == localIp) null
                    else async {
                        semaphore.withPermit {
                            if (isPortOpen(candidate, 6466, 380)) {
                                addOrUpdateDiscoveredTv(
                                    DiscoveredTv(
                                        name = "Android TV ($candidate)",
                                        host = candidate,
                                        port = 6466
                                    ),
                                    preferNewName = false
                                )
                            }
                        }
                    }
                }
                jobs.awaitAll()
            }

            delay(600)
            _isScanning.value = false
            val count = _discoveredTvs.value.size
            if (_state.value == ConnectionState.DISCOVERING) {
                _state.value = ConnectionState.DISCONNECTED
            }
            _statusMessage.value = if (count > 0) {
                "Found $count TV(s) on Wi-Fi"
            } else if (localIp == null) {
                "Connect phone to Wi-Fi first"
            } else {
                "No Android TV found on ${localIp.substringBeforeLast('.')}.x"
            }
        }
    }

    private fun startNsdForService(serviceType: String) {
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                resolveQueue.add(service)
                processNextResolve()
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        discoveryListeners.add(listener)
        try {
            manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
        }
    }

    private fun processNextResolve() {
        if (!isResolving.compareAndSet(false, true)) return
        val next = resolveQueue.poll()
        if (next == null) {
            isResolving.set(false)
            return
        }
        try {
            @Suppress("DEPRECATION")
            nsdManager?.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    isResolving.set(false)
                    processNextResolve()
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    val host = serviceInfo.host?.hostAddress
                    if (!host.isNullOrBlank()) {
                        val isCast = serviceInfo.serviceType?.contains("googlecast") == true
                        val friendlyName = serviceInfo.attributes["fn"]
                            ?.toString(Charsets.UTF_8)
                            ?.takeIf { it.isNotBlank() }
                            ?: serviceInfo.serviceName
                            ?: "Android TV"
                        val port = if (!isCast && serviceInfo.port > 0) serviceInfo.port else 6466

                        scope.launch(Dispatchers.IO) {
                            if (!isCast || isPortOpen(host, 6466, 600)) {
                                addOrUpdateDiscoveredTv(
                                    DiscoveredTv(name = friendlyName, host = host, port = port),
                                    preferNewName = true
                                )
                            }
                        }
                    }
                    isResolving.set(false)
                    processNextResolve()
                }
            })
        } catch (_: Exception) {
            isResolving.set(false)
            processNextResolve()
        }
    }

    private suspend fun addOrUpdateDiscoveredTv(tv: DiscoveredTv, preferNewName: Boolean) {
        listMutex.withLock {
            val current = _discoveredTvs.value.toMutableList()
            val idx = current.indexOfFirst { it.host == tv.host }
            if (idx == -1) {
                current.add(tv)
                _discoveredTvs.value = current
            } else if (preferNewName && !tv.name.startsWith("Android TV (")) {
                current[idx] = tv
                _discoveredTvs.value = current
            }
        }
    }

    private fun isPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun findLocalWifiIpv4(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val sorted = interfaces.sortedByDescending { it.name.startsWith("wlan") }
            for (intf in sorted) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun stopDiscovery() {
        scanJob?.cancel()
        scanJob = null
        _isScanning.value = false
        discoveryListeners.forEach { listener ->
            try {
                nsdManager?.stopServiceDiscovery(listener)
            } catch (_: Exception) {
            }
        }
        discoveryListeners.clear()
        resolveQueue.clear()
        isResolving.set(false)
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Exception) {
        }
        multicastLock = null
    }

    fun connectOrPair(tv: DiscoveredTv) {
        stopDiscovery()
        scope.launch(Dispatchers.IO) {
            _state.value = ConnectionState.CONNECTING
            _statusMessage.value = "Connecting to ${tv.name}..."
            val connected = tryConnectRemoteInternal(tv)
            if (!connected) {
                startPairingInternal(tv)
            }
        }
    }

    private suspend fun tryConnectRemoteInternal(tv: DiscoveredTv): Boolean {
        closeRemoteSocket()
        return try {
            val factory = certManager.createSslSocketFactory()
            val socket = (factory.createSocket() as SSLSocket).apply {
                soTimeout = 5000
                connect(InetSocketAddress(tv.host, tv.port), 3000)
                startHandshake()
                soTimeout = 0
            }
            remoteSocket = socket
            remoteOutput = socket.outputStream
            val input = socket.inputStream

            remoteReadJob = scope.launch(Dispatchers.IO) {
                try {
                    while (!socket.isClosed) {
                        val frame = ProtoStreamFraming.readFrame(input)
                        val fields = ProtoReader.parse(frame)
                        for (field in fields) {
                            when (field.fieldNumber) {
                                1 -> sendRemoteFrame(buildRemoteConfigure())
                                2 -> sendRemoteFrame(buildRemoteSetActive())
                                8 -> {
                                    val pingVal = field.asMessage()
                                        .firstOrNull { it.fieldNumber == 1 }?.asInt() ?: 0
                                    sendRemoteFrame(buildRemotePingResponse(pingVal))
                                }
                                40 -> {
                                    _state.value = ConnectionState.CONNECTED
                                    _connectedTvName.value = tv.name
                                    _statusMessage.value = "Connected: ${tv.name}"
                                    saveLastPairedTv(tv)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (_state.value == ConnectionState.CONNECTED) {
                        _state.value = ConnectionState.DISCONNECTED
                        _connectedTvName.value = null
                        _statusMessage.value = "TV disconnected"
                    }
                }
            }

            repeat(22) {
                if (_state.value == ConnectionState.CONNECTED) return true
                if (remoteSocket?.isClosed == true) return false
                delay(100)
            }
            _state.value == ConnectionState.CONNECTED
        } catch (_: Exception) {
            closeRemoteSocket()
            false
        }
    }

    private fun startPairingInternal(tv: DiscoveredTv) {
        closePairingSocket()
        try {
            _state.value = ConnectionState.CONNECTING
            _statusMessage.value = "Requesting pairing on ${tv.name}..."
            pairingTargetTv = tv
            var capturedCert: X509Certificate? = null
            val factory = certManager.createSslSocketFactory { cert ->
                capturedCert = cert
            }

            val socket = (factory.createSocket() as SSLSocket).apply {
                soTimeout = 10000
                connect(InetSocketAddress(tv.host, tv.port + 1), 4000)
                startHandshake()
                soTimeout = 0
            }

            pairingSocket = socket
            pairingServerCert = capturedCert
            val input = socket.inputStream
            val output = socket.outputStream
            pairingInput = input
            pairingOutput = output

            ProtoStreamFraming.writeFrame(output, ProtoWriter().apply {
                writeIntField(1, 2)
                writeIntField(2, 200)
                writeMessageField(10) {
                    writeStringField(1, "androidtvremote2")
                    writeStringField(2, "Universal TV Remote")
                }
            }.toByteArray())
            ProtoStreamFraming.readFrame(input)

            ProtoStreamFraming.writeFrame(output, ProtoWriter().apply {
                writeIntField(1, 2)
                writeIntField(2, 200)
                writeMessageField(20) {
                    writeMessageField(1) {
                        writeIntField(1, 3)
                        writeIntField(2, 6)
                    }
                    writeIntField(3, 1)
                }
            }.toByteArray())
            ProtoStreamFraming.readFrame(input)

            ProtoStreamFraming.writeFrame(output, ProtoWriter().apply {
                writeIntField(1, 2)
                writeIntField(2, 200)
                writeMessageField(30) {
                    writeMessageField(1) {
                        writeIntField(1, 3)
                        writeIntField(2, 6)
                    }
                    writeIntField(2, 1)
                }
            }.toByteArray())
            ProtoStreamFraming.readFrame(input)

            _state.value = ConnectionState.PAIRING_REQUIRED
            _statusMessage.value = "Enter the 6-character code shown on TV"
        } catch (e: Exception) {
            closePairingSocket()
            _state.value = ConnectionState.ERROR
            _statusMessage.value = "Could not connect (${e.message ?: "check Wi-Fi"})"
        }
    }

    fun submitPairingPin(pin: String) {
        val tv = pairingTargetTv ?: return
        val cert = pairingServerCert ?: return
        val output = pairingOutput ?: return
        val input = pairingInput ?: return

        scope.launch(Dispatchers.IO) {
            val secret = certManager.computePairingSecret(cert, pin)
            if (secret == null) {
                _statusMessage.value = "Invalid PIN — check the 6 characters on TV"
                return@launch
            }
            try {
                ProtoStreamFraming.writeFrame(output, ProtoWriter().apply {
                    writeIntField(1, 2)
                    writeIntField(2, 200)
                    writeMessageField(40) {
                        writeBytesField(1, secret)
                    }
                }.toByteArray())

                val ackFrame = ProtoStreamFraming.readFrame(input)
                val status = ProtoReader.parse(ackFrame)
                    .firstOrNull { it.fieldNumber == 2 }?.asInt() ?: 400

                closePairingSocket()
                if (status == 200) {
                    saveLastPairedTv(tv)
                    _statusMessage.value = "Paired! Connecting..."
                    tryConnectRemoteInternal(tv)
                } else {
                    _state.value = ConnectionState.ERROR
                    _statusMessage.value = "TV rejected PIN (code $status)"
                }
            } catch (e: Exception) {
                closePairingSocket()
                _state.value = ConnectionState.ERROR
                _statusMessage.value = "Pairing error: ${e.message}"
            }
        }
    }

    fun cancelPairing() {
        closePairingSocket()
        _state.value = ConnectionState.DISCONNECTED
        _statusMessage.value = "Pairing cancelled"
    }

    fun sendAction(action: RemoteAction): Boolean {
        if (_state.value != ConnectionState.CONNECTED) return false

        when (action) {
            RemoteAction.YOUTUBE -> return launchApp("https://www.youtube.com")
            RemoteAction.NETFLIX -> return launchApp("https://www.netflix.com")
            RemoteAction.PRIME_VIDEO -> return launchApp("https://app.primevideo.com")
            else -> {}
        }

        val keyCode = mapActionToAndroidKeyCode(action) ?: return false
        scope.launch(Dispatchers.IO) {
            sendRemoteFrame(buildKeyInject(keyCode, direction = 3))
        }
        return true
    }

    fun sendTextSearch(query: String) {
        if (_state.value != ConnectionState.CONNECTED) return
        scope.launch(Dispatchers.IO) {
            sendRemoteFrame(buildKeyInject(84, 3))
            delay(450)
            typeTextInternal(query, pressEnter = true)
        }
    }

    fun sendText(text: String, pressEnter: Boolean = false) {
        if (_state.value != ConnectionState.CONNECTED) return
        scope.launch(Dispatchers.IO) {
            typeTextInternal(text, pressEnter)
        }
    }

    fun sendBackspace() {
        if (_state.value != ConnectionState.CONNECTED) return
        scope.launch(Dispatchers.IO) {
            sendRemoteFrame(buildKeyInject(67, 3))
        }
    }

    fun sendEnter() {
        if (_state.value != ConnectionState.CONNECTED) return
        scope.launch(Dispatchers.IO) {
            sendRemoteFrame(buildKeyInject(66, 3))
        }
    }

    private suspend fun typeTextInternal(text: String, pressEnter: Boolean) {
        for (ch in text) {
            val mapped = charToKeyEvent(ch) ?: continue
            if (mapped.second) {
                sendRemoteFrame(buildKeyInject(59, 1))
                delay(15)
                sendRemoteFrame(buildKeyInject(mapped.first, 3))
                delay(15)
                sendRemoteFrame(buildKeyInject(59, 2))
            } else {
                sendRemoteFrame(buildKeyInject(mapped.first, 3))
            }
            delay(30)
        }
        if (pressEnter) {
            delay(60)
            sendRemoteFrame(buildKeyInject(66, 3))
        }
    }

    private fun launchApp(url: String): Boolean {
        if (_state.value != ConnectionState.CONNECTED) return false
        scope.launch(Dispatchers.IO) {
            sendRemoteFrame(ProtoWriter().apply {
                writeMessageField(20) {
                    writeStringField(1, url)
                }
            }.toByteArray())
        }
        return true
    }

    private suspend fun sendRemoteFrame(payload: ByteArray) {
        writeMutex.withLock {
            try {
                remoteOutput?.let { ProtoStreamFraming.writeFrame(it, payload) }
            } catch (_: Exception) {
                _state.value = ConnectionState.DISCONNECTED
                _connectedTvName.value = null
            }
        }
    }

    private fun buildRemoteConfigure(): ByteArray = ProtoWriter().apply {
        writeMessageField(1) {
            writeIntField(1, 622)
            writeMessageField(2) {
                writeStringField(1, Build.MODEL ?: "Android")
                writeStringField(2, Build.MANUFACTURER ?: "Phone")
                writeIntField(3, 1)
                writeStringField(4, "1")
                writeStringField(5, context.packageName)
                writeStringField(6, "1.0.0")
            }
        }
    }.toByteArray()

    private fun buildRemoteSetActive(): ByteArray = ProtoWriter().apply {
        writeMessageField(2) {
            writeIntField(1, 622)
        }
    }.toByteArray()

    private fun buildRemotePingResponse(val1: Int): ByteArray = ProtoWriter().apply {
        writeMessageField(9) {
            writeIntField(1, val1)
        }
    }.toByteArray()

    private fun buildKeyInject(keyCode: Int, direction: Int): ByteArray = ProtoWriter().apply {
        writeMessageField(10) {
            writeIntField(1, keyCode)
            writeIntField(2, direction)
        }
    }.toByteArray()

    private fun mapActionToAndroidKeyCode(action: RemoteAction): Int? = when (action) {
        RemoteAction.POWER -> 26
        RemoteAction.MUTE -> 164
        RemoteAction.VOL_UP -> 24
        RemoteAction.VOL_DOWN -> 25
        RemoteAction.CH_UP -> 166
        RemoteAction.CH_DOWN -> 167
        RemoteAction.DPAD_UP -> 19
        RemoteAction.DPAD_DOWN -> 20
        RemoteAction.DPAD_LEFT -> 21
        RemoteAction.DPAD_RIGHT -> 22
        RemoteAction.DPAD_CENTER -> 23
        RemoteAction.BACK -> 4
        RemoteAction.HOME -> 3
        RemoteAction.MENU -> 82
        RemoteAction.SETTINGS -> 176
        RemoteAction.INPUT -> 178
        RemoteAction.PLAY_PAUSE -> 85
        RemoteAction.REWIND -> 89
        RemoteAction.FAST_FORWARD -> 90
        RemoteAction.ASSISTANT -> 219
        RemoteAction.SEARCH -> 84
        RemoteAction.NUM_0 -> 7
        RemoteAction.NUM_1 -> 8
        RemoteAction.NUM_2 -> 9
        RemoteAction.NUM_3 -> 10
        RemoteAction.NUM_4 -> 11
        RemoteAction.NUM_5 -> 12
        RemoteAction.NUM_6 -> 13
        RemoteAction.NUM_7 -> 14
        RemoteAction.NUM_8 -> 15
        RemoteAction.NUM_9 -> 16
        else -> null
    }

    private fun charToKeyEvent(c: Char): Pair<Int, Boolean>? = when (c) {
        in 'a'..'z' -> (29 + (c - 'a')) to false
        in 'A'..'Z' -> (29 + (c - 'A')) to true
        in '0'..'9' -> (7 + (c - '0')) to false
        ' ' -> 62 to false
        '.' -> 56 to false
        ',' -> 55 to false
        '-' -> 69 to false
        '_' -> 69 to true
        '=' -> 70 to false
        '+' -> 81 to false
        '/' -> 76 to false
        '?' -> 76 to true
        '@' -> 77 to false
        ';' -> 74 to false
        ':' -> 74 to true
        '!' -> 8 to true
        '\n' -> 66 to false
        else -> null
    }

    fun disconnect() {
        stopDiscovery()
        closePairingSocket()
        closeRemoteSocket()
        _state.value = ConnectionState.DISCONNECTED
        _connectedTvName.value = null
        _statusMessage.value = "Disconnected"
    }

    private fun closePairingSocket() {
        try {
            pairingSocket?.close()
        } catch (_: Exception) {
        }
        pairingSocket = null
        pairingInput = null
        pairingOutput = null
    }

    private fun closeRemoteSocket() {
        remoteReadJob?.cancel()
        remoteReadJob = null
        try {
            remoteSocket?.close()
        } catch (_: Exception) {
        }
        remoteSocket = null
        remoteOutput = null
    }
}
