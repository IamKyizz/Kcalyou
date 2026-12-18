package com.kyizz.kcalyou.ui.mascot

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pierrot, la mascotte de Kcalyou : un galet gris, sans bouche, avec deux yeux globuleux dont
 * les pupilles roulent selon l'accéléromètre du téléphone.
 */
object Pierrot {
    const val NAME = "Pierrot"

    fun phrases(mood: PierrotMood, streak: Int): List<String> = when (mood) {
        PierrotMood.SOMMEIL -> listOf(
            "Zzz… Réveille-moi avec ton premier repas.",
            "Je recharge mes batteries de caillou…",
            "Encore cinq minutes… ou un petit-déj ?"
        )
        PierrotMood.RYTHME -> listOf(
            "On garde le rythme, tranquille.",
            "Solide comme un roc. 🪨",
            "Pas à pas, ça roule. Enfin… je roule."
        )
        PierrotMood.OBJECTIF -> listOf(
            "Objectif atteint ! Je brille de fierté ✨",
            "Pile dans la cible, bien joué !",
            "Regarde comme je suis poli… comme un galet de rivière."
        )
        PierrotMood.FAIM -> listOf(
            "Je manque d'énergie… un petit repas ?",
            "Je me sens un peu friable aujourd'hui.",
            "Même un caillou a besoin de carburant."
        )
        PierrotMood.LEGER_EXCES -> listOf(
            "Ouh là, ça commence à peser…",
            "Je transpire un peu, on lève le pied ?",
            "Pas de panique, demain on s'équilibre."
        )
        PierrotMood.GROS_EXCES -> listOf(
            "Surchauffe ! Je suis en fusion 🌋",
            "Trop lourd pour bouger… demain on repart.",
            "Je refroidis doucement. Une petite marche ?"
        )
        PierrotMood.INACTIF -> listOf(
            "Hé… tu m'as oublié ? Je prends la poussière.",
            "La mousse commence à pousser sur moi…",
            "Je m'ennuie. Raconte-moi ce que tu manges !"
        )
        PierrotMood.STREAK -> listOf(
            "$streak jours de suite, je suis indestructible 💎",
            "Série en cours : rien ne m'arrête !",
            "Taillé dans le diamant. Comme ta régularité."
        )
    }
}

/** Les humeurs de Pierrot, calculées d'après la journée. */
enum class PierrotMood(val label: String) {
    SOMMEIL("En attente"),
    RYTHME("Dans le rythme"),
    OBJECTIF("Objectif atteint"),
    FAIM("Pas assez mangé"),
    LEGER_EXCES("Léger dépassement"),
    GROS_EXCES("Gros excès"),
    INACTIF("Oubli de suivi"),
    STREAK("Série de réussites");

    companion object {
        /**
         * @param progress consommé / objectif du jour (bonus sport compris)
         * @param daysSinceLastMeal jours depuis le dernier repas noté (null = jamais)
         */
        fun compute(
            consumed: Int,
            progress: Float,
            hour: Int,
            isToday: Boolean,
            daysSinceLastMeal: Long?,
            streak: Int
        ): PierrotMood {
            if (!isToday) {
                return when {
                    consumed == 0 -> INACTIF
                    progress > 1.15f -> GROS_EXCES
                    progress > 1.0f -> LEGER_EXCES
                    progress >= 0.85f -> OBJECTIF
                    progress < 0.6f -> FAIM
                    else -> RYTHME
                }
            }
            return when {
                consumed == 0 && daysSinceLastMeal != null && daysSinceLastMeal >= 2 -> INACTIF
                consumed == 0 && hour < 14 -> SOMMEIL
                consumed == 0 -> FAIM
                progress > 1.15f -> GROS_EXCES
                progress > 1.0f -> LEGER_EXCES
                progress >= 0.85f -> if (streak >= 3) STREAK else OBJECTIF
                hour >= 20 && progress < 0.6f -> FAIM
                streak >= 3 -> STREAK
                else -> RYTHME
            }
        }
    }
}

