package com.candyremote.tv.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.candyremote.tv.model.AppThemeMode

private val ObsidianColorScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF16243B),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF30D158),
    background = Color(0xFF0A0B0E),
    surface = Color(0xFF14161B),
    surfaceVariant = Color(0xFF1D2027),
    onBackground = Color(0xFFF5F7FA),
    onSurface = Color(0xFFF5F7FA),
    onSurfaceVariant = Color(0xFF8A92A1),
    outline = Color(0xFF282C36),
    error = Color(0xFFFF453A)
)

private val PureBlackColorScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF132238),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF30D158),
    background = Color(0xFF000000),
    surface = Color(0xFF0E1015),
    surfaceVariant = Color(0xFF181B22),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFF5F7FA),
    onSurfaceVariant = Color(0xFF88909E),
    outline = Color(0xFF222630),
    error = Color(0xFFFF453A)
)

private val CeramicLightColorScheme = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F0FF),
    onPrimaryContainer = Color(0xFF003270),
    secondary = Color(0xFF34C759),
    background = Color(0xFFF3F4F6),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE7E9EE),
    onBackground = Color(0xFF111317),
    onSurface = Color(0xFF111317),
    onSurfaceVariant = Color(0xFF6B7280),
    outline = Color(0xFFDCDFE6),
    error = Color(0xFFFF3B30)
)

@Composable
fun CandyRemoteTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val colorScheme = when (themeMode) {
        AppThemeMode.DARK -> ObsidianColorScheme
        AppThemeMode.AMOLED -> PureBlackColorScheme
        AppThemeMode.LIGHT -> CeramicLightColorScheme
        AppThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) ObsidianColorScheme else CeramicLightColorScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
