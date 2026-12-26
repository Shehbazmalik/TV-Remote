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
