package com.limaenaccion.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BrandGreen = Color(0xFF14532D)
val BrandPinGreen = Color(0xFF15803D)
val BrandForestDark = Color(0xFF0F2B1E)
val BrandGreenLight = Color(0xFFEFF6EF)
val EmergencyRed = Color(0xFFDC2626)
val EmergencyRedLight = Color(0xFFFCE7E7)
val SurfaceWhite = Color(0xFFFFFFFF)
val BackgroundGray = Color(0xFFF3F4F6)

// Paleta de accesibilidad universal para daltonismo (Deuteranopía / Protanopía)
val AccessibleIntenseBlue = Color(0xFF0D47A1) // Azul profundo de alto contraste WCAG AAA (>8.5:1)
val ColorblindPrimary = AccessibleIntenseBlue
val ColorblindPrimaryLight = Color(0xFFE5F1F9)
val ColorblindWarning = Color(0xFFE69F00)
val ColorblindDanger = Color(0xFFD55E00)
val ColorblindDangerLight = Color(0xFFFBECE6)
val ColorblindDeepNavy = Color(0xFF061E45)


// ─────────────────────────────────────────────────────────────────────────────
// Colores semánticos (tipos de incidente, estados, peligro/aviso/éxito y pantalla SOS).
// Modo daltónico verificado según WCAG 2.2:
//  • 1.4.3 Contraste de texto ≥ 4.5:1 sobre blanco y sobre el chip tintado al 15 %.
//  • 1.4.11 Contraste no textual ≥ 3:1 (iconos, bordes de campos).
//  • 1.4.1 El color nunca es la única señal: los tipos y estados también llevan icono y texto.
// Además, cada par de colores se mantiene distinguible (ΔE ≥ 20) simulando protanopía,
// deuteranopía y tritanopía (Machado et al., 2009).
// ─────────────────────────────────────────────────────────────────────────────
@Immutable
data class SemanticColors(
    // Tipos de incidente
    val robo: Color,
    val sospechoso: Color,
    val incendio: Color,
    val medico: Color,
    val accidente: Color,
    val vandalismo: Color,
    // Estados de un incidente
    val statusReportado: Color,
    val statusEnAtencion: Color,
    val statusResuelto: Color,
    // Semánticos sobre fondo claro
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val warningBorder: Color,
    val onWarningContainer: Color,
    val success: Color,
    // Pantalla SOS activa (fondo oscuro)
    val sosBackground: Color,
    val sosCard: Color,
    val sosCardBorder: Color,
    val sosOk: Color,
    val sosError: Color,
    val sosPending: Color,
    val sosInfo: Color,
    val sosCallContactButton: Color,
    val sosPoliceButton: Color,
    val sosSamuButton: Color,
    val sosFireButton: Color,
    val sosDeactivateDemoButton: Color
)

val NormalSemanticColors = SemanticColors(
    robo = Color(0xFFDC2626),
    sospechoso = Color(0xFF7C3AED),
    incendio = Color(0xFFD97706),
    medico = Color(0xFF2563EB),
    accidente = Color(0xFF9333EA),
    vandalismo = Color(0xFF475569),
    statusReportado = Color(0xFFD97706),
    statusEnAtencion = Color(0xFF2563EB),
    statusResuelto = Color(0xFF16A34A),
    danger = Color(0xFFDC2626),
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF991B1B),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    warningBorder = Color(0xFFF59E0B),
    onWarningContainer = Color(0xFF78350F),
    success = Color(0xFF16A34A),
    sosBackground = Color(0xFF7F1D1D),
    sosCard = Color(0xFF991B1B),
    sosCardBorder = Color(0xFFB91C1C),
    sosOk = Color(0xFF22C55E),
    sosError = Color(0xFFF87171),
    sosPending = Color(0xFFFBBF24),
    sosInfo = Color(0xFF38BDF8),
    sosCallContactButton = Color(0xFF16A34A),
    sosPoliceButton = Color(0xFFDC2626),
    sosSamuButton = Color(0xFF0284C7),
    sosFireButton = Color(0xFFEA580C),
    sosDeactivateDemoButton = Color(0xFF6B21A8)
)

