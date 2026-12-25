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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.candyremote.tv.ui.ConnectionStatusPill
import com.candyremote.tv.ui.FloatingFeedbackBanner
import com.candyremote.tv.ui.GestureTouchpadSection
import com.candyremote.tv.ui.LayoutTabBar
import com.candyremote.tv.ui.MinimalDpadSection
import com.candyremote.tv.ui.ModeSwitcherBar
import com.candyremote.tv.ui.NavigationAndRockersSection
import com.candyremote.tv.ui.NumpadAndAppsSection
import com.candyremote.tv.ui.PairingPinDialog
import com.candyremote.tv.ui.PhoneKeyboardInputSheetContent
import com.candyremote.tv.ui.QuickAppsStrip
import com.candyremote.tv.ui.TopUtilityRow
import com.candyremote.tv.ui.theme.CandyRemoteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val controller: UnifiedRemoteController = viewModel()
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
    val discoveredTvs by controller.wifiEngine.discoveredTvs.collectAsState()

    val btState by controller.btEngine.state.collectAsState()
    val btStatus by controller.btEngine.statusMessage.collectAsState()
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
            controller.btEngine.initializeProfile()
        } else {
            controller.showBanner("Bluetooth permission required")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            controller.startVoiceSearch()
        } else {
            controller.showBanner("Microphone permission required for Voice Search")
        }
    }

    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.wifiEngine.startDiscovery()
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

    val currentStatusText = when (activeMode) {
        ConnectionMode.WIFI -> wifiStatus
        ConnectionMode.BLUETOOTH -> btStatus
        ConnectionMode.IR -> if (controller.hasIrBlaster) {
            "IR Ready • ${irProfile.displayName}"
        } else {
            "No IR blaster detected on this phone"
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val compact = maxHeight < 700.dp
        val verticalGap = if (compact) 10.dp else 13.dp
        val dpadSize = if (compact) 190.dp else 216.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(verticalGap)
        ) {
            ModeSwitcherBar(
                selectedMode = activeMode,
                onSelectMode = { controller.selectMode(it) },
                onOpenSettings = { showSettingsSheet = true }
            )

            ConnectionStatusPill(
                mode = activeMode,
                state = currentConnState,
                isScanning = wifiScanning,
                statusText = if (isVoiceListening && voicePartial.isNotBlank()) "Voice: $voicePartial" else currentStatusText,
                onClick = { showConnectionSheet = true }
            )

            TopUtilityRow(
                isVoiceListening = isVoiceListening,
                onAction = { controller.sendAction(it) },
                onVoiceSearch = {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic || activeMode == ConnectionMode.IR) {
                        controller.startVoiceSearch()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onOpenKeyboard = { showKeyboardSheet = true }
            )

            LayoutTabBar(
                selectedTab = activeTab,
                onSelectTab = { controller.selectTab(it) }
            )

            when (activeTab) {
                RemoteLayoutTab.DPAD -> MinimalDpadSection(
                    dpadSize = dpadSize,
                    onAction = { controller.sendAction(it) }
                )
                RemoteLayoutTab.TOUCHPAD -> GestureTouchpadSection(
                    padHeight = dpadSize,
                    onAction = { controller.sendAction(it) }
                )
                RemoteLayoutTab.NUMPAD -> NumpadAndAppsSection(onAction = { controller.sendAction(it) })
            }

            QuickAppsStrip(onAction = { controller.sendAction(it) })

            NavigationAndRockersSection(
                onAction = { controller.sendAction(it) },
                onAssistant = { controller.triggerTvAssistantKey() }
            )

            Spacer(modifier = Modifier.height(8.dp))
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
                Text("Wi-Fi Android TVs", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Phone and TV must be on the same Wi-Fi network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { controller.wifiEngine.startDiscovery() },
                        enabled = !isScanning
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scanning...")
                        } else {
                            Text("Scan Wi-Fi")
                        }
                    }
                    OutlinedButton(onClick = { controller.wifiEngine.disconnect() }) {
                        Text("Disconnect")
                    }
                }

                Text(
                    text = wifiStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (discoveredTvs.isEmpty() && !isScanning) {
                    Text(
                        "No TVs found automatically. Tap Scan Wi-Fi or enter your TV's IP address below (Settings → Network → Wi-Fi on TV).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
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
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(tv.name, fontWeight = FontWeight.SemiBold)
                                Text("${tv.host}:${tv.port}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("Connect by IP (Manual)", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        label = { Text("TV IP (e.g. 192.168.1.45)") },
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
                        Text("Go")
                    }
                }
            }

            ConnectionMode.BLUETOOTH -> {
                Text("Bluetooth TV Remote", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (!controller.isBtSupported) {
                    Text(
                        "Bluetooth HID remote requires Android 9.0 or newer. Please use Wi-Fi or IR mode.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (!controller.btEngine.hasPermissions()) {
                    Text("Bluetooth permission is needed to pair and send commands.")
                    Button(onClick = onRequestBtPermissions) {
                        Text("Grant Bluetooth Permission")
                    }
                } else {
                    Text(
                        "1. Open TV Settings → Remotes & Accessories → Add accessory.\n2. Tap 'Make Discoverable' and pair your phone on TV, OR select a paired TV below:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(dev.name, fontWeight = FontWeight.SemiBold)
                                Text(dev.address, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    TextButton(onClick = { controller.btEngine.disconnect() }) {
                        Text("Disconnect Bluetooth")
                    }
                }
            }

            ConnectionMode.IR -> {
                Text("Select TV Maker (IR)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Point your phone's IR blaster at your TV and choose your TV maker:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = brandSearch,
                    onValueChange = { brandSearch = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text("Search TV brand (Samsung, Vestel, TCL...)") },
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
        Text("Appearance & Feel", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Haptic Vibration", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = hapticsEnabled, onCheckedChange = onToggleHaptics)
        }

        HorizontalDivider()
        Text("Dynamic Theme", style = MaterialTheme.typography.titleSmall)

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
