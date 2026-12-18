package com.kyizz.kcalyou.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.ui.theme.KcalTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Grande carte des calories : anneau animé à gauche, chiffres XXL à droite (hors du cercle).
 * Le bonus sport agrandit l'objectif du jour et apparaît dans une couleur dédiée.
 */
@Composable
fun CaloriesCard(
    consumed: Int,
    target: Int,
    modifier: Modifier = Modifier,
    bonus: Int = 0
) {
    val colors = KcalTheme.colors
    val effectiveTarget = target + bonus
    val remaining = effectiveTarget - consumed
    // À ±15 kcal près, l'objectif est considéré comme atteint pile.
    val atTarget = effectiveTarget > 0 && abs(remaining) <= AT_TARGET_TOLERANCE_KCAL
    val progress = when {
        atTarget -> 1f
        effectiveTarget > 0 -> consumed.toFloat() / effectiveTarget
        else -> 0f
    }
    val isOver = remaining < 0 && !atTarget
    val statusColor by animateColorAsState(
        targetValue = calorieRingColor(progress, colors),
        animationSpec = tween(600),
        label = "calStatus"
    )

    val animatedRemaining by animateIntAsState(abs(remaining), tween(900), label = "remaining")
    val animatedConsumed by animateIntAsState(consumed, tween(900), label = "consumed")
    val animatedPercent by animateIntAsState((progress * 100).roundToInt(), tween(900), label = "percent")

    KcalCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CalorieRing(consumed = consumed, baseTarget = target, bonus = bonus, size = 132.dp, strokeWidth = 16.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = if (bonus > 0 && !isOver) "💪" else "🔥", fontSize = 26.sp)
                    Text(
                        text = "$animatedPercent %",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Spacer(Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        atTarget -> "Objectif atteint 🎯"
                        isOver -> "Calories en trop"
                        else -> "Calories restantes"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatKcal(animatedRemaining),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black),
                        color = if (isOver) statusColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = " kcal",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.muted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.cardBorder)
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatColumn(label = "Mangé", value = formatKcal(animatedConsumed))
                    StatColumn(label = "Objectif", value = formatKcal(target))
                }
                if (bonus > 0) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.bonus.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.bonus)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "+${formatKcal(bonus)} kcal bonus sport",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.bonus
                        )
                    }
                }
            }
        }
    }
}

/** Écart (kcal) en dessous duquel l'objectif est considéré comme atteint pile. */
const val AT_TARGET_TOLERANCE_KCAL = 15

@Composable
private fun StatColumn(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = KcalTheme.colors.muted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

/**
 * Anneau des calories :
 *  - le cercle complet représente l'objectif du jour (cible + bonus sport) ;
 *  - la portion "bonus" de la piste est teintée en bleu : c'est de la marge gagnée en bougeant,
 *    et les calories mangées dans cette zone restent bleues (pas de culpabilité) ;
 *  - au-delà de 100 %, un second tour se dessine en rouge de plus en plus franc, et un trait
 *    marque la limite entre "assez" et "trop".
 */
@Composable
fun CalorieRing(
    consumed: Int,
    baseTarget: Int,
    bonus: Int,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    strokeWidth: Dp = 16.dp,
    content: @Composable () -> Unit = {}
) {
    val colors = KcalTheme.colors
    val total = (baseTarget + bonus).coerceAtLeast(1)
    val atTarget = baseTarget + bonus > 0 && abs(total - consumed) <= AT_TARGET_TOLERANCE_KCAL
    val targetProgress = if (atTarget) 1f else (consumed.toFloat() / total).coerceIn(0f, 2f)
    val targetBaseFrac = (baseTarget.toFloat() / total).coerceIn(0f, 1f)

    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) targetProgress else 0f,
        animationSpec = tween(1_100, easing = FastOutSlowInEasing),
        label = "calProgress"
    )
    val baseFrac by animateFloatAsState(targetBaseFrac, tween(700), label = "calBase")

    val overflow = overflowColor(targetProgress, colors)
    val mainTarget = when {
        targetProgress < RingThresholds.LOW -> colors.ringAmber
        targetProgress <= 1f -> colors.ringGreen
        // Au-delà de l'objectif, le premier tour se réchauffe légèrement
        else -> lerp(colors.ringGreen, com.kyizz.kcalyou.ui.theme.OverflowStart, 0.22f)
    }
    val mainColor by animateColorAsState(mainTarget, tween(600), label = "calMain")
    val overflowAnimated by animateColorAsState(overflow, tween(600), label = "calOverflow")
    val bonusTrack = colors.bonus.copy(alpha = if (colors.isDark) 0.26f else 0.2f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val diameter = min(this.size.width, this.size.height) - stroke
            val topLeft = Offset((this.size.width - diameter) / 2f, (this.size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val radius = diameter / 2f

            // Piste
            drawArc(colors.ringTrack, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))

            rotate(-90f) {
                // Marge "bonus sport" : piste teintée en menthe, fondue depuis la piste (sans trait)
                if (baseFrac < 0.995f) {
                    gradientArc(
                        listOf(
                            0f to colors.ringTrack,
                            baseFrac to colors.ringTrack,
                            (baseFrac + 0.05f).coerceAtMost(0.99f) to bonusTrack,
                            0.99f to bonusTrack
                        ),
                        sweepDeg = 360f,
                        topLeft = topLeft,
                        arcSize = arcSize,
                        stroke = stroke,
                        cap = StrokeCap.Butt
                    )
                }

                // Objectif atteint pile : cercle plein qui se chevauche lui-même, sans changer de couleur
                if (atTarget && progress >= 0.995f) {
                    fullRingWithOverlap(mainColor, ringLight(mainColor), topLeft, arcSize, stroke, radius)
                    return@rotate
                }

                // Premier tour : dégradé de teintes voisines ; dans la zone bonus, il glisse vers la menthe
                val firstLap = min(progress, 1f)
                val stops = mutableListOf(0f to ringLight(mainColor))
                if (firstLap <= baseFrac) {
                    stops += firstLap to mainColor
                } else {
                    stops += baseFrac to mainColor
                    stops += firstLap to colors.bonus
                }
                if (progress in 0.93f..1f) tipShadow(firstLap * 360f, radius, stroke, strength = 0.22f)
                gradientArc(stops, firstLap * 360f, topLeft, arcSize, stroke)

                // Dépassement : second tour posé en arrondi sur le premier, du corail au rouge profond
                if (progress > 1f) {
                    val excess = progress - 1f
                    tipShadow(excess * 360f, radius, stroke)
                    gradientArc(
                        listOf(0f to com.kyizz.kcalyou.ui.theme.OverflowStart, excess to overflowAnimated),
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