// ---------------------------------------------------------------------------- Physique des yeux

/** Simulation ressort amortie d'une pupille (dans le disque unité). */
private class PupilSim(val stiffness: Float, val damping: Float) {
    var pos = Offset(0f, 0.4f)
    var vel = Offset.Zero

    fun step(target: Offset, dt: Float) {
        val force = (target - pos) * stiffness - vel * damping
        vel += force * dt
        pos += vel * dt
        val d = pos.getDistance()
        if (d > 1f) {
            val n = pos / d
            pos = n
            val vn = vel.x * n.x + vel.y * n.y
            if (vn > 0f) vel -= n * (vn * 1.7f) // rebond sur le bord de l'œil
        }
    }

    fun kick(strength: Float) {
        val a = Random.nextFloat() * 2f * PI.toFloat()
        vel += Offset(cos(a), sin(a)) * strength
    }
}

/**
 * Direction "vers le bas" lue par l'accéléromètre (écran : x à droite, y vers le bas), dans le
 * disque unité. Secouer le téléphone fait gigoter les pupilles. Écouteur actif seulement quand
 * l'app est visible.
 */
@Composable
private fun rememberGravityTarget(): State<Offset?> {
    val context = LocalContext.current
    val target: MutableState<Offset?> = remember { mutableStateOf(null) }
    LifecycleStartEffect(Unit) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = -event.values[0] / SensorManager.GRAVITY_EARTH
                val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                val v = Offset(gx, gy)
                val d = v.getDistance()
                target.value = if (d > 1f) v / d else v
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onStopOrDispose { manager?.unregisterListener(listener) }
    }
    return target
}

// ---------------------------------------------------------------------------- Composable

/**
 * Dessin animé de Pierrot. [tapCount] : incrémenter pour le faire sursauter (pupilles qui
 * s'affolent et corps qui rebondit).
 */
@Composable
fun PierrotMascot(
    mood: PierrotMood,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    tapCount: Int = 0,
    /** Tenue saisonnière (null = aucune) ; par défaut celle du jour. */
    season: PierrotSeason? = remember { PierrotSeason.forDate(LocalDate.now()) }
) {
    val gravity by rememberGravityTarget()
    val left = remember { PupilSim(stiffness = 55f, damping = 6f) }
    val right = remember { PupilSim(stiffness = 70f, damping = 7.5f) }
    val pupils = remember { mutableStateOf(Pair(left.pos, right.pos)) }
    val textMeasurer = rememberTextMeasurer()

    // Boucle physique (s'arrête d'elle-même quand l'écran n'est plus dessiné).
    LaunchedEffect(Unit) {
        var last = 0L
        val start = System.nanoTime()
        while (true) {
            withFrameNanos { t ->
                val dt = if (last == 0L) 0.016f else ((t - last) / 1e9f).coerceIn(0.001f, 0.05f)
                last = t
                val idle = ((t - start) / 1e9f).let { s -> Offset(sin(s * 0.7f) * 0.5f, 0.35f + cos(s * 0.5f) * 0.25f) }
                val g = gravity ?: idle
                left.step(g, dt)
                right.step(g, dt)
                pupils.value = Pair(left.pos, right.pos)
            }
        }
    }

    // Clignement aléatoire
    val blink = remember { Animatable(0f) }
    LaunchedEffect(mood) {
        while (true) {
            delay(Random.nextLong(2_800, 6_000))
            if (mood == PierrotMood.SOMMEIL) continue
            blink.animateTo(1f, tween(70))
            blink.animateTo(0f, tween(110))
        }
    }

    // Sursaut au toucher
    val bounce = remember { Animatable(0f) }
    LaunchedEffect(tapCount) {
        if (tapCount == 0) return@LaunchedEffect
        left.kick(9f)
        right.kick(11f)
        bounce.snapTo(1f)
        bounce.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 300f))
    }

    val infinite = rememberInfiniteTransition(label = "pierrot")
    val time by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart),
        label = "pierrotTime"
    )

    Canvas(modifier = modifier.size(size)) {
        drawPierrot(
            mood = mood,
            pupilL = pupils.value.first,
            pupilR = pupils.value.second,
            blink = blink.value,
            bounce = bounce.value,
            t = time,
            season = season,
            drawZ = { text, pos, alpha, fontSize ->
                drawText(
                    textMeasurer = textMeasurer,
                    text = text,
                    topLeft = pos,
                    style = TextStyle(
                        color = Color(0xFF8A94A6).copy(alpha = alpha),
                        fontSize = fontSize.sp,
                        fontWeight = FontWeight.Black
                    )
                )
            }
        )
    }
}

