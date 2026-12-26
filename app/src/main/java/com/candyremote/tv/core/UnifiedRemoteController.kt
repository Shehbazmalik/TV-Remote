package com.candyremote.tv.core

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.candyremote.tv.core.bluetooth.BluetoothRemoteEngine
import com.candyremote.tv.core.ir.IrRemoteEngine
import com.candyremote.tv.core.voice.VoiceSearchHelper
import com.candyremote.tv.core.wifi.WifiRemoteEngine
import com.candyremote.tv.model.AppThemeMode
import com.candyremote.tv.model.ConnectionMode
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.DiscoveredTv
import com.candyremote.tv.model.IrBrandProfile
import com.candyremote.tv.model.RemoteAction
import com.candyremote.tv.model.RemoteLayoutTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class UnifiedRemoteController(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("universal_remote_ui", Context.MODE_PRIVATE)

    val irEngine = IrRemoteEngine(application)
    val wifiEngine = WifiRemoteEngine(application, viewModelScope)
    val btEngine = BluetoothRemoteEngine(application, viewModelScope)
    val voiceHelper = VoiceSearchHelper(application)

    private val _activeMode = MutableStateFlow(loadMode())
    val activeMode: StateFlow<ConnectionMode> = _activeMode.asStateFlow()

    private val _activeTab = MutableStateFlow(RemoteLayoutTab.DPAD)
    val activeTab: StateFlow<RemoteLayoutTab> = _activeTab.asStateFlow()

    private val _themeMode = MutableStateFlow(loadTheme())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _irProfile = MutableStateFlow(loadIrProfile())
    val irProfile: StateFlow<IrBrandProfile> = _irProfile.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(prefs.getBoolean("haptics", true))
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    val hasIrBlaster: Boolean get() = irEngine.hasIrBlaster
    val isBtSupported: Boolean get() = btEngine.isHidSupported

    init {
        reconnectActiveModeTv()
    }

    fun onAppResumed() {
        reconnectActiveModeTv()
    }

    private fun reconnectActiveModeTv() {
        when (_activeMode.value) {
            ConnectionMode.WIFI -> wifiEngine.reconnectIfSaved()
            ConnectionMode.BLUETOOTH -> btEngine.initializeProfile { btEngine.reconnectIfSaved() }
            ConnectionMode.IR -> Unit
        }
    }

    fun selectMode(mode: ConnectionMode) {
        if (_activeMode.value == mode) return
        _activeMode.value = mode
        prefs.edit().putString("mode", mode.name).apply()

        // Enforce one active TV connection at a time
        when (mode) {
            ConnectionMode.WIFI -> {
                btEngine.disconnect()
                if (wifiEngine.savedTv.value != null) {
                    wifiEngine.reconnectIfSaved()
                } else {
                    wifiEngine.startDiscovery()
                }
            }
            ConnectionMode.BLUETOOTH -> {
                wifiEngine.disconnect(keepSavedIntent = false)
                btEngine.initializeProfile { btEngine.reconnectIfSaved() }
            }
            ConnectionMode.IR -> {
                wifiEngine.disconnect(keepSavedIntent = false)
                btEngine.disconnect()
                if (!hasIrBlaster) showBanner("No IR blaster on this device")
            }
        }
    }

    fun selectTab(tab: RemoteLayoutTab) {
        _activeTab.value = tab
    }

    fun setThemeMode(theme: AppThemeMode) {
        _themeMode.value = theme
        prefs.edit().putString("theme", theme.name).apply()
    }

    fun setIrProfile(profile: IrBrandProfile) {
        _irProfile.value = profile
        prefs.edit().putString("ir_profile", profile.name).apply()
        showBanner("Saved TV: ${profile.displayName}")
    }

    fun toggleHaptics(enabled: Boolean) {
        _hapticsEnabled.value = enabled
        prefs.edit().putBoolean("haptics", enabled).apply()
    }

    fun forgetCurrentSavedTv() {
        when (_activeMode.value) {
            ConnectionMode.WIFI -> {
                wifiEngine.forgetSavedTv()
                showBanner("Saved Wi-Fi TV deleted")
            }
            ConnectionMode.BLUETOOTH -> {
                btEngine.forgetSavedDevice()
                showBanner("Saved Bluetooth TV deleted")
            }
            ConnectionMode.IR -> Unit
        }
    }

    fun sendAction(action: RemoteAction) {
        performHaptic()
        val ok = when (_activeMode.value) {
            ConnectionMode.WIFI -> {
                val sent = wifiEngine.sendAction(action)
                if (!sent && wifiEngine.state.value != ConnectionState.CONNECTED) {
                    if (wifiEngine.savedTv.value != null) {
                        wifiEngine.reconnectIfSaved()
                        showBanner("Reconnecting to saved TV...")
                    } else {
                        showBanner("Tap top bar to connect a TV")
                    }
                }
                sent
            }
            ConnectionMode.BLUETOOTH -> {
                val sent = btEngine.sendAction(action)
                if (!sent && btEngine.state.value != ConnectionState.CONNECTED) {
                    if (btEngine.savedDevice.value != null) {
                        btEngine.reconnectIfSaved()
                        showBanner("Reconnecting Bluetooth TV...")
                    } else {
                        showBanner("Tap top bar to connect a TV")
                    }
                }
                sent
            }
            ConnectionMode.IR -> {
                val sent = irEngine.sendAction(_irProfile.value, action)
                if (!sent) {
                    showBanner(
                        if (!hasIrBlaster) "No IR blaster found"
                        else "Not mapped for ${_irProfile.value.displayName}"
                    )
                }
                sent
            }
        }
        if (ok && action == RemoteAction.ASSISTANT) {
            showBanner("TV Assistant triggered")
        }
    }

    fun isTextInputReady(): Boolean {
        return when (_activeMode.value) {
            ConnectionMode.WIFI -> wifiEngine.state.value == ConnectionState.CONNECTED
            ConnectionMode.BLUETOOTH -> btEngine.state.value == ConnectionState.CONNECTED
            ConnectionMode.IR -> false
        }
    }

    fun sendKeyboardText(text: String, pressEnter: Boolean) {
        if (text.isEmpty()) return
        when (_activeMode.value) {
            ConnectionMode.WIFI -> wifiEngine.sendText(text, pressEnter)
            ConnectionMode.BLUETOOTH -> btEngine.sendText(text, pressEnter)
            ConnectionMode.IR -> showBanner("Keyboard input requires Wi-Fi or Bluetooth")
        }
    }

    fun handleLiveKeyboardDelta(oldText: String, newText: String) {
        if (newText == oldText) return
        if (newText.length > oldText.length && newText.startsWith(oldText)) {
            sendKeyboardText(newText.substring(oldText.length), pressEnter = false)
        } else if (oldText.length > newText.length && oldText.startsWith(newText)) {
            repeat(oldText.length - newText.length) { sendBackspace() }
        } else {
            repeat(oldText.length) { sendBackspace() }
            if (newText.isNotEmpty()) sendKeyboardText(newText, pressEnter = false)
        }
    }

    fun sendBackspace() {
        when (_activeMode.value) {
            ConnectionMode.WIFI -> wifiEngine.sendBackspace()
            ConnectionMode.BLUETOOTH -> btEngine.sendBackspace()
            ConnectionMode.IR -> {}
        }
    }

    fun sendEnter() {
        when (_activeMode.value) {
            ConnectionMode.WIFI -> wifiEngine.sendEnter()
            ConnectionMode.BLUETOOTH -> btEngine.sendEnter()
            ConnectionMode.IR -> {}
        }
    }

    fun startVoiceSearch() {
        performHaptic()
        if (_activeMode.value == ConnectionMode.IR) {
            val sent = irEngine.sendAction(_irProfile.value, RemoteAction.ASSISTANT)
            showBanner(if (sent) "Sent TV Voice IR" else "Voice typing needs Wi-Fi or Bluetooth")
            return
        }

        if (!isTextInputReady()) {
            showBanner("Connect to your TV first")
            return
        }

        voiceHelper.startListening(
            onResult = { query ->
                showBanner("Searching: \"$query\"")
                when (_activeMode.value) {
                    ConnectionMode.WIFI -> wifiEngine.sendTextSearch(query)
                    ConnectionMode.BLUETOOTH -> {
                        btEngine.sendAction(RemoteAction.SEARCH)
                        viewModelScope.launch {
                            delay(450)
                            btEngine.sendText(query, pressEnter = true)
                        }
                    }
                    ConnectionMode.IR -> {}
                }
            },
            onError = { err -> showBanner(err) }
        )
    }

    fun triggerTvAssistantKey() {
        performHaptic()
        sendAction(RemoteAction.ASSISTANT)
    }

    fun connectManualWifiIp(ip: String) {
        val clean = ip.trim()
        if (clean.isEmpty()) return
        wifiEngine.connectOrPair(DiscoveredTv(name = "TV ($clean)", host = clean, port = 6466))
    }

    fun showBanner(message: String) {
        _bannerMessage.value = message
        viewModelScope.launch {
            delay(2600)
            if (_bannerMessage.value == message) {
                _bannerMessage.value = null
            }
        }
    }

    private fun performHaptic() {
        if (!_hapticsEnabled.value) return
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(14, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(14)
            }
        } catch (_: Exception) {
        }
    }

    private fun loadMode(): ConnectionMode {
        val saved = prefs.getString("mode", null)
        return ConnectionMode.entries.firstOrNull { it.name == saved } ?: ConnectionMode.WIFI
    }

    private fun loadTheme(): AppThemeMode {
        val saved = prefs.getString("theme", null)
        return AppThemeMode.entries.firstOrNull { it.name == saved } ?: AppThemeMode.DARK
    }

    private fun loadIrProfile(): IrBrandProfile {
        val saved = prefs.getString("ir_profile", null)
        return IrBrandProfile.entries.firstOrNull { it.name == saved } ?: IrBrandProfile.HAIER_CANDY_A
    }

    override fun onCleared() {
        super.onCleared()
        wifiEngine.disconnect(keepSavedIntent = false)
        btEngine.release()
        voiceHelper.destroy()
    }
}
