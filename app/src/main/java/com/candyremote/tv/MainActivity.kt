package com.candyremote.tv

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.candyremote.tv.core.UnifiedRemoteController
import com.candyremote.tv.model.AppThemeMode
import com.candyremote.tv.model.ConnectionMode
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.DiscoveredTv
import com.candyremote.tv.model.IrBrandProfile
import com.candyremote.tv.model.PairedBtDevice
import com.candyremote.tv.model.RemoteLayoutTab
import com.candyremote.tv.ui.ActionAndRockersSection
import com.candyremote.tv.ui.FloatingFeedbackBanner
import com.candyremote.tv.ui.MinimalAppDock
import com.candyremote.tv.ui.MinimalHeaderBar
import com.candyremote.tv.ui.MinimalNumpad
import com.candyremote.tv.ui.MinimalPadTabs
import com.candyremote.tv.ui.MinimalTouchpad
import com.candyremote.tv.ui.PairingPinDialog
import com.candyremote.tv.ui.PhoneKeyboardInputSheetContent
import com.candyremote.tv.ui.PrecisionClickpad
import com.candyremote.tv.ui.SegmentedModeControl
import com.candyremote.tv.ui.TopUtilityStrip
import com.candyremote.tv.ui.theme.CandyRemoteTheme

class MainActivity : ComponentActivity() {
    private var controllerRef: UnifiedRemoteController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val controller: UnifiedRemoteController = viewModel()
            controllerRef = controller
            val themeMode by controller.themeMode.collectAsState()

            CandyRemoteTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RemoteMainScreen(controller = controller)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controllerRef?.onAppResumed()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteMainScreen(controller: UnifiedRemoteController) {
    val context = LocalContext.current

    val activeMode by controller.activeMode.collectAsState()
    val activeTab by controller.activeTab.collectAsState()
    val themeMode by controller.themeMode.collectAsState()
    val irProfile by controller.irProfile.collectAsState()
    val hapticsEnabled by controller.hapticsEnabled.collectAsState()
    val bannerMessage by controller.bannerMessage.collectAsState()

    val wifiState by controller.wifiEngine.state.collectAsState()
    val wifiScanning by controller.wifiEngine.isScanning.collectAsState()
    val wifiStatus by controller.wifiEngine.statusMessage.collectAsState()
    val savedWifiTv by controller.wifiEngine.savedTv.collectAsState()
    val discoveredTvs by controller.wifiEngine.discoveredTvs.collectAsState()

    val btState by controller.btEngine.state.collectAsState()
    val btStatus by controller.btEngine.statusMessage.collectAsState()
    val savedBtTv by controller.btEngine.savedDevice.collectAsState()
    val pairedBtDevices by controller.btEngine.pairedDevices.collectAsState()

    val isVoiceListening by controller.voiceHelper.isListening.collectAsState()
    val voicePartial by controller.voiceHelper.partialText.collectAsState()

    var showConnectionSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showKeyboardSheet by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            controller.btEngine.initializeProfile { controller.btEngine.reconnectIfSaved() }
        } else {
            controller.showBanner("Bluetooth permission required")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) controller.startVoiceSearch()
        else controller.showBanner("Microphone permission required")
    }

    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.wifiEngine.reconnectIfSaved()
    }

    LaunchedEffect(activeMode) {
        if (activeMode == ConnectionMode.BLUETOOTH && !controller.btEngine.hasPermissions()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                btPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_ADVERTISE,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
            }
        } else if (activeMode == ConnectionMode.WIFI && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                wifiPermissionLauncher.launch(arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES))
            }
        }
    }

    val currentConnState = when (activeMode) {
        ConnectionMode.WIFI -> wifiState
        ConnectionMode.BLUETOOTH -> btState
        ConnectionMode.IR -> if (controller.hasIrBlaster) ConnectionState.CONNECTED else ConnectionState.ERROR
    }

    val headerTitle = when (activeMode) {
        ConnectionMode.WIFI -> {
            if (isVoiceListening && voicePartial.isNotBlank()) "Voice: $voicePartial"
            else if (wifiState == ConnectionState.CONNECTED && savedWifiTv != null) savedWifiTv!!.name
            else wifiStatus
        }
        ConnectionMode.BLUETOOTH -> {
            if (isVoiceListening && voicePartial.isNotBlank()) "Voice: $voicePartial"
            else if (btState == ConnectionState.CONNECTED && savedBtTv != null) savedBtTv!!.name
            else btStatus
        }
        ConnectionMode.IR -> {
            if (controller.hasIrBlaster) irProfile.displayName else "No IR Blaster"
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val compact = maxHeight < 700.dp
        val verticalGap = if (compact) 11.dp else 14.dp
        val padSize = if (compact) 196.dp else 224.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(verticalGap)
        ) {
            MinimalHeaderBar(
                mode = activeMode,
                state = currentConnState,
                isScanning = wifiScanning,
                titleText = headerTitle,
                onOpenConnection = { showConnectionSheet = true },
                onOpenSettings = { showSettingsSheet = true }
            )

            SegmentedModeControl(
                selectedMode = activeMode,
                onSelectMode = { controller.selectMode(it) }
            )

            TopUtilityStrip(
                isVoiceListening = isVoiceListening,
                onAction = { controller.sendAction(it) },
                onVoiceSearch = {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic || activeMode == ConnectionMode.IR) controller.startVoiceSearch()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onOpenKeyboard = { showKeyboardSheet = true }
            )

            MinimalPadTabs(
                selectedTab = activeTab,
                onSelectTab = { controller.selectTab(it) }
            )

            when (activeTab) {
                RemoteLayoutTab.DPAD -> PrecisionClickpad(
                    padSize = padSize,
                    onAction = { controller.sendAction(it) }
                )
                RemoteLayoutTab.TOUCHPAD -> MinimalTouchpad(
                    padHeight = padSize,
                    onAction = { controller.sendAction(it) }
                )
                RemoteLayoutTab.NUMPAD -> MinimalNumpad(onAction = { controller.sendAction(it) })
            }

            ActionAndRockersSection(
                onAction = { controller.sendAction(it) },
                onAssistant = { controller.triggerTvAssistantKey() }
            )

            MinimalAppDock(onAction = { controller.sendAction(it) })
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            FloatingFeedbackBanner(message = bannerMessage)
        }
    }

    if (wifiState == ConnectionState.PAIRING_REQUIRED) {
        PairingPinDialog(
            onSubmit = { pin -> controller.wifiEngine.submitPairingPin(pin) },
            onCancel = { controller.wifiEngine.cancelPairing() }
        )
    }

    if (showKeyboardSheet) {
        ModalBottomSheet(
            onDismissRequest = { showKeyboardSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            PhoneKeyboardInputSheetContent(
                isReady = controller.isTextInputReady(),
                onSendFullText = { text -> controller.sendKeyboardText(text, pressEnter = true) },
                onLiveDelta = { old, new -> controller.handleLiveKeyboardDelta(old, new) },
                onBackspace = { controller.sendBackspace() },
                onEnter = { controller.sendEnter() },
                onClose = { showKeyboardSheet = false }
            )
        }
    }

    if (showConnectionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showConnectionSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ConnectionModalContent(
                mode = activeMode,
                controller = controller,
                isScanning = wifiScanning,
                wifiStatus = wifiStatus,
                savedWifiTv = savedWifiTv,
                savedBtTv = savedBtTv,
                discoveredTvs = discoveredTvs,
                pairedBtDevices = pairedBtDevices,
                irProfile = irProfile,
                onRequestBtPermissions = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        btPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.BLUETOOTH_CONNECT,
                                Manifest.permission.BLUETOOTH_ADVERTISE,
                                Manifest.permission.BLUETOOTH_SCAN
                            )
                        )
                    }
                },
                onClose = { showConnectionSheet = false }
            )
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            SettingsModalContent(
                themeMode = themeMode,
                hapticsEnabled = hapticsEnabled,
                onSelectTheme = { controller.setThemeMode(it) },
                onToggleHaptics = { controller.toggleHaptics(it) },
                onClose = { showSettingsSheet = false }
            )
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun ConnectionModalContent(
    mode: ConnectionMode,
    controller: UnifiedRemoteController,
    isScanning: Boolean,
    wifiStatus: String,
    savedWifiTv: DiscoveredTv?,
    savedBtTv: PairedBtDevice?,
    discoveredTvs: List<DiscoveredTv>,
    pairedBtDevices: List<PairedBtDevice>,
    irProfile: IrBrandProfile,
    onRequestBtPermissions: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var manualIp by remember { mutableStateOf("") }
    var brandSearch by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (mode) {
            ConnectionMode.WIFI -> {
                Text("Wi-Fi TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

                if (savedWifiTv != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Saved TV", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Text(savedWifiTv.name, fontWeight = FontWeight.SemiBold)
                                Text("${savedWifiTv.host}:${savedWifiTv.port}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { controller.forgetCurrentSavedTv() }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Saved TV",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { controller.wifiEngine.startDiscovery() },
                        enabled = !isScanning
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scanning...")
                        } else {
                            Text("Scan Wi-Fi")
                        }
                    }
                    if (savedWifiTv != null) {
                        OutlinedButton(onClick = {
                            controller.wifiEngine.reconnectIfSaved()
                            onClose()
                        }) {
                            Text("Reconnect")
                        }
                    }
                }

                Text(
                    text = wifiStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                discoveredTvs.forEach { tv ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                controller.wifiEngine.connectOrPair(tv)
                                onClose()
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(tv.name, fontWeight = FontWeight.SemiBold)
                            Text("${tv.host}:${tv.port}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        label = { Text("Manual IP (e.g. 192.168.1.45)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            controller.connectManualWifiIp(manualIp)
                            onClose()
                        },
                        enabled = manualIp.isNotBlank()
                    ) {
                        Text("Pair")
                    }
                }
            }

            ConnectionMode.BLUETOOTH -> {
                Text("Bluetooth TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

                if (savedBtTv != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Saved TV", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Text(savedBtTv.name, fontWeight = FontWeight.SemiBold)
                                Text(savedBtTv.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { controller.forgetCurrentSavedTv() }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Saved TV",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (!controller.isBtSupported) {
                    Text("Requires Android 9.0 or newer.", color = MaterialTheme.colorScheme.error)
                } else if (!controller.btEngine.hasPermissions()) {
                    Button(onClick = onRequestBtPermissions) { Text("Grant Bluetooth Permission") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            controller.btEngine.initializeProfile()
                            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }
                        }) {
                            Text("Make Discoverable")
                        }
                        OutlinedButton(onClick = { controller.btEngine.refreshPairedDevices() }) {
                            Text("Refresh")
                        }
                    }

                    pairedBtDevices.forEach { dev ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    controller.btEngine.connectToDevice(dev.address)
                                    onClose()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(dev.name, fontWeight = FontWeight.SemiBold)
                                Text(dev.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            ConnectionMode.IR -> {
                Text("TV Maker (IR)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = brandSearch,
                    onValueChange = { brandSearch = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text("Search TV maker...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val filtered = IrBrandProfile.entries.filter {
                    brandSearch.isBlank() ||
                        it.displayName.contains(brandSearch, ignoreCase = true) ||
                        it.regionHint.contains(brandSearch, ignoreCase = true)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    filtered.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    controller.setIrProfile(profile)
                                    onClose()
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = profile == irProfile,
                                onClick = {
                                    controller.setIrProfile(profile)
                                    onClose()
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(profile.displayName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    profile.regionHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsModalContent(
    themeMode: AppThemeMode,
    hapticsEnabled: Boolean,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Appearance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tactile Haptics", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = hapticsEnabled, onCheckedChange = onToggleHaptics)
        }

        HorizontalDivider()

        AppThemeMode.entries.forEach { mode ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTheme(mode) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = mode == themeMode,
                    onClick = { onSelectTheme(mode) }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(mode.label, style = MaterialTheme.typography.bodyLarge)
            }
        }

        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Done")
        }
    }
}
```

---

Wait: Look at `MainActivity.kt` line 397 (`Text("Saved TV", fontSize = 11.sp, ...)`): make sure `import androidx.compose.ui.unit.sp` is included in `MainActivity.kt`!
Let's check imports in `MainActivity.kt` above: `dp` is imported, **`sp` is NOT imported in `MainActivity.kt`!**
Good catch! Let's add `import androidx.compose.ui.unit.sp` right after `import androidx.compose.ui.unit.dp` in `MainActivity.kt` (or tell them to add that 1 import line—even better, let's check if I already outputted it above—yes, I'm still writing the response right now so I can fix it right inside the code block before sending!!).

Let's inspect `MainActivity.kt` imports again carefully:
- `import androidx.compose.ui.unit.dp`
- `import androidx.compose.ui.unit.sp` -> MUST include!
- `Icons.Rounded.DeleteOutline` -> imported!
- `Icons.Rounded.Search` -> imported!
- `LocalContext` -> imported!
- `FontWeight` -> imported!
- `Button`, `CircularProgressIndicator`, `ExperimentalMaterial3Api`, `HorizontalDivider`, `Icon`, `IconButton`, `MaterialTheme`, `ModalBottomSheet`, `OutlinedButton`, `OutlinedTextField`, `RadioButton`, `Surface`, `Switch`, `Text`, `rememberModalBottomSheetState` -> all imported!

Wait: Look at `RemoteComponents.kt` too—are all imports present?
- `Icons.Rounded.Add`, `ArrowBack`, `Backspace`, `CheckCircle`, `FastForward`, `FastRewind`, `Home`, `Input`, `Keyboard`, `KeyboardArrowDown`, `KeyboardArrowLeft`, `KeyboardArrowRight`, `KeyboardArrowUp`, `Menu`, `Mic`, `PlayArrow`, `PowerSettingsNew`, `Remove`, `Send`, `Settings`, `TouchApp`, `Tune`, `VolumeOff` -> ALL imported!
- `dp`, `sp`, `Dp` -> ALL imported!

Let's update `MainActivity.kt` in the response above with `import androidx.compose.ui.unit.sp` included! Actually let's check if I can edit the code block above—yes, I haven't emitted anything yet! Let me put the fixed `MainActivity.kt` with `import androidx.compose.ui.unit.sp` right into the final response.Here is **Upgrade Batch 2** (the final 3 files). Replace these 3 files on GitHub and commit directly to `main`:

---

## Upgrade Batch 2 (Replace these 3 files on GitHub)

### 1. `app/src/main/java/com/candyremote/tv/core/UnifiedRemoteController.kt`
```kotlin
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
```

---

### 2. `app/src/main/java/com/candyremote/tv/ui/RemoteComponents.kt`
```kotlin
package com.candyremote.tv.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.candyremote.tv.model.ConnectionMode
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.RemoteAction
import com.candyremote.tv.model.RemoteLayoutTab
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun MinimalHeaderBar(
    mode: ConnectionMode,
    state: ConnectionState,
    isScanning: Boolean,
    titleText: String,
    onOpenConnection: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val dotColor = when {
        mode == ConnectionMode.IR -> Color(0xFF30D158)
        state == ConnectionState.CONNECTED -> Color(0xFF30D158)
        state == ConnectionState.CONNECTING || state == ConnectionState.DISCOVERING || isScanning ->
            MaterialTheme.colorScheme.primary
        state == ConnectionState.PAIRING_REQUIRED -> Color(0xFFFFD60A)
        state == ConnectionState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenConnection() },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isScanning && mode == ConnectionMode.WIFI) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.8.dp
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = titleText,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = mode.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Surface(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable { onOpenSettings() },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Appearance",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun SegmentedModeControl(
    selectedMode: ConnectionMode,
    onSelectMode: (ConnectionMode) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            ConnectionMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                    label = "seg_bg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "seg_fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(bg)
                        .clickable { onSelectMode(mode) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MinimalPadTabs(
    selectedTab: RemoteLayoutTab,
    onSelectTab: (RemoteLayoutTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(modifier = Modifier.padding(3.dp)) {
                RemoteLayoutTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val bg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                        label = "tab_bg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MatteButton(
    icon: ImageVector? = null,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    height: Dp = 50.dp
) {
    Surface(
        modifier = modifier
            .height(height)
            .clip(shape)
            .clickable { onClick() },
        shape = shape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null && label != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(label, fontSize = 12.sp, color = contentColor, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            } else if (label != null) {
                Text(label, fontSize = 15.sp, color = contentColor, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun TopUtilityStrip(
    isVoiceListening: Boolean,
    onAction: (RemoteAction) -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenKeyboard: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MatteButton(
            icon = Icons.Rounded.PowerSettingsNew,
            onClick = { onAction(RemoteAction.POWER) },
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.error,
            shape = RoundedCornerShape(50)
        )
        MatteButton(
            icon = Icons.Rounded.Mic,
            label = if (isVoiceListening) "Listening" else "Voice",
            onClick = onVoiceSearch,
            modifier = Modifier.weight(1.7f),
            containerColor = if (isVoiceListening) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isVoiceListening) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(50)
        )
        MatteButton(
            icon = Icons.Rounded.Keyboard,
            onClick = onOpenKeyboard,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(50)
        )
        MatteButton(
            icon = Icons.Rounded.Input,
            onClick = { onAction(RemoteAction.INPUT) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(50)
        )
        MatteButton(
            icon = Icons.Rounded.VolumeOff,
            onClick = { onAction(RemoteAction.MUTE) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(50)
        )
    }
}

@Composable
fun PrecisionClickpad(
    padSize: Dp = 224.dp,
    onAction: (RemoteAction) -> Unit
) {
    val subtleRing = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(padSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, subtleRing, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable { onAction(RemoteAction.DPAD_UP) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Up",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable { onAction(RemoteAction.DPAD_DOWN) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Down",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable { onAction(RemoteAction.DPAD_LEFT) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowLeft,
                    contentDescription = "Left",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable { onAction(RemoteAction.DPAD_RIGHT) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowRight,
                    contentDescription = "Right",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(82.dp)
                    .clip(CircleShape)
                    .clickable { onAction(RemoteAction.DPAD_CENTER) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, subtleRing, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
fun MinimalTouchpad(
    padHeight: Dp = 224.dp,
    onAction: (RemoteAction) -> Unit
) {
    var hint by remember { mutableStateOf("Swipe • Tap to select") }
    var dragAccumX by remember { mutableStateOf(0f) }
    var dragAccumY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(padHeight)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), RoundedCornerShape(28.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        hint = "Select"
                        onAction(RemoteAction.DPAD_CENTER)
                    }
                )
            }
            .pointerInput(Unit) {
                val step = 85f
                detectDragGestures(
                    onDragStart = {
                        dragAccumX = 0f
                        dragAccumY = 0f
                    },
                    onDragEnd = { hint = "Swipe • Tap to select" },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumX += dragAmount.x
                        dragAccumY += dragAmount.y
                        if (abs(dragAccumX) > abs(dragAccumY)) {
                            if (dragAccumX > step) {
                                dragAccumX = 0f
                                hint = "›"
                                onAction(RemoteAction.DPAD_RIGHT)
                            } else if (dragAccumX < -step) {
                                dragAccumX = 0f
                                hint = "‹"
                                onAction(RemoteAction.DPAD_LEFT)
                            }
                        } else {
                            if (dragAccumY > step) {
                                dragAccumY = 0f
                                hint = "⌄"
                                onAction(RemoteAction.DPAD_DOWN)
                            } else if (dragAccumY < -step) {
                                dragAccumY = 0f
                                hint = "⌃"
                                onAction(RemoteAction.DPAD_UP)
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = hint,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MinimalNumpad(onAction: (RemoteAction) -> Unit) {
    val rows = listOf(
        listOf("1" to RemoteAction.NUM_1, "2" to RemoteAction.NUM_2, "3" to RemoteAction.NUM_3),
        listOf("4" to RemoteAction.NUM_4, "5" to RemoteAction.NUM_5, "6" to RemoteAction.NUM_6),
        listOf("7" to RemoteAction.NUM_7, "8" to RemoteAction.NUM_8, "9" to RemoteAction.NUM_9)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { (digit, action) ->
                    MatteButton(
                        label = digit,
                        onClick = { onAction(action) },
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MatteButton(
                icon = Icons.Rounded.Menu,
                onClick = { onAction(RemoteAction.MENU) },
                modifier = Modifier.weight(1f),
                height = 48.dp,
                shape = RoundedCornerShape(14.dp)
            )
            MatteButton(
                label = "0",
                onClick = { onAction(RemoteAction.NUM_0) },
                modifier = Modifier.weight(1f),
                height = 48.dp,
                shape = RoundedCornerShape(14.dp)
            )
            MatteButton(
                icon = Icons.Rounded.Settings,
                onClick = { onAction(RemoteAction.SETTINGS) },
                modifier = Modifier.weight(1f),
                height = 48.dp,
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}

@Composable
fun ActionAndRockersSection(
    onAction: (RemoteAction) -> Unit,
    onAssistant: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MatteButton(
                icon = Icons.Rounded.ArrowBack,
                onClick = { onAction(RemoteAction.BACK) },
                modifier = Modifier.weight(1f),
                height = 48.dp
            )
            MatteButton(
                icon = Icons.Rounded.Home,
                onClick = { onAction(RemoteAction.HOME) },
                modifier = Modifier.weight(1f),
                height = 48.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
            MatteButton(
                icon = Icons.Rounded.Menu,
                onClick = { onAction(RemoteAction.MENU) },
                modifier = Modifier.weight(1f),
                height = 48.dp
            )
            MatteButton(
                icon = Icons.Rounded.Mic,
                label = "Assist",
                onClick = onAssistant,
                modifier = Modifier.weight(1.25f),
                height = 48.dp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SleekRockerPill(
                title = "VOL",
                onUp = { onAction(RemoteAction.VOL_UP) },
                onDown = { onAction(RemoteAction.VOL_DOWN) },
                modifier = Modifier.weight(1f)
            )

            Column(
                modifier = Modifier.weight(1.35f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MatteButton(
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onAction(RemoteAction.PLAY_PAUSE) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 54.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(18.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MatteButton(
                        icon = Icons.Rounded.FastRewind,
                        onClick = { onAction(RemoteAction.REWIND) },
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        shape = RoundedCornerShape(16.dp)
                    )
                    MatteButton(
                        icon = Icons.Rounded.FastForward,
                        onClick = { onAction(RemoteAction.FAST_FORWARD) },
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }

            SleekRockerPill(
                title = "CH",
                onUp = { onAction(RemoteAction.CH_UP) },
                onDown = { onAction(RemoteAction.CH_DOWN) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SleekRockerPill(
    title: String,
    onUp: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(112.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable { onUp() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "$title Up",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable { onDown() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Remove,
                    contentDescription = "$title Down",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun MinimalAppDock(onAction: (RemoteAction) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockIconItem(
                label = "YouTube",
                accent = Color(0xFFFF3B30),
                glyph = {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "YouTube",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = { onAction(RemoteAction.YOUTUBE) }
            )
            DockIconItem(
                label = "Netflix",
                accent = Color(0xFFE50914),
                glyph = {
                    Text("N", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                },
                onClick = { onAction(RemoteAction.NETFLIX) }
            )
            DockIconItem(
                label = "Prime",
                accent = Color(0xFF0A84FF),
                glyph = {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Prime",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = { onAction(RemoteAction.PRIME_VIDEO) }
            )
            DockIconItem(
                label = "Settings",
                accent = MaterialTheme.colorScheme.surfaceVariant,
                glyph = {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = { onAction(RemoteAction.SETTINGS) }
            )
        }
    }
}

@Composable
private fun DockIconItem(
    label: String,
    accent: Color,
    glyph: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            glyph()
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PhoneKeyboardInputSheetContent(
    isReady: Boolean,
    onSendFullText: (String) -> Unit,
    onLiveDelta: (String, String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onClose: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var liveTyping by remember { mutableStateOf(true) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(180)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Keyboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Live", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(checked = liveTyping, onCheckedChange = { liveTyping = it })
            }
        }

        if (!isReady) {
            Text(
                text = "Connect via Wi-Fi or Bluetooth to type with your phone keyboard.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { updated ->
                    if (liveTyping && isReady) onLiveDelta(text, updated)
                    text = updated
                },
                label = { Text("Type on TV...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (isReady) {
                            if (liveTyping) {
                                onEnter()
                                text = ""
                            } else if (text.isNotEmpty()) {
                                onSendFullText(text)
                                text = ""
                            }
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
            )

            IconButton(onClick = onBackspace, enabled = isReady) {
                Icon(Icons.Rounded.Backspace, contentDescription = "Backspace")
            }
            IconButton(
                onClick = {
                    if (liveTyping) {
                        onEnter()
                        text = ""
                    } else if (text.isNotEmpty()) {
                        onSendFullText(text)
                        text = ""
                    }
                },
                enabled = isReady
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Send")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onClose) { Text("Done") }
        }
    }
}

@Composable
fun PairingPinDialog(
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit
) {
    var pin by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text("Pair TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter the 6-character code shown on your TV.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6) pin = it.uppercase() },
                    label = { Text("6-character code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { onSubmit(pin) }, enabled = pin.trim().length == 6) {
                        Text("Pair")
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingFeedbackBanner(message: String?) {
    AnimatedVisibility(visible = message != null, enter = fadeIn(), exit = fadeOut()) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
```

---

### 3. `app/src/main/java/com/candyremote/tv/MainActivity.kt`
```kotlin
package com.candyremote.tv

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.candyremote.tv.core.UnifiedRemoteController
import com.candyremote.tv.model.AppThemeMode
import com.candyremote.tv.model.ConnectionMode
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.DiscoveredTv
import com.candyremote.tv.model.IrBrandProfile
import com.candyremote.tv.model.PairedBtDevice
import com.candyremote.tv.model.RemoteLayoutTab
import com.candyremote.tv.ui.ActionAndRockersSection
import com.candyremote.tv.ui.FloatingFeedbackBanner
import com.candyremote.tv.ui.MinimalAppDock
import com.candyremote.tv.ui.MinimalHeaderBar
import com.candyremote.tv.ui.MinimalNumpad
import com.candyremote.tv.ui.MinimalPadTabs
import com.candyremote.tv.ui.MinimalTouchpad
import com.candyremote.tv.ui.PairingPinDialog
import com.candyremote.tv.ui.PhoneKeyboardInputSheetContent
import com.candyremote.tv.ui.PrecisionClickpad
import com.candyremote.tv.ui.SegmentedModeControl
import com.candyremote.tv.ui.TopUtilityStrip
import com.candyremote.tv.ui.theme.CandyRemoteTheme

class MainActivity : ComponentActivity() {
    private var controllerRef: UnifiedRemoteController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val controller: UnifiedRemoteController = viewModel()
            controllerRef = controller
            val themeMode by controller.themeMode.collectAsState()

            CandyRemoteTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RemoteMainScreen(controller = controller)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controllerRef?.onAppResumed()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteMainScreen(controller: UnifiedRemoteController) {
    val context = LocalContext.current

    val activeMode by controller.activeMode.collectAsState()
    val activeTab by controller.activeTab.collectAsState()
    val themeMode by controller.themeMode.collectAsState()
    val irProfile by controller.irProfile.collectAsState()
    val hapticsEnabled by controller.hapticsEnabled.collectAsState()
    val bannerMessage by controller.bannerMessage.collectAsState()

    val wifiState by controller.wifiEngine.state.collectAsState()
    val wifiScanning by controller.wifiEngine.isScanning.collectAsState()
    val wifiStatus by controller.wifiEngine.statusMessage.collectAsState()
    val savedWifiTv by controller.wifiEngine.savedTv.collectAsState()
    val discoveredTvs by controller.wifiEngine.discoveredTvs.collectAsState()

    val btState by controller.btEngine.state.collectAsState()
    val btStatus by controller.btEngine.statusMessage.collectAsState()
    val savedBtTv by controller.btEngine.savedDevice.collectAsState()
    val pairedBtDevices by controller.btEngine.pairedDevices.collectAsState()

    val isVoiceListening by controller.voiceHelper.isListening.collectAsState()
    val voicePartial by controller.voiceHelper.partialText.collectAsState()

    var showConnectionSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showKeyboardSheet by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            controller.btEngine.initializeProfile { controller.btEngine.reconnectIfSaved() }
        } else {
            controller.showBanner("Bluetooth permission required")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) controller.startVoiceSearch()
        else controller.showBanner("Microphone permission required")
    }

    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.wifiEngine.reconnectIfSaved()
    }

    LaunchedEffect(activeMode) {
        if (activeMode == ConnectionMode.BLUETOOTH && !controller.btEngine.hasPermissions()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                btPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_ADVERTISE,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
            }
        } else if (activeMode == ConnectionMode.WIFI && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                wifiPermissionLauncher.launch(arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES))
            }
        }
    }

    val currentConnState = when (activeMode) {
        ConnectionMode.WIFI -> wifiState
        ConnectionMode.BLUETOOTH -> btState
        ConnectionMode.IR -> if (controller.hasIrBlaster) ConnectionState.CONNECTED else ConnectionState.ERROR
    }

    val headerTitle = when (activeMode) {
        ConnectionMode.WIFI -> {
            if (isVoiceListening && voicePartial.isNotBlank()) "Voice: $voicePartial"
            else if (wifiState == ConnectionState.CONNECTED && savedWifiTv != null) savedWifiTv!!.name
            else wifiStatus
        }
        ConnectionMode.BLUETOOTH -> {
            if (isVoiceListening && voicePartial.isNotBlank()) "Voice: $voicePartial"
            else if (btState == ConnectionState.CONNECTED && savedBtTv != null) savedBtTv!!.name
            else btStatus
        }
        ConnectionMode.IR -> {
            if (controller.hasIrBlaster) irProfile.displayName else "No IR Blaster"
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val compact = maxHeight < 700.dp
        val verticalGap = if (compact) 11.dp else 14.dp
        val padSize = if (compact) 196.dp else 224.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(verticalGap)
        ) {
            MinimalHeaderBar(
                mode = activeMode,
                state = currentConnState,
                isScanning = wifiScanning,
                titleText = headerTitle,
                onOpenConnection = { showConnectionSheet = true },
                onOpenSettings = { showSettingsSheet = true }
            )

            SegmentedModeControl(
                selectedMode = activeMode,
                onSelectMode = { controller.selectMode(it) }
            )

            TopUtilityStrip(
                isVoiceListening = isVoiceListening,
                onAction = { controller.sendAction(it) },
                onVoiceSearch = {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic || activeMode == ConnectionMode.IR) controller.startVoiceSearch()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onOpenKeyboard = { showKeyboardSheet = true }
            )

            MinimalPadTabs(
                selectedTab = activeTab,
                onSelectTab = { controller.selectTab(it) }
            )

            when (activeTab) {
                RemoteLayoutTab.DPAD -> PrecisionClickpad(
                    padSize = padSize,
                    onAction = { controller.sendAction(it) }
                )
                RemoteLayoutTab.TOUCHPAD -> MinimalTouchpad(
                    padHeight = padSize,
                    onAction = { controller.sendAction(it) }
                )
                RemoteLayoutTab.NUMPAD -> MinimalNumpad(onAction = { controller.sendAction(it) })
            }

            ActionAndRockersSection(
                onAction = { controller.sendAction(it) },
                onAssistant = { controller.triggerTvAssistantKey() }
            )

            MinimalAppDock(onAction = { controller.sendAction(it) })
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            FloatingFeedbackBanner(message = bannerMessage)
        }
    }

    if (wifiState == ConnectionState.PAIRING_REQUIRED) {
        PairingPinDialog(
            onSubmit = { pin -> controller.wifiEngine.submitPairingPin(pin) },
            onCancel = { controller.wifiEngine.cancelPairing() }
        )
    }

    if (showKeyboardSheet) {
        ModalBottomSheet(
            onDismissRequest = { showKeyboardSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            PhoneKeyboardInputSheetContent(
                isReady = controller.isTextInputReady(),
                onSendFullText = { text -> controller.sendKeyboardText(text, pressEnter = true) },
                onLiveDelta = { old, new -> controller.handleLiveKeyboardDelta(old, new) },
                onBackspace = { controller.sendBackspace() },
                onEnter = { controller.sendEnter() },
                onClose = { showKeyboardSheet = false }
            )
        }
    }

    if (showConnectionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showConnectionSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ConnectionModalContent(
                mode = activeMode,
                controller = controller,
                isScanning = wifiScanning,
                wifiStatus = wifiStatus,
                savedWifiTv = savedWifiTv,
                savedBtTv = savedBtTv,
                discoveredTvs = discoveredTvs,
                pairedBtDevices = pairedBtDevices,
                irProfile = irProfile,
                onRequestBtPermissions = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        btPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.BLUETOOTH_CONNECT,
                                Manifest.permission.BLUETOOTH_ADVERTISE,
                                Manifest.permission.BLUETOOTH_SCAN
                            )
                        )
                    }
                },
                onClose = { showConnectionSheet = false }
            )
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            SettingsModalContent(
                themeMode = themeMode,
                hapticsEnabled = hapticsEnabled,
                onSelectTheme = { controller.setThemeMode(it) },
                onToggleHaptics = { controller.toggleHaptics(it) },
                onClose = { showSettingsSheet = false }
            )
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun ConnectionModalContent(
    mode: ConnectionMode,
    controller: UnifiedRemoteController,
    isScanning: Boolean,
    wifiStatus: String,
    savedWifiTv: DiscoveredTv?,
    savedBtTv: PairedBtDevice?,
    discoveredTvs: List<DiscoveredTv>,
    pairedBtDevices: List<PairedBtDevice>,
    irProfile: IrBrandProfile,
    onRequestBtPermissions: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var manualIp by remember { mutableStateOf("") }
    var brandSearch by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (mode) {
            ConnectionMode.WIFI -> {
                Text("Wi-Fi TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

                if (savedWifiTv != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Saved TV", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Text(savedWifiTv.name, fontWeight = FontWeight.SemiBold)
                                Text("${savedWifiTv.host}:${savedWifiTv.port}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { controller.forgetCurrentSavedTv() }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Saved TV",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { controller.wifiEngine.startDiscovery() },
                        enabled = !isScanning
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scanning...")
                        } else {
                            Text("Scan Wi-Fi")
                        }
                    }
                    if (savedWifiTv != null) {
                        OutlinedButton(onClick = {
                            controller.wifiEngine.reconnectIfSaved()
                            onClose()
                        }) {
                            Text("Reconnect")
                        }
                    }
                }

                Text(
                    text = wifiStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                discoveredTvs.forEach { tv ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                controller.wifiEngine.connectOrPair(tv)
                                onClose()
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(tv.name, fontWeight = FontWeight.SemiBold)
                            Text("${tv.host}:${tv.port}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        label = { Text("Manual IP (e.g. 192.168.1.45)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            controller.connectManualWifiIp(manualIp)
                            onClose()
                        },
                        enabled = manualIp.isNotBlank()
                    ) {
                        Text("Pair")
                    }
                }
            }

            ConnectionMode.BLUETOOTH -> {
                Text("Bluetooth TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

                if (savedBtTv != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Saved TV", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Text(savedBtTv.name, fontWeight = FontWeight.SemiBold)
                                Text(savedBtTv.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { controller.forgetCurrentSavedTv() }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Saved TV",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (!controller.isBtSupported) {
                    Text("Requires Android 9.0 or newer.", color = MaterialTheme.colorScheme.error)
                } else if (!controller.btEngine.hasPermissions()) {
                    Button(onClick = onRequestBtPermissions) { Text("Grant Bluetooth Permission") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            controller.btEngine.initializeProfile()
                            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }
                        }) {
                            Text("Make Discoverable")
                        }
                        OutlinedButton(onClick = { controller.btEngine.refreshPairedDevices() }) {
                            Text("Refresh")
                        }
                    }

                    pairedBtDevices.forEach { dev ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    controller.btEngine.connectToDevice(dev.address)
                                    onClose()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(dev.name, fontWeight = FontWeight.SemiBold)
                                Text(dev.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            ConnectionMode.IR -> {
                Text("TV Maker (IR)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = brandSearch,
                    onValueChange = { brandSearch = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text("Search TV maker...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val filtered = IrBrandProfile.entries.filter {
                    brandSearch.isBlank() ||
                        it.displayName.contains(brandSearch, ignoreCase = true) ||
                        it.regionHint.contains(brandSearch, ignoreCase = true)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    filtered.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    controller.setIrProfile(profile)
                                    onClose()
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = profile == irProfile,
                                onClick = {
                                    controller.setIrProfile(profile)
                                    onClose()
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(profile.displayName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    profile.regionHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsModalContent(
    themeMode: AppThemeMode,
    hapticsEnabled: Boolean,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Appearance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tactile Haptics", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = hapticsEnabled, onCheckedChange = onToggleHaptics)
        }

        HorizontalDivider()

        AppThemeMode.entries.forEach { mode ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTheme(mode) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = mode == themeMode,
                    onClick = { onSelectTheme(mode) }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(mode.label, style = MaterialTheme.typography.bodyLarge)
            }
        }

        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Done")
        }
    }
}