// ---------------------------------------------------------------------------- Dessin

private data class Look(
    val light: Color,
    val dark: Color,
    val sx: Float,
    val sy: Float,
    /**
     * Paupière supérieure (part de l'œil couverte) et inclinaison en degrés pour l'œil gauche
     * (+ = coin intérieur plus bas → air fâché ; − = coin extérieur plus bas → air las/triste).
     */
    val lid: Float,
    val lidTilt: Float,
    /** Paupière inférieure (yeux "rieurs" / fiers). */
    val lowerLid: Float = 0f,
    /** Décalage de regard ajouté aux pupilles. */
    val gaze: Offset = Offset.Zero,
    /** Yeux complètement fermés (sommeil). */
    val closed: Boolean = false
)

private val StoneLight = Color(0xFFC6CACF)
private val StoneDark = Color(0xFF767C85)

private fun lookFor(mood: PierrotMood, t: Float): Look {
    val pulse = (sin(t * 2f * PI.toFloat()) + 1f) / 2f
    return when (mood) {
        PierrotMood.SOMMEIL -> Look(StoneLight, StoneDark, 1.03f + pulse * 0.02f, 0.95f - pulse * 0.02f, 0f, 0f, closed = true)
        PierrotMood.RYTHME -> Look(StoneLight, StoneDark, 1f, 1f, 0f, 0f)
        PierrotMood.OBJECTIF -> Look(Color(0xFFD3D7DC), Color(0xFF7C838C), 1f, 1.02f, 0f, 0f, lowerLid = 0.28f)
        PierrotMood.FAIM -> Look(Color(0xFFADAFB2), Color(0xFF7E8083), 1.01f, 0.95f, 0.46f, -12f, gaze = Offset(0f, 0.5f))
        // 😅 : yeux plissés "souriants", sourcils remontés, grosse goutte de sueur
        PierrotMood.LEGER_EXCES -> Look(StoneLight, StoneDark, 1.05f, 0.95f, 0f, 0f, lowerLid = 0.4f, gaze = Offset(-0.3f, -0.35f))
        // Colère : roche sombre légèrement rougie, sourcils froncés (coin intérieur bas)
        PierrotMood.GROS_EXCES -> Look(
            lerp(Color(0xFFAFA4A2), Color(0xFFB99A94), pulse),
            Color(0xFF5E5352),
            1.07f, 0.93f, 0.4f, 22f, gaze = Offset(0f, 0.2f)
        )
        PierrotMood.INACTIF -> Look(Color(0xFFADB0AB), Color(0xFF7B7F79), 1f, 0.98f, 0.38f, -16f, gaze = Offset(0.65f, 0.1f))
        // Fier et confiant : roche polie, yeux plissés par le bas, regard droit
        PierrotMood.STREAK -> Look(Color(0xFFE4E8ED), Color(0xFF8D96A1), 0.97f, 1.06f, 0f, 0f, lowerLid = 0.34f)
    }
}

