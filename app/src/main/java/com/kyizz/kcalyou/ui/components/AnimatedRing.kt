package com.kyizz.kcalyou.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.ui.theme.KcalTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Anneau de progression animé façon Apple Watch.
 *  - Remplissage animé depuis 0 au premier affichage (animateFloatAsState).
 *  - Couleur automatique selon [ringColor] (ambre / vert / rouge, exception protéines).
 *  - Au-delà de 100 %, un second tour plus foncé se superpose avec une ombre à l'extrémité.
 */
@Composable
fun AnimatedRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    strokeWidth: Dp = 14.dp,
    isProtein: Boolean = false,
    color: Color? = null,
    trackColor: Color = KcalTheme.colors.ringTrack,
    animationDelayMs: Int = 0,
    content: @Composable BoxScope.() -> Unit = {}
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val raw = if (progress.isNaN()) 0f else progress.coerceIn(0f, 2f)
    // Quasiment pile sur l'objectif : cercle plein (pas de mini dépassement)
    val nearlyFull = raw in 0.993f..1.008f
    val safeProgress = if (nearlyFull) 1f else raw
    val animatedProgress by animateFloatAsState(
        targetValue = if (started) safeProgress else 0f,
        animationSpec = tween(
            durationMillis = 1_100,
            delayMillis = animationDelayMs,
            easing = FastOutSlowInEasing
        ),
        label = "ringProgress"
    )
    val ringColor = color ?: animatedRingColor(safeProgress, isProtein)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val diameter = min(this.size.width, this.size.height) - stroke
            val topLeft = Offset((this.size.width - diameter) / 2f, (this.size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            // Piste de fond
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )

            if (animatedProgress <= 0.001f) return@Canvas

            rotate(degrees = -90f) {
                val radius = diameter / 2f
                if (nearlyFull && animatedProgress >= 0.995f) {
                    fullRingWithOverlap(ringColor, ringLight(ringColor), topLeft, arcSize, stroke, radius)
                    return@rotate
                }
                // Premier tour : dégradé d'une teinte plus claire vers la couleur pleine
                val firstLap = min(animatedProgress, 1f)
                gradientArc(
                    listOf(0f to ringLight(ringColor), firstLap to ringColor),
                    sweepDeg = firstLap * 360f,
                    topLeft = topLeft,
                    arcSize = arcSize,
                    stroke = stroke
                )

                // Second tour (dépassement) : arrondi posé sur arrondi, ombre douce, teinte plus profonde
                if (animatedProgress > 1f) {
                    val excess = animatedProgress - 1f
                    tipShadow(excess * 360f, radius, stroke, strength = 0.32f)
                    gradientArc(
                        listOf(0f to ringColor, excess to lerp(ringColor, Color.Black, 0.22f)),
                        sweepDeg = excess * 360f,
                        topLeft = topLeft,
                        arcSize = arcSize,
                        stroke = stroke
                    )
                }
            }
        }
        content()
    }
}
