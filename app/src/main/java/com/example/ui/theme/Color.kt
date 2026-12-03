package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Dark Palette — Deep Obsidian Slate & Soft Indigo/Violet
val DarkBackground = Color(0xFF0B0F1A)
val DarkSurface = Color(0xFF101626)
val DarkSurfaceContainer = Color(0xFF141C2F)
val DarkSurfaceContainerHigh = Color(0xFF1B2540)
val DarkSurfaceContainerHighest = Color(0xFF233052)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334155)
val DarkOutlineVariant = Color(0xFF1E293B)

val DarkPrimary = Color(0xFF818CF8)
val DarkOnPrimary = Color(0xFF0E1330)
val DarkPrimaryContainer = Color(0xFF282F68)
val DarkOnPrimaryContainer = Color(0xFFE0E7FF)

val DarkSecondary = Color(0xFFA78BFA)
val DarkOnSecondary = Color(0xFF1E103C)
val DarkSecondaryContainer = Color(0xFF34245C)
val DarkOnSecondaryContainer = Color(0xFFEDE9FE)

val DarkTertiary = Color(0xFF38BDF8)
val DarkOnTertiary = Color(0xFF062336)
val DarkTertiaryContainer = Color(0xFF0E3954)
val DarkOnTertiaryContainer = Color(0xFFE0F2FE)

val DarkError = Color(0xFFF87171)
val DarkOnError = Color(0xFF3B0909)
val DarkErrorContainer = Color(0xFF4C1419)
val DarkOnErrorContainer = Color(0xFFFEE2E2)

// Light Palette — Cool Alabaster & Vivid Indigo
val LightBackground = Color(0xFFF4F6FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFFFFFFF)
val LightSurfaceContainerHigh = Color(0xFFEEF2FF)
val LightSurfaceContainerHighest = Color(0xFFE2E8F8)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)

val LightPrimary = Color(0xFF4F46E5)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE0E7FF)
val LightOnPrimaryContainer = Color(0xFF1E1B4B)

val LightSecondary = Color(0xFF7C3AED)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFEDE9FE)
val LightOnSecondaryContainer = Color(0xFF2E1065)

val LightTertiary = Color(0xFF0284C7)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFE0F2FE)
val LightOnTertiaryContainer = Color(0xFF0C4A6E)

val LightError = Color(0xFFDC2626)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)

@Immutable
data class AuraExtendedColors(
    val activeGreen: Color,
    val activeGreenContainer: Color,
    val onActiveGreenContainer: Color,
    val pausedDot: Color,
    val warningAmber: Color,
    val warningAmberContainer: Color,
    val onWarningAmberContainer: Color,
    val cardBorder: Color,
    val heroGlowActive: Color,
    val heroGlowPaused: Color,
    val whatsappAccent: Color,
    val whatsappBusinessAccent: Color,
    val instagramAccent: Color,
    val telegramAccent: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color
)

val DarkAuraExtendedColors = AuraExtendedColors(
    activeGreen = Color(0xFF22C55E),
    activeGreenContainer = Color(0xFF0D2E1E),
    onActiveGreenContainer = Color(0xFF86EFAC),
    pausedDot = Color(0xFF64748B),
    warningAmber = Color(0xFFF59E0B),
    warningAmberContainer = Color(0xFF32230A),
    onWarningAmberContainer = Color(0xFFFDE68A),
    cardBorder = Color(0xFF222E4A),
    heroGlowActive = Color(0x3322C55E),
    heroGlowPaused = Color(0x26818CF8),
    whatsappAccent = Color(0xFF25D366),
    whatsappBusinessAccent = Color(0xFF14B8A6),
    instagramAccent = Color(0xFFEC4899),
    telegramAccent = Color(0xFF38BDF8),
    incomingBubble = Color(0xFF1B2540),
    outgoingBubble = Color(0xFF29316B)
)

val LightAuraExtendedColors = AuraExtendedColors(
    activeGreen = Color(0xFF16A34A),
    activeGreenContainer = Color(0xFFDCFCE7),
    onActiveGreenContainer = Color(0xFF166534),
    pausedDot = Color(0xFF94A3B8),
    warningAmber = Color(0xFFD97706),
    warningAmberContainer = Color(0xFFFEF3C7),
    onWarningAmberContainer = Color(0xFF92400E),
    cardBorder = Color(0xFFE2E8F0),
    heroGlowActive = Color(0x2416A34A),
    heroGlowPaused = Color(0x1A4F46E5),
    whatsappAccent = Color(0xFF16A34A),
    whatsappBusinessAccent = Color(0xFF0D9488),
    instagramAccent = Color(0xFFDB2777),
    telegramAccent = Color(0xFF0284C7),
    incomingBubble = Color(0xFFF1F5F9),
    outgoingBubble = Color(0xFFE0E7FF)
)

val LocalAuraColors = staticCompositionLocalOf { DarkAuraExtendedColors }