private fun DrawScope.drawPierrot(
    mood: PierrotMood,
    pupilL: Offset,
    pupilR: Offset,
    blink: Float,
    bounce: Float,
    t: Float,
    season: PierrotSeason?,
    drawZ: DrawScope.(String, Offset, Float, Float) -> Unit
) {
    val s = min(size.width, size.height)
    val look = lookFor(mood, t)
    val wave = sin(t * 2f * PI.toFloat())
    val bob = if (mood == PierrotMood.GROS_EXCES || mood == PierrotMood.INACTIF) 0f else wave * s * 0.012f

    // Rebond au toucher : écrasement / étirement
    val sx = look.sx * (1f + bounce * 0.12f)
    val sy = look.sy * (1f - bounce * 0.12f)

    val w = s * 0.82f * sx
    val h = s * 0.66f * sy
    val cx = s / 2f
    val bottom = s * 0.9f + bob * 0.3f
    val top = bottom - h
    val cy = top + h / 2f + bob
    val frame = PierrotFrame(s = s, cx = cx, headY = top + bob, cy = cy, w = w, h = h, t = t)

    // Tenue saisonnière : éléments derrière le corps (parasol, serviette, oreilles…)
    season?.let { drawSeasonBack(it, frame) }

    // Ombre au sol
    drawOval(
        color = Color.Black.copy(alpha = 0.16f),
        topLeft = Offset(cx - w * 0.42f, s * 0.89f),
        size = Size(w * 0.84f, s * 0.07f)
    )

    // Corps : roche à facettes (angles légèrement arrondis)
    val body = rockPath(cx, cy, w / 2f, h / 2f)
    drawPath(
        body,
        Brush.radialGradient(
            colors = listOf(look.light, look.dark),
            center = Offset(cx - w * 0.22f, cy - h * 0.28f),
            radius = w * 0.95f
        )
    )

    clipPath(body) {
        // Facettes : un plan éclairé en haut à gauche, un plan dans l'ombre en bas à droite
        val lit = Path().apply {
            moveTo(cx - w * 0.5f, cy - h * 0.05f)
            lineTo(cx - w * 0.18f, cy - h * 0.55f)
            lineTo(cx + w * 0.12f, cy - h * 0.6f)
            lineTo(cx - w * 0.08f, cy - h * 0.12f)
            close()
        }
        drawPath(lit, Color.White.copy(alpha = 0.10f))
        val shade = Path().apply {
            moveTo(cx + w * 0.55f, cy - h * 0.1f)
            lineTo(cx + w * 0.18f, cy + h * 0.2f)
            lineTo(cx + w * 0.05f, cy + h * 0.6f)
            lineTo(cx + w * 0.6f, cy + h * 0.6f)
            close()
        }
        drawPath(shade, Color.Black.copy(alpha = 0.12f))
        // Arêtes discrètes entre les facettes
        val edge = look.dark.copy(alpha = 0.28f)
        drawLine(edge, Offset(cx - w * 0.08f, cy - h * 0.12f), Offset(cx + w * 0.18f, cy + h * 0.2f), s * 0.006f, cap = StrokeCap.Round)
        drawLine(edge, Offset(cx + w * 0.18f, cy + h * 0.2f), Offset(cx + w * 0.55f, cy - h * 0.1f), s * 0.006f, cap = StrokeCap.Round)

        // Grain de la pierre : mouchetures et petits éclats
        val speckles = listOf(
            Offset(-0.28f, 0.22f), Offset(0.3f, 0.3f), Offset(0.12f, 0.38f), Offset(-0.05f, -0.32f),
            Offset(0.36f, -0.08f), Offset(-0.38f, -0.02f), Offset(-0.15f, 0.4f), Offset(0.22f, -0.36f)
        )
        speckles.forEachIndexed { i, p ->
            drawCircle(
                color = (if (i % 3 == 0) Color.White.copy(alpha = 0.22f) else look.dark.copy(alpha = 0.32f)),
                radius = s * (0.009f + (i % 3) * 0.004f),
                center = Offset(cx + p.x * w, cy + p.y * h)
            )
        }
        drawLine(look.dark.copy(alpha = 0.35f), Offset(cx - w * 0.36f, cy + h * 0.3f), Offset(cx - w * 0.3f, cy + h * 0.36f), s * 0.008f, cap = StrokeCap.Round)
        drawLine(look.dark.copy(alpha = 0.35f), Offset(cx + w * 0.3f, cy + h * 0.06f), Offset(cx + w * 0.36f, cy + h * 0.1f), s * 0.008f, cap = StrokeCap.Round)

        when (mood) {
            PierrotMood.FAIM -> {
                // Fissures de fatigue bien marquées (ombre + lèvre claire)
                val p = Path().apply {
                    moveTo(cx + w * 0.2f, cy - h * 0.5f)
                    lineTo(cx + w * 0.1f, cy - h * 0.3f)
                    lineTo(cx + w * 0.22f, cy - h * 0.16f)
                    lineTo(cx + w * 0.12f, cy + h * 0.02f)
                    lineTo(cx + w * 0.2f, cy + h * 0.15f)
                    moveTo(cx + w * 0.1f, cy - h * 0.3f)
                    lineTo(cx + w * 0.0f, cy - h * 0.38f)
                    moveTo(cx - w * 0.42f, cy + h * 0.1f)
                    lineTo(cx - w * 0.28f, cy + h * 0.18f)
                    lineTo(cx - w * 0.32f, cy + h * 0.32f)
                    lineTo(cx - w * 0.2f, cy + h * 0.42f)
                }
                drawPath(p, Color.White.copy(alpha = 0.25f), style = Stroke(s * 0.022f, cap = StrokeCap.Round))
                drawPath(p, Color(0xFF34373B), style = Stroke(s * 0.016f, cap = StrokeCap.Round))
            }
            PierrotMood.GROS_EXCES -> {
                // Colère : fissures de magma orange-rouge qui pulsent (sans reflets jaunes)
                val glow = (wave + 1f) / 2f
                // Fissures sur le front, les côtés et le bas : jamais sur les yeux
                val lava = Path().apply {
                    moveTo(cx - w * 0.04f, cy - h * 0.62f)
                    lineTo(cx + w * 0.03f, cy - h * 0.45f)
                    lineTo(cx - w * 0.03f, cy - h * 0.33f)
                    moveTo(cx - w * 0.5f, cy + h * 0.02f)
                    lineTo(cx - w * 0.36f, cy + h * 0.14f)
                    lineTo(cx - w * 0.4f, cy + h * 0.28f)
                    lineTo(cx - w * 0.26f, cy + h * 0.44f)
                    moveTo(cx + w * 0.52f, cy + h * 0.05f)
                    lineTo(cx + w * 0.38f, cy + h * 0.22f)
                    lineTo(cx + w * 0.44f, cy + h * 0.4f)
                    moveTo(cx + w * 0.38f, cy + h * 0.22f)
                    lineTo(cx + w * 0.24f, cy + h * 0.3f)
                }
                drawPath(lava, Color(0xFF2A2020), style = Stroke(s * 0.036f, cap = StrokeCap.Round))
                drawPath(lava, Color(0xFFFF5A2C).copy(alpha = 0.7f + glow * 0.3f), style = Stroke(s * 0.018f, cap = StrokeCap.Round))
            }
            PierrotMood.INACTIF -> {
                // Mousse sur le dessus
                val moss = listOf(Color(0xFF6E9F4E), Color(0xFF86B85A), Color(0xFF5E8C43))
                listOf(
                    Offset(-0.22f, -0.47f) to 0.07f, Offset(-0.08f, -0.52f) to 0.09f,
                    Offset(0.08f, -0.5f) to 0.08f, Offset(0.22f, -0.44f) to 0.065f,
                    Offset(-0.34f, -0.36f) to 0.055f, Offset(0.32f, -0.33f) to 0.05f
                ).forEachIndexed { i, (p, r) ->
                    drawCircle(moss[i % moss.size], radius = s * r, center = Offset(cx + p.x * w, cy + p.y * h))
                }
            }
            else -> Unit
        }

        // Reflet (plus brillant quand il est fier)
        val shine = when (mood) {
            PierrotMood.OBJECTIF -> 0.6f
            PierrotMood.STREAK -> 0.75f
            PierrotMood.FAIM, PierrotMood.INACTIF, PierrotMood.GROS_EXCES -> 0.12f
            else -> 0.32f
        }
        drawOval(
            color = Color.White.copy(alpha = shine),
            topLeft = Offset(cx - w * 0.34f, top + h * 0.1f + bob),
            size = Size(w * 0.24f, h * 0.13f)
        )
        if (mood == PierrotMood.STREAK) {
            // Lustre de pierre polie
            drawOval(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(cx + w * 0.12f, top + h * 0.16f + bob),
                size = Size(w * 0.12f, h * 0.07f)
            )
        }
    }

    // ---- Yeux globuleux
    val eyeY = top + h * 0.42f + bob
    val r = w * 0.15f
    val lidColor = lerp(look.light, look.dark, 0.35f)
    drawGooglyEye(Offset(cx - w * 0.17f, eyeY), r, pupilL, look, blink, mirrored = false, bodyColor = lidColor)
    drawGooglyEye(Offset(cx + w * 0.18f, eyeY - r * 0.04f), r * 1.1f, pupilR, look, blink, mirrored = true, bodyColor = lidColor)

    // ---- Accessoires
    when (mood) {
        PierrotMood.SOMMEIL -> {
            listOf(0f, 0.33f, 0.66f).forEachIndexed { i, offset ->
                val p = (t + offset) % 1f
                drawZ(
                    if (i == 1) "Z" else "z",
                    Offset(cx + w * 0.32f + p * s * 0.12f, top - s * 0.02f - p * s * 0.22f),
                    (1f - p).coerceIn(0f, 1f),
                    (10f + i * 3f) * (s / 260f) * 2.2f
                )
            }
        }
        PierrotMood.OBJECTIF -> {
            if (season?.coversHead != true) drawFlame(Offset(cx, top - s * 0.01f + bob), s * 0.12f, t)
            drawSparkles(cx, cy, w, h, s, t, Color(0xFFFFE08A))
        }
        PierrotMood.STREAK -> drawSparkles(cx, cy, w, h, s, t, Color(0xFFFFF3C4))
        PierrotMood.LEGER_EXCES -> {
            // 😅 : grosse goutte sur le front, qui glisse doucement
            val slide = (t * 0.6f) % 1f
            drawSweat(Offset(cx + w * 0.36f, top + h * 0.06f + slide * h * 0.12f), s * 0.075f, alpha = 1f - slide * 0.4f)
        }
        PierrotMood.GROS_EXCES -> {
            // Vapeur de colère
            for (i in 0..2) {
                val x = cx + (i - 1) * w * 0.25f
                val path = Path()
                val y0 = top - s * 0.04f
                path.moveTo(x, y0)
                for (k in 1..6) {
                    val yy = y0 - k * s * 0.025f
                    val xx = x + sin((k + t * 6f + i) * 1.4f) * s * 0.02f
                    path.lineTo(xx, yy)
                }
                drawPath(path, Color(0xFFE2683C).copy(alpha = 0.6f), style = Stroke(s * 0.012f, cap = StrokeCap.Round))
            }
        }
        PierrotMood.INACTIF -> {
            // Poussière qui flotte
            for (i in 0..5) {
                val p = (t + i / 6f) % 1f
                val x = cx + (i - 2.5f) * w * 0.18f + sin((p + i) * 6f) * s * 0.02f
                val y = top + h * 0.1f - p * s * 0.18f
                drawCircle(Color(0xFFBFBBAE).copy(alpha = (1f - p) * 0.8f), radius = s * 0.008f, center = Offset(x, y))
            }
        }
        else -> Unit
    }

    // Tenue saisonnière : chapeau, fleurs, feuilles… par-dessus le reste
    season?.let { drawSeasonFront(it, frame) }
}

