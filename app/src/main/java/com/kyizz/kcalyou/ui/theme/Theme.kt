package com.kyizz.kcalyou.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

private val LightFallback = lightColorScheme(
    primary = Graphite,
    onPrimary = Snow,
    primaryContainer = MistDeep,
    onPrimaryContainer = Graphite,
    secondary = GraphiteSoft,
    onSecondary = Snow,
    secondaryContainer = MistDeep,
    onSecondaryContainer = Graphite,
    tertiary = Accent,
    onTertiary = Snow,
    background = Mist,
    onBackground = Graphite,
    surface = Mist,
    onSurface = Graphite,
    surfaceVariant = MistDeep,
    onSurfaceVariant = Color(0xFF6E6E73),
    surfaceContainerLowest = Snow,
    surfaceContainerLow = Color(0xFFF9F9FB),
    surfaceContainer = Mist,
    surfaceContainerHigh = MistDeep,
    surfaceContainerHighest = Color(0xFFE2E2E8),
    outline = Color(0xFFC7C7CC),
    outlineVariant = Color(0xFFE3E3E8)
)

private val DarkFallback = darkColorScheme(
    primary = NightOn,
    onPrimary = Graphite,
    primaryContainer = NightSurfaceHigh,
    onPrimaryContainer = NightOn,
    secondary = Color(0xFFD1D1D6),
    onSecondary = Graphite,
    secondaryContainer = NightSurfaceHigh,
    onSecondaryContainer = NightOn,
    tertiary = AccentLight,
    onTertiary = Graphite,
    background = NightBackground,
    onBackground = NightOn,
    surface = NightBackground,
    onSurface = NightOn,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = Color(0xFFA1A1A6),
    surfaceContainerLowest = Color(0xFF080809),
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2E2E33),
    outline = Color(0xFF48484A),
    outlineVariant = Color(0xFF2C2C2E)
)

/**
 * Couleurs étendues propres à Kcalyou (fonds, cartes, anneaux, macros).
 */
@Immutable
data class KcalColors(
    val screenBackground: Color,
    val cardBackground: Color,
    val cardBorder: Color,
    val ringTrack: Color,
    val ringAmber: Color,
    val ringGreen: Color,
    val ringRed: Color,
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val muted: Color,
    /** Fond d'un élément sélectionné (option du quiz, puce…), toujours distinct de la carte. */
    val selectedContainer: Color,
    /** Couleur "bonus sport" : calories gagnées grâce à l'activité physique. */
    val bonus: Color,
    val isDark: Boolean
)

// ---------------------------------------------------------------------------
// Garde-fous de contraste (WCAG) : les couleurs système Material You de l'utilisateur sont
// conservées, mais éclaircies / assombries juste assez si elles manquent de contraste
// (cas typique : palette dynamique en nuances de gris).
// ---------------------------------------------------------------------------

private fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** Rapproche [color] du blanc (fond sombre) ou du noir (fond clair) jusqu'à atteindre [minRatio]. */
private fun ensureContrast(color: Color, background: Color, minRatio: Float): Color {
    if (contrastRatio(color, background) >= minRatio) return color
    val target = if (background.luminance() < 0.5f) Color.White else Color.Black
    var t = 0.05f
    while (t <= 1f) {
        val candidate = lerp(color, target, t)
        if (contrastRatio(candidate, background) >= minRatio) return candidate
        t += 0.05f
    }
    return target
}

/** Texte le plus lisible (blanc ou noir) sur [background]. */
private fun readableOn(background: Color): Color =
    if (contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)) Color.White else Color.Black

/** Écarte légèrement [color] de [reference] si les deux surfaces se confondent. */
private fun separateFrom(color: Color, reference: Color, minRatio: Float): Color {
    if (contrastRatio(color, reference) >= minRatio) return color
    val target = if (reference.luminance() < 0.5f) Color.White else Color.Black
    var t = 0.02f
    while (t <= 0.4f) {
        val candidate = lerp(color, target, t)
        if (contrastRatio(candidate, reference) >= minRatio) return candidate
        t += 0.02f
    }
    return lerp(color, target, 0.4f)
}

private fun ColorScheme.withSafeContrast(dark: Boolean): ColorScheme {
    val screen = if (dark) surface else surfaceContainer
    val card = separateFrom(if (dark) surfaceContainer else surfaceContainerLowest, screen, 1.12f)
    val safePrimary = ensureContrast(primary, card, 4.5f)
    val safeContainerHigh = separateFrom(surfaceContainerHigh, card, 1.15f)
    return copy(
        primary = safePrimary,
        onPrimary = readableOn(safePrimary),
        onSurface = ensureContrast(onSurface, card, 7f),
        onSurfaceVariant = ensureContrast(onSurfaceVariant, card, 4.5f),
        outline = ensureContrast(outline, card, 3f),
        outlineVariant = ensureContrast(outlineVariant, card, 1.6f),
        surfaceContainerHigh = safeContainerHigh,
        secondaryContainer = separateFrom(secondaryContainer, card, 1.4f),
        onSecondaryContainer = ensureContrast(onSecondaryContainer, separateFrom(secondaryContainer, card, 1.4f), 4.5f),
        error = ensureContrast(error, card, 4.5f)
    )
}

private fun kcalColorsFor(scheme: ColorScheme, dark: Boolean): KcalColors {
    // Fond légèrement teinté par Material You, cartes blanches (clair) ou élevées (sombre).
    val screen = if (dark) scheme.surface else scheme.surfaceContainer
    val card = separateFrom(if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest, screen, 1.12f)
    return KcalColors(
        screenBackground = screen,
        cardBackground = card,
        cardBorder = scheme.outlineVariant.copy(alpha = if (dark) 0.7f else 0.6f),
        ringTrack = scheme.onSurface.copy(alpha = if (dark) 0.14f else 0.07f),
        ringAmber = if (dark) RingAmberDark else RingAmberLight,
        ringGreen = if (dark) RingGreenDark else RingGreenLight,
        ringRed = if (dark) RingRedDark else RingRedLight,
        protein = ProteinTint,
        carbs = CarbsTint,
        fat = FatTint,
        muted = scheme.onSurfaceVariant,
        selectedContainer = separateFrom(
            scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f).compositeOver(card),
            card,
            1.35f
        ),
        bonus = if (dark) BonusDark else BonusLight,
        isDark = dark
    )
}

val LocalKcalColors = staticCompositionLocalOf {
    kcalColorsFor(LightFallback, dark = false)
}

/** Accès pratique : KcalTheme.colors.ringGreen, etc. */
object KcalTheme {
    val colors: KcalColors
        @Composable get() = LocalKcalColors.current
}

@Composable
fun KcalyouTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Couleurs dynamiques Material You (Android 12+)
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkFallback
        else -> LightFallback
    }
    val colorScheme = remember(baseScheme, darkTheme) { baseScheme.withSafeContrast(darkTheme) }
    val kcalColors = remember(colorScheme, darkTheme) { kcalColorsFor(colorScheme, darkTheme) }

    CompositionLocalProvider(LocalKcalColors provides kcalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = KcalShapes,
            content = content
        )
    }
}