val ColorblindSemanticColors = SemanticColors(
    // Tipos: tono + luminosidad distintos; todos ≥ 4.6:1 sobre blanco y sobre chip
    robo = Color(0xFF651105),        // granate
    sospechoso = Color(0xFF65045B),  // ciruela
    incendio = Color(0xFF885011),    // ocre
    medico = Color(0xFF1140B3),      // azul
    accidente = Color(0xFF077544),   // verde azulado
    vandalismo = Color(0xFF3D3D3D),  // gris carbón
    statusReportado = Color(0xFF8A5A00),
    statusEnAtencion = Color(0xFF1140B3),
    statusResuelto = Color(0xFF077544),
    danger = Color(0xFF7A1410),      // 10.9:1 — distinto del azul primario
    dangerContainer = Color(0xFFFBE9E7),
    onDangerContainer = Color(0xFF7A1410),
    warning = Color(0xFF8A5A00),     // 5.9:1
    warningContainer = Color(0xFFFFF4D6),
    warningBorder = Color(0xFF8A5A00),
    onWarningContainer = Color(0xFF5C3B00),
    success = Color(0xFF086CA1),     // éxito en azul (no verde) para protanopía/deuteranopía
    // SOS: fondo azul marino y acentos Okabe-Ito claros (≥ 6:1 sobre la tarjeta)
    sosBackground = Color(0xFF0B1F3A),
    sosCard = Color(0xFF13294B),
    sosCardBorder = Color(0xFF3A5A8C),
    sosOk = Color(0xFF56B4E9),       // celeste
    sosError = Color(0xFFFF9E80),    // bermellón claro
    sosPending = Color(0xFFF0E442),  // amarillo
    sosInfo = Color(0xFFD9D9D9),     // gris claro
    sosCallContactButton = Color(0xFF086CA1),
    sosPoliceButton = Color(0xFF7A1410),
    sosSamuButton = Color(0xFF1140B3),
    sosFireButton = Color(0xFF885011),
    sosDeactivateDemoButton = Color(0xFF65045B)
)

// Alto contraste (baja visión / pleno sol): fondo #121212, primario amarillo #FFD700 (13.4:1) y bordes cian #00E5FF.
// Todo texto y color de estado ≥ 7:1 (WCAG 2.2 AAA, criterio 1.4.6), también sobre los chips tintados.
// Los tipos se diferencian además por icono y texto (1.4.1); para distinguir por color está el modo Daltónico.
val HighContrastYellow = Color(0xFFFFD700)
val HighContrastCyan = Color(0xFF00E5FF)
val HighContrastBackground = Color(0xFF121212)

val HighContrastSemanticColors = SemanticColors(
    robo = Color(0xFFFFB59E),
    sospechoso = Color(0xFFFFB8EE),
    incendio = Color(0xFFFFC14D),
    medico = Color(0xFFA5DCFF),
    accidente = Color(0xFF4DE0A6),
    vandalismo = Color(0xFFE0E0E0),
    statusReportado = HighContrastYellow,
    statusEnAtencion = Color(0xFFA5DCFF),
    statusResuelto = Color(0xFF4DE0A6),
    danger = Color(0xFFFFB59E),          // 9.8:1
    dangerContainer = Color(0xFF3B1A12),
    onDangerContainer = Color(0xFFFFB59E), // 9.2:1
    warning = HighContrastYellow,
    warningContainer = Color(0xFF2A2400),
    warningBorder = HighContrastYellow,
    onWarningContainer = HighContrastYellow, // 11.1:1
    success = Color(0xFFA5DCFF),
    sosBackground = Color(0xFF000000),
    sosCard = HighContrastBackground,
    sosCardBorder = HighContrastCyan,
    sosOk = Color(0xFFA5DCFF),
    sosError = Color(0xFFFFB59E),
    sosPending = HighContrastYellow,
    sosInfo = Color(0xFFFFFFFF),
    // Botones con texto blanco: todos ≥ 7.3:1
    sosCallContactButton = Color(0xFF005A8C),
    sosPoliceButton = Color(0xFF8B0000),
    sosSamuButton = Color(0xFF0B3D91),
    sosFireButton = Color(0xFF7A3E00),
    sosDeactivateDemoButton = Color(0xFF4A0057)
)

val LocalSemanticColors = staticCompositionLocalOf { NormalSemanticColors }