/**
 * Contour de roche : polygone irrégulier à 9 sommets dont les angles sont légèrement arrondis
 * (plus naturel qu'un galet lisse, mais toujours simple). Base aplatie : il est posé.
 */
private fun rockPath(cx: Float, cy: Float, rx: Float, ry: Float): Path {
    // (angle en degrés depuis 3 h, facteur de rayon)
    val vertices = listOf(
        -100f to 1.0f, -58f to 0.97f, -18f to 1.05f, 22f to 0.98f, 68f to 0.96f,
        112f to 0.97f, 152f to 1.03f, 196f to 0.96f, 236f to 1.04f
    ).map { (deg, f) ->
        val a = Math.toRadians(deg.toDouble())
        val flatten = if (sin(a) > 0.5) 0.9f else 1f
        Offset(cx + cos(a).toFloat() * rx * f, cy + sin(a).toFloat() * ry * f * flatten)
    }
    val n = vertices.size
    val rounding = 0.26f
    return Path().apply {
        for (i in 0 until n) {
            val prev = vertices[(i - 1 + n) % n]
            val v = vertices[i]
            val next = vertices[(i + 1) % n]
            val a = v + (prev - v) * rounding
            val b = v + (next - v) * rounding
            if (i == 0) moveTo(a.x, a.y) else lineTo(a.x, a.y)
            quadraticTo(v.x, v.y, b.x, b.y)
        }
        close()
    }
}

