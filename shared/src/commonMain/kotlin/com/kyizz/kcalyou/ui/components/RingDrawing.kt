package com.kyizz.kcalyou.ui.components

import com.kyizz.kcalyou.util.toRadians
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

/**
 * Outils de dessin "premium" des anneaux (à appeler dans un rotate(-90°) : 0° = midi) :
 * arcs en dégradé de teintes voisines, bouts arrondis, et ombre douce sous l'extrémité qui
 * chevauche le tour précédent ("arrondi sur arrondi", sans trait de séparation).
 */

/**
 * Arc de 0° à [sweepDeg] coloré par un dégradé angulaire. [stops] : (fraction du tour, couleur),
 * fractions croissantes dans [0, 1]. Le dégradé revient à la première couleur en fin de tour pour
 * que le bout arrondi de départ (légèrement avant 0°) garde la bonne teinte.
 */
internal fun DrawScope.gradientArc(
    stops: List<Pair<Float, Color>>,
    sweepDeg: Float,
    topLeft: Offset,
    arcSize: Size,
    stroke: Float,
    cap: StrokeCap = StrokeCap.Round
) {
    if (sweepDeg <= 0.1f) return
    val cleaned = mutableListOf<Pair<Float, Color>>()
    stops.sortedBy { it.first }.forEach { (f, c) ->
        val frac = f.coerceIn(0f, 0.995f)
        if (cleaned.isEmpty() || frac > cleaned.last().first + 0.0005f) cleaned += frac to c
    }
    if (cleaned.isEmpty()) return
    if (cleaned.first().first > 0f) cleaned.add(0, 0f to cleaned.first().second)
    cleaned += 1f to cleaned.first().second
    drawArc(
        brush = Brush.sweepGradient(*cleaned.toTypedArray(), center = topLeft + Offset(arcSize.width / 2f, arcSize.height / 2f)),
        startAngle = 0f,
        sweepAngle = sweepDeg.coerceAtMost(360f),
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(stroke, cap = cap)
    )
}

/**
 * Anneau complet (objectif atteint) : la fin du tour passe par-dessus son début, dans la même
 * couleur, avec une ombre douce. Pas de trait, pas de changement de teinte.
 */
internal fun DrawScope.fullRingWithOverlap(
    color: Color,
    light: Color,
    topLeft: Offset,
    arcSize: Size,
    stroke: Float,
    radius: Float
) {
    // Tour complet en dégradé (le raccord à midi est recouvert juste après)
    gradientArc(listOf(0f to light, 0.98f to color), 360f, topLeft, arcSize, stroke, cap = StrokeCap.Butt)
    // Ombre de l'extrémité qui chevauche le début du tour
    tipShadow(14f, radius, stroke, strength = 0.30f)
    // Extrémité : même couleur que la fin du tour, posée sur le départ
    drawArc(
        color = color,
        startAngle = -30f,
        sweepAngle = 44f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(stroke, cap = StrokeCap.Round)
    )
}

/** Ombre portée floue sous l'extrémité d'un arc (effet de relief au chevauchement). */
internal fun DrawScope.tipShadow(angleDeg: Float, radius: Float, stroke: Float, strength: Float = 0.38f) {
    // Légèrement en avant de l'extrémité, dans le sens de rotation.
    val ahead = toRadians(angleDeg.toDouble() + 4.0)
    val tip = Offset(center.x + radius * cos(ahead).toFloat(), center.y + radius * sin(ahead).toFloat())
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = strength), Color.Black.copy(alpha = 0f)),
            center = tip,
            radius = stroke * 0.95f
        ),
        radius = stroke * 0.95f,
        center = tip
    )
}
