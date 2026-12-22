package com.candyremote.tv.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.candyremote.tv.model.ConnectionMode
import com.candyremote.tv.model.ConnectionState
import com.candyremote.tv.model.RemoteAction
import com.candyremote.tv.model.RemoteLayoutTab
import kotlin.math.abs

@Composable
fun ModeSwitcherBar(
    selectedMode: ConnectionMode,
    onSelectMode: (ConnectionMode) -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ConnectionMode.entries.forEach { mode ->
                    val selected = mode == selectedMode
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary
                        else Color.Transparent,
                        label = "mode_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "mode_fg"
                    )
                    val icon = when (mode) {
                        ConnectionMode.WIFI -> Icons.Rounded.Wifi
                        ConnectionMode.BLUETOOTH -> Icons.Rounded.Bluetooth
                        ConnectionMode.IR -> Icons.Rounded.SettingsRemote
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(bgColor)
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = mode.label,
                            color = contentColor,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable { onOpenSettings() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = "Theme & Settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ConnectionStatusPill(
    mode: ConnectionMode,
    state: ConnectionState,
    statusText: String,
    onClick: () -> Unit
) {
    val dotColor = when {
        mode == ConnectionMode.IR -> Color(0xFF4ADE80)
        state == ConnectionState.CONNECTED -> Color(0xFF4ADE80)
        state == ConnectionState.CONNECTING || state == ConnectionState.DISCOVERING ->
            MaterialTheme.colorScheme.primary
        state == ConnectionState.PAIRING_REQUIRED -> Color(0xFFFBBF24)
        state == ConnectionState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (mode == ConnectionMode.IR) "Preset" else "Connect",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun LayoutTabBar(
    selectedTab: RemoteLayoutTab,
    onSelectTab: (RemoteLayoutTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RemoteLayoutTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val icon = when (tab) {
                RemoteLayoutTab.DPAD -> Icons.Rounded.Tv
                RemoteLayoutTab.TOUCHPAD -> Icons.Rounded.TouchApp
                RemoteLayoutTab.NUMPAD -> Icons.Rounded.Dialpad
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(tab) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ModernKeyButton(
    icon: ImageVector? = null,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    height: Dp = 54.dp
) {
    Surface(
        modifier = modifier
            .height(height)
            .clip(shape)
            .clickable { onClick() },
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null && label != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
                    Text(label, fontSize = 10.sp, color = contentColor, fontWeight = FontWeight.Medium)
                }
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(22.dp))
            } else if (label != null) {
                Text(label, fontSize = 15.sp, color = contentColor, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun TopUtilityRow(
    isVoiceListening: Boolean,
    onAction: (RemoteAction) -> Unit,
    onVoiceSearch: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModernKeyButton(
            icon = Icons.Rounded.PowerSettingsNew,
            onClick = { onAction(RemoteAction.POWER) },
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
            contentColor = MaterialTheme.colorScheme.error
        )
        ModernKeyButton(
            icon = Icons.Rounded.Mic,
            label = if (isVoiceListening) "Listening" else "Voice",
            onClick = onVoiceSearch,
            modifier = Modifier.weight(1.6f),
            containerColor = if (isVoiceListening) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (isVoiceListening) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onPrimaryContainer
        )
        ModernKeyButton(
            icon = Icons.Rounded.Input,
            label = "Input",
            onClick = { onAction(RemoteAction.INPUT) },
            modifier = Modifier.weight(1f)
        )
        ModernKeyButton(
            icon = Icons.Rounded.VolumeOff,
            onClick = { onAction(RemoteAction.MUTE) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun MinimalDpadSection(onAction: (RemoteAction) -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(228.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Up
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable { onAction(RemoteAction.DPAD_UP) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Up",
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Down
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable { onAction(RemoteAction.DPAD_DOWN) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Down",
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Left
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable { onAction(RemoteAction.DPAD_LEFT) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowLeft,
                        contentDescription = "Left",
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Right
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable { onAction(RemoteAction.DPAD_RIGHT) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowRight,
                        contentDescription = "Right",
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Center OK button
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(80.dp)
                        .clip(CircleShape)
                        .clickable { onAction(RemoteAction.DPAD_CENTER) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "OK",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GestureTouchpadSection(onAction: (RemoteAction) -> Unit) {
    var gestureHint by remember { mutableStateOf("Swipe to navigate • Tap to OK") }
    var dragAccumX by remember { mutableStateOf(0f) }
    var dragAccumY by remember { mutableStateOf(0f) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(228.dp)
            .clip(RoundedCornerShape(28.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        gestureHint = "OK"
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
                    onDragEnd = {
                        gestureHint = "Swipe to navigate • Tap to OK"
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumX += dragAmount.x
                        dragAccumY += dragAmount.y
                        if (abs(dragAccumX) > abs(dragAccumY)) {
                            if (dragAccumX > step) {
                                dragAccumX = 0f
                                gestureHint = "Right"
                                onAction(RemoteAction.DPAD_RIGHT)
                            } else if (dragAccumX < -step) {
                                dragAccumX = 0f
                                gestureHint = "Left"
                                onAction(RemoteAction.DPAD_LEFT)
                            }
                        } else {
                            if (dragAccumY > step) {
                                dragAccumY = 0f
                                gestureHint = "Down"
                                onAction(RemoteAction.DPAD_DOWN)
                            } else if (dragAccumY < -step) {
                                dragAccumY = 0f
                                gestureHint = "Up"
                                onAction(RemoteAction.DPAD_UP)
                            }
                        }
                    }
                )
            },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = gestureHint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun NumpadAndAppsSection(onAction: (RemoteAction) -> Unit) {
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
                    ModernKeyButton(
                        label = digit,
                        onClick = { onAction(action) },
                        modifier = Modifier.weight(1f),
                        height = 48.dp
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModernKeyButton(
                icon = Icons.Rounded.Menu,
                onClick = { onAction(RemoteAction.MENU) },
                modifier = Modifier.weight(1f),
                height = 48.dp
            )
            ModernKeyButton(
                label = "0",
                onClick = { onAction(RemoteAction.NUM_0) },
                modifier = Modifier.weight(1f),
                height = 48.dp
            )
            ModernKeyButton(
                icon = Icons.Rounded.Settings,
                onClick = { onAction(RemoteAction.SETTINGS) },
                modifier = Modifier.weight(1f),
                height = 48.dp
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModernKeyButton(
                label = "YouTube",
                onClick = { onAction(RemoteAction.YOUTUBE) },
                modifier = Modifier.weight(1f),
                height = 44.dp,
                containerColor = Color(0xFFFF0000).copy(alpha = 0.14f),
                contentColor = Color(0xFFFF5252)
            )
            ModernKeyButton(
                label = "Netflix",
                onClick = { onAction(RemoteAction.NETFLIX) },
                modifier = Modifier.weight(1f),
                height = 44.dp,
                containerColor = Color(0xFFE50914).copy(alpha = 0.14f),
                contentColor = Color(0xFFFF4D4D)
            )
            ModernKeyButton(
                label = "Prime",
                onClick = { onAction(RemoteAction.PRIME_VIDEO) },
                modifier = Modifier.weight(1f),
                height = 44.dp,
                containerColor = Color(0xFF00A8E1).copy(alpha = 0.14f),
                contentColor = Color(0xFF38BDF8)
            )
        }
    }
}

@Composable
fun NavigationAndRockersSection(
    onAction: (RemoteAction) -> Unit,
    onAssistant: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Back / Home / Assistant / Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModernKeyButton(
                icon = Icons.Rounded.ArrowBack,
                label = "Back",
                onClick = { onAction(RemoteAction.BACK) },
                modifier = Modifier.weight(1f)
            )
            ModernKeyButton(
                icon = Icons.Rounded.Home,
                label = "Home",
                onClick = { onAction(RemoteAction.HOME) },
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            )
            ModernKeyButton(
                icon = Icons.Rounded.Menu,
                label = "Menu",
                onClick = { onAction(RemoteAction.MENU) },
                modifier = Modifier.weight(1f)
            )
            ModernKeyButton(
                icon = Icons.Rounded.Settings,
                label = "TV Mic",
                onClick = onAssistant,
                modifier = Modifier.weight(1f)
            )
        }

        // Volume Rocker + Playback + Channel Rocker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerticalRockerPill(
                title = "VOL",
                onUp = { onAction(RemoteAction.VOL_UP) },
                onDown = { onAction(RemoteAction.VOL_DOWN) },
                modifier = Modifier.weight(1f)
            )

            Column(
                modifier = Modifier.weight(1.3f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModernKeyButton(
                    icon = Icons.Rounded.PlayArrow,
                    label = "Play / Pause",
                    onClick = { onAction(RemoteAction.PLAY_PAUSE) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 56.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModernKeyButton(
                        icon = Icons.Rounded.FastRewind,
                        onClick = { onAction(RemoteAction.REWIND) },
                        modifier = Modifier.weight(1f),
                        height = 52.dp
                    )
                    ModernKeyButton(
                        icon = Icons.Rounded.FastForward,
                        onClick = { onAction(RemoteAction.FAST_FORWARD) },
                        modifier = Modifier.weight(1f),
                        height = 52.dp
                    )
                }
            }

            VerticalRockerPill(
                title = "CH",
                onUp = { onAction(RemoteAction.CH_UP) },
                onDown = { onAction(RemoteAction.CH_DOWN) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun VerticalRockerPill(
    title: String,
    onUp: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(118.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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
                Icon(Icons.Rounded.Add, contentDescription = "$title Up", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable { onDown() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "$title Down", tint = MaterialTheme.colorScheme.onSurface)
            }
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
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Pair with TV",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter the 6-character code displayed on your Candy TV screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6) pin = it.uppercase() },
                    label = { Text("6-character PIN (e.g. A1B2C3)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancel) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSubmit(pin) },
                        enabled = pin.trim().length == 6
                    ) {
                        Text("Pair")
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingFeedbackBanner(message: String?) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