private fun DrawScope.drawGooglyEye(
    center: Offset,
    r: Float,
    pupil: Offset,
    look: Look,
    blink: Float,
    mirrored: Boolean,
    bodyColor: Color
) {
    val outline = Color(0xFF2B2F36)

    // Yeux fermés (sommeil) : simple trait courbé, paupière close
    if (look.closed) {
        drawArc(
            color = outline,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.8f, center.y - r * 0.75f),
            size = Size(r * 1.6f, r * 1.3f),
            style = Stroke(r * 0.16f, cap = StrokeCap.Round)
        )
        return
    }

    drawCircle(Color.White, radius = r, center = center)
    val eye = Path().apply { addOval(Rect(center, r)) }
    clipPath(eye) {
        // Pupille (googly) + regard propre à l'humeur
        val pr = r * 0.5f
        val maxOff = r - pr - r * 0.06f
        val p = (pupil + look.gaze * 0.6f).let { v -> val d = v.getDistance(); if (d > 1f) v / d else v }
        val pc = center + Offset(p.x * maxOff, p.y * maxOff)
        drawCircle(Color(0xFF15181D), radius = pr, center = pc)
        drawCircle(Color.White.copy(alpha = 0.85f), radius = pr * 0.28f, center = pc + Offset(-pr * 0.32f, -pr * 0.32f))

        // Paupière supérieure (inclinée selon l'humeur) ; le clignement la ferme entièrement
        val cover = (look.lid + (1f - look.lid) * blink).coerceIn(0f, 1f)
        if (cover > 0.01f) {
            val tilt = if (mirrored) -look.lidTilt else look.lidTilt
            withTransform({ rotate(tilt, center) }) {
                val lidBottom = center.y - r + 2f * r * cover
                drawRect(bodyColor, topLeft = Offset(center.x - r * 1.6f, center.y - r * 1.6f), size = Size(r * 3.2f, lidBottom - (center.y - r * 1.6f)))
                drawLine(outline.copy(alpha = 0.7f), Offset(center.x - r * 1.2f, lidBottom), Offset(center.x + r * 1.2f, lidBottom), strokeWidth = r * 0.12f)
            }
        }
        // Paupière inférieure (yeux rieurs / fiers, sans bouche)
        if (look.lowerLid > 0f && blink < 0.5f) {
            val lidTop = center.y + r - 2f * r * look.lowerLid
            drawOval(bodyColor, topLeft = Offset(center.x - r * 1.3f, lidTop), size = Size(r * 2.6f, r * 2f))
            drawArc(
                outline.copy(alpha = 0.6f), 200f, 140f, false,
                topLeft = Offset(center.x - r * 1.3f, lidTop), size = Size(r * 2.6f, r * 2f),
                style = Stroke(r * 0.1f)
            )
        }
    }
    drawCircle(outline, radius = r, center = center, style = Stroke(r * 0.1f))
}

