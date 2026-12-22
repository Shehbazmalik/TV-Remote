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

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF5E9EFF),
    onPrimary = Color(0xFF001C3B),
    primaryContainer = Color(0xFF132642),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFF7FD4C6),
    background = Color(0xFF000000),
    surface = Color(0xFF0A0C10),
    surfaceVariant = Color(0xFF151922),
    onBackground = Color(0xFFF2F4F8),
    onSurface = Color(0xFFF2F4F8),
    onSurfaceVariant = Color(0xFF9AA3B2),
    outline = Color(0xFF262C3A),
    error = Color(0xFFFF6B6B)
)

private val ModernDarkColorScheme = darkColorScheme(
    primary = Color(0xFF6BA6FF),
    onPrimary = Color(0xFF042147),
    primaryContainer = Color(0xFF1D3557),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF81E6D9),
    background = Color(0xFF11141B),
    surface = Color(0xFF181C26),
    surfaceVariant = Color(0xFF232938),
    onBackground = Color(0xFFEDF1F7),
    onSurface = Color(0xFFEDF1F7),
    onSurfaceVariant = Color(0xFFA0AABB),
    outline = Color(0xFF31394D),
    error = Color(0xFFFF6B6B)
)

private val ModernLightColorScheme = lightColorScheme(
    primary = Color(0xFF2962FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3ECFF),
    onPrimaryContainer = Color(0xFF0B2B6B),
    secondary = Color(0xFF00897B),
    background = Color(0xFFF5F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE9EEF7),
    onBackground = Color(0xFF11151E),
    onSurface = Color(0xFF11151E),
    onSurfaceVariant = Color(0xFF5D667A),
    outline = Color(0xFFD5DCE8),
    error = Color(0xFFD93025)
)

@Composable
fun CandyRemoteTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val colorScheme = when (themeMode) {
        AppThemeMode.AMOLED -> AmoledColorScheme
        AppThemeMode.DARK -> ModernDarkColorScheme
        AppThemeMode.LIGHT -> ModernLightColorScheme
        AppThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) ModernDarkColorScheme else ModernLightColorScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
