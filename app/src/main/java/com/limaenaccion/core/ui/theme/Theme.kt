package com.limaenaccion.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.LocalAutofillHighlightBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    LIGHT,
    DARK,
    COLORBLIND,
    HIGH_CONTRAST
}

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.LIGHT }

private val LightColors = lightColorScheme(
    primary = BrandGreen,
    onPrimary = SurfaceWhite,
    primaryContainer = BrandGreenLight,
    onPrimaryContainer = BrandGreen,
    secondary = BrandGreen,
    secondaryContainer = BrandGreenLight,      // Elimina el rosado/lavanda por defecto de M3
    onSecondaryContainer = BrandGreen,
    tertiary = BrandGreen,
    tertiaryContainer = BrandGreenLight,
    onTertiaryContainer = BrandGreen,
    error = EmergencyRed,                      // En modo normal, el botón de llamada y alerta es ROJO
    onError = SurfaceWhite,
    errorContainer = EmergencyRedLight,
    onErrorContainer = EmergencyRed,
    background = BackgroundGray,
    onBackground = Color(0xFF111827),
    surface = SurfaceWhite,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF6B7280),
    outline = Color(0xFFE5E7EB),
    outlineVariant = Color(0xFFE5E7EB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4ADE80),
    onPrimary = Color(0xFF062E16),
    primaryContainer = Color(0xFF1E3A2F),
    onPrimaryContainer = Color(0xFF86EFAC),
    secondary = Color(0xFF4ADE80),
    secondaryContainer = Color(0xFF1E3A2F),
    onSecondaryContainer = Color(0xFF86EFAC),
    error = EmergencyRed,                      // En modo oscuro, alerta sigue siendo ROJO
    onError = SurfaceWhite,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFECACA),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF475569)
)

private val ColorblindColors = lightColorScheme(
    primary = AccessibleIntenseBlue,
    onPrimary = SurfaceWhite,
    primaryContainer = ColorblindPrimaryLight,
    onPrimaryContainer = AccessibleIntenseBlue,
    secondary = AccessibleIntenseBlue,
    secondaryContainer = ColorblindPrimaryLight, // Elimina el rosado en modo daltónico
    onSecondaryContainer = AccessibleIntenseBlue,
    tertiary = AccessibleIntenseBlue,
    tertiaryContainer = ColorblindPrimaryLight,
    onTertiaryContainer = AccessibleIntenseBlue,
    // Error/peligro en granate oscuro (10.9:1): se distingue del azul primario en todos los tipos de daltonismo
    error = ColorblindSemanticColors.danger,
    onError = SurfaceWhite,
    errorContainer = ColorblindSemanticColors.dangerContainer,
    onErrorContainer = ColorblindSemanticColors.onDangerContainer,
    background = BackgroundGray,
    onBackground = Color(0xFF111827),
    surface = SurfaceWhite,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF4B5563),          // 7.6:1
    outline = Color(0xFF767676),                   // bordes de campos 4.5:1 (WCAG 1.4.11 pide ≥ 3:1)
    outlineVariant = Color(0xFFD1D5DB)             // solo divisores decorativos
)

private val HighContrastColors = darkColorScheme(
    primary = HighContrastYellow,                 // 13.4:1 sobre el fondo
    onPrimary = Color(0xFF000000),                // 15:1 sobre amarillo
    primaryContainer = Color(0xFF2A2400),
    onPrimaryContainer = HighContrastYellow,      // 11.1:1
    secondary = HighContrastCyan,
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF00363D),
    onSecondaryContainer = HighContrastCyan,
    tertiary = HighContrastCyan,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF00363D),
    onTertiaryContainer = HighContrastCyan,
    error = HighContrastSemanticColors.danger,
    onError = Color(0xFF000000),
    errorContainer = HighContrastSemanticColors.dangerContainer,
    onErrorContainer = HighContrastSemanticColors.onDangerContainer,
    background = HighContrastBackground,
    onBackground = Color(0xFFFFFFFF),             // 18.7:1
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFE0E0E0),         // 12.6:1
    outline = HighContrastCyan,                   // bordes cian 12:1 (WCAG 1.4.11)
    outlineVariant = HighContrastCyan
)

@Composable
fun LimaEnAccionTheme(
    theme: String = "Sistema",
    fontSizeSp: Float = 16f,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val themeMode = when (theme.lowercase()) {
        "oscuro" -> AppThemeMode.DARK
        "claro" -> AppThemeMode.LIGHT
        "daltonico", "daltónico" -> AppThemeMode.COLORBLIND
        "altocontraste", "alto contraste" -> AppThemeMode.HIGH_CONTRAST
        else -> if (systemDark) AppThemeMode.DARK else AppThemeMode.LIGHT
    }
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.COLORBLIND -> ColorblindColors
        AppThemeMode.HIGH_CONTRAST -> HighContrastColors
    }

    CompositionLocalProvider(
        LocalAppThemeMode provides themeMode,
        LocalSemanticColors provides when (themeMode) {
            AppThemeMode.COLORBLIND -> ColorblindSemanticColors
            AppThemeMode.HIGH_CONTRAST -> HighContrastSemanticColors
            else -> NormalSemanticColors
        },
        // Quita el fondo amarillo que Android pinta en los campos autocompletados
        // (el autocompletado sigue funcionando, solo se oculta el resaltado).
        LocalAutofillHighlightBrush provides SolidColor(Color.Transparent)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = getTypography(fontSizeSp),
            content = content
        )
    }
}