private fun DrawScope.drawFlame(base: Offset, height: Float, t: Float) {
    val flicker = 1f + sin(t * 2f * PI.toFloat() * 3f) * 0.08f
    val hgt = height * flicker
    fun flame(hh: Float, ww: Float, color: Brush) {
        val p = Path().apply {
            moveTo(base.x, base.y - hh)
            cubicTo(base.x + ww * 0.9f, base.y - hh * 0.55f, base.x + ww * 0.7f, base.y, base.x, base.y)
            cubicTo(base.x - ww * 0.7f, base.y, base.x - ww * 0.9f, base.y - hh * 0.55f, base.x, base.y - hh)
            close()
        }
        drawPath(p, color)
    }
    flame(hgt, hgt * 0.55f, Brush.verticalGradient(listOf(Color(0xFFFF6B3D), Color(0xFFFFA24C)), startY = base.y - hgt, endY = base.y))
    flame(hgt * 0.6f, hgt * 0.32f, Brush.verticalGradient(listOf(Color(0xFFFFD166), Color(0xFFFFF1B8)), startY = base.y - hgt * 0.6f, endY = base.y))
}

private fun DrawScope.drawSparkles(cx: Float, cy: Float, w: Float, h: Float, s: Float, t: Float, color: Color) {
    val spots = listOf(Offset(-0.58f, -0.45f), Offset(0.6f, -0.55f), Offset(0.66f, 0.15f), Offset(-0.62f, 0.2f))
    spots.forEachIndexed { i, p ->
        val twinkle = ((sin((t + i * 0.25f) * 2f * PI.toFloat()) + 1f) / 2f)
        val size = s * 0.035f * (0.5f + twinkle * 0.7f)
        val c = Offset(cx + p.x * w, cy + p.y * h)
        val star = Path().apply {
            moveTo(c.x, c.y - size)
            quadraticTo(c.x, c.y, c.x + size, c.y)
            quadraticTo(c.x, c.y, c.x, c.y + size)
            quadraticTo(c.x, c.y, c.x - size, c.y)
            quadraticTo(c.x, c.y, c.x, c.y - size)
            close()
        }
        drawPath(star, color.copy(alpha = 0.4f + twinkle * 0.6f))
    }
}

private fun DrawScope.drawSweat(center: Offset, r: Float, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    val p = Path().apply {
        moveTo(center.x, center.y - r * 1.6f)
        cubicTo(center.x + r * 0.2f, center.y - r * 0.9f, center.x + r, center.y - r * 0.2f, center.x + r, center.y + r * 0.2f)
        cubicTo(center.x + r, center.y + r * 0.8f, center.x - r, center.y + r * 0.8f, center.x - r, center.y + r * 0.2f)
        cubicTo(center.x - r, center.y - r * 0.2f, center.x - r * 0.2f, center.y - r * 0.9f, center.x, center.y - r * 1.6f)
        close()
    }
    drawPath(p, Color(0xFF7DD3FC).copy(alpha = a))
    drawCircle(Color.White.copy(alpha = 0.8f * a), radius = r * 0.25f, center = center + Offset(-r * 0.35f, r * 0.05f))
}
