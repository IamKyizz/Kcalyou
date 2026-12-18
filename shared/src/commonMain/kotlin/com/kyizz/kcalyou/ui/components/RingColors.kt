package com.kyizz.kcalyou.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.kyizz.kcalyou.ui.theme.KcalColors
import com.kyizz.kcalyou.ui.theme.KcalTheme

/**
 * Logique de couleur STRICTE des anneaux :
 *  - Ambre  : < 85 % de l'objectif
 *  - Vert   : 85 % → 110 %
 *  - Rouge  : > 110 %
 *  - Exception : les Protéines restent vertes au-delà de 85 %, même au-dessus de 100 %.
 */
object RingThresholds {
    const val LOW = 0.85f
    const val HIGH = 1.10f
}

enum class RingStatus { BELOW, ON_TARGET, OVER }

fun ringStatus(progress: Float, isProtein: Boolean = false): RingStatus = when {
    progress < RingThresholds.LOW -> RingStatus.BELOW
    isProtein -> RingStatus.ON_TARGET
    progress <= RingThresholds.HIGH -> RingStatus.ON_TARGET
    else -> RingStatus.OVER
}

fun ringColor(progress: Float, isProtein: Boolean, colors: KcalColors): Color =
    when (ringStatus(progress, isProtein)) {
        RingStatus.BELOW -> colors.ringAmber
        RingStatus.ON_TARGET -> colors.ringGreen
        RingStatus.OVER -> colors.ringRed
    }

/**
 * Couleur du dépassement calorique : orangé dès que l'objectif est franchi, de plus en plus
 * rouge à mesure que l'excès grandit (rouge franc à +30 %).
 */
fun overflowColor(progress: Float, @Suppress("UNUSED_PARAMETER") colors: KcalColors): Color {
    val excess = ((progress - 1f) / 0.30f).coerceIn(0f, 1f)
    return if (excess < 0.5f) {
        androidx.compose.ui.graphics.lerp(com.kyizz.kcalyou.ui.theme.OverflowStart, com.kyizz.kcalyou.ui.theme.OverflowMid, excess * 2f)
    } else {
        androidx.compose.ui.graphics.lerp(com.kyizz.kcalyou.ui.theme.OverflowMid, com.kyizz.kcalyou.ui.theme.OverflowDeep, (excess - 0.5f) * 2f)
    }
}

/** Version plus claire d'une couleur d'anneau (début du dégradé). */
fun ringLight(color: Color): Color = androidx.compose.ui.graphics.lerp(color, Color.White, 0.28f)

/**
 * Couleur d'un anneau de calories (jour) : ambre < 85 %, vert jusqu'à 100 %,
 * puis rouge progressif au-delà (voir [overflowColor]).
 */
fun calorieRingColor(progress: Float, colors: KcalColors): Color = when {
    progress < RingThresholds.LOW -> colors.ringAmber
    progress <= 1f -> colors.ringGreen
    else -> overflowColor(progress, colors)
}

/** Couleur de l'anneau avec transition animée lors d'un changement de palier. */
@Composable
fun animatedRingColor(progress: Float, isProtein: Boolean = false): Color {
    val target = ringColor(progress, isProtein, KcalTheme.colors)
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 600),
        label = "ringColor"
    )
    return color
}
