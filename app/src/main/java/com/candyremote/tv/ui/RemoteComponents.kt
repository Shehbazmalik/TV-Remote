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
            // Up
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

            // Down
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

            // Left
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

            // Right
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

            // Apple-style center touch/select disc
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
