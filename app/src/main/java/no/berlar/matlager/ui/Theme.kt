package no.berlar.matlager.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat

private val Light = lightColorScheme(
    primary = Color(0xFF316B50), onPrimary = Color.White,
    primaryContainer = Color(0xFFDAECD9), onPrimaryContainer = Color(0xFF163D29),
    secondary = Color(0xFF626A57), background = Color(0xFFF7F8F2), surface = Color(0xFFF7F8F2),
    surfaceVariant = Color(0xFFE7EBE0), error = Color(0xFFB3261E)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA9D8B5), onPrimary = Color(0xFF133B27),
    primaryContainer = Color(0xFF2C513B), onPrimaryContainer = Color(0xFFD1EFD8),
    background = Color(0xFF121813), surface = Color(0xFF121813), surfaceVariant = Color(0xFF29332B)
)
@Composable fun MatlagerTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "DARK" -> true; "LIGHT" -> false; else -> isSystemInDarkTheme() }
    val view = LocalView.current
    SideEffect {
        (view.context as? android.app.Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
