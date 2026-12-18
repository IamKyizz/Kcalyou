package com.kyizz.kcalyou.ui.mascot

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
import com.kyizz.kcalyou.util.isAfter
import com.kyizz.kcalyou.util.isBefore
import com.kyizz.kcalyou.util.minusDays
import com.kyizz.kcalyou.util.plusDays
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tenues saisonnières de Pierrot, choisies d'après la date du jour (calendrier français,
 * hémisphère nord). Les fêtes d'un seul jour passent avant les périodes plus longues.
 */
enum class PierrotSeason(val label: String, val greeting: String) {
    NOUVEL_AN("Nouvel an", "Bonne année ! 🎉 Nouvelle année, mêmes bonnes habitudes."),
    CHANDELEUR("Chandeleur", "C'est la Chandeleur ! 🥞 Une crêpe, ça se note aussi."),
    SAINT_VALENTIN("Saint-Valentin", "Joyeuse Saint-Valentin ! 💗 Prends soin de toi aussi."),
    POISSON_AVRIL("Poisson d'avril", "Pourquoi tu rigoles ? J'ai quelque chose dans le dos ? 🐟"),
    FETE_MUSIQUE("Fête de la musique", "C'est la fête de la musique ! 🎶 Je roule en rythme."),
    PAQUES("Pâques", "Joyeuses Pâques ! 🐰 Attention aux œufs en chocolat…"),
    HALLOWEEN("Halloween", "Hou hou… 🎃 Bonbons comptés, sorts évités !"),
    NOEL("Noël", "Ho ho ho ! 🎅 Décembre est là, on profite sans oublier de noter."),
    PRINTEMPS("Printemps", "Le printemps est là ! 🌸 Je suis tout fleuri."),
    AUTOMNE("Automne", "L'automne arrive 🍂 Les feuilles tombent, pas la motivation !"),
    ETE("Été", "C'est l'été ! ☀️ Pense à bien t'hydrater.");

    /** La tenue occupe le dessus de la tête (la flamme de l'objectif est alors masquée). */
    val coversHead: Boolean
        get() = this in setOf(NOUVEL_AN, CHANDELEUR, PAQUES, HALLOWEEN, NOEL, PRINTEMPS, AUTOMNE)

    companion object {
        fun forDate(date: LocalDate): PierrotSeason? {
            // Mois et jour codés MMJJ (ex. 1225 pour le 25 décembre), comparables entre eux.
            val md = date.monthNumber * 100 + date.dayOfMonth
            val easter = easterSunday(date.year)
            return when {
                md == 101 -> NOUVEL_AN
                md == 202 -> CHANDELEUR
                md == 214 -> SAINT_VALENTIN
                md == 401 -> POISSON_AVRIL
                md == 621 -> FETE_MUSIQUE
                // Du vendredi saint au lundi de Pâques
                !date.isBefore(easter.minusDays(2)) && !date.isAfter(easter.plusDays(1)) -> PAQUES
                date.month == Month.OCTOBER && date.dayOfMonth >= 25 -> HALLOWEEN
                date.month == Month.DECEMBER -> NOEL
                // Les premiers jours du printemps et de l'automne
                md in 320..403 -> PRINTEMPS
                md in 922..1006 -> AUTOMNE
                date.month == Month.JULY || date.month == Month.AUGUST -> ETE
                else -> null
            }
        }

        /** Dimanche de Pâques (algorithme grégorien de Meeus/Jones/Butcher). */
        fun easterSunday(year: Int): LocalDate {
            val a = year % 19
            val b = year / 100
            val c = year % 100
            val d = b / 4
            val e = b % 4
            val f = (b + 8) / 25
            val g = (b - f + 1) / 3
            val h = (19 * a + b - d - g + 15) % 30
            val i = c / 4
            val k = c % 4
            val l = (32 + 2 * e + 2 * i - h - k) % 7
            val m = (a + 11 * h + 22 * l) / 451
            val month = (h + l - 7 * m + 114) / 31
            val day = (h + l - 7 * m + 114) % 31 + 1
            return LocalDate(year, month, day)
        }
    }
}

/** Repères du corps de Pierrot transmis aux tenues (en pixels du canevas). */
internal class PierrotFrame(
    val s: Float,
    val cx: Float,
    /** Haut de la tête (rebond compris). */
    val headY: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
    val t: Float
)

private const val TAU = 2f * PI.toFloat()

/** Éléments dessinés derrière le corps (parasol, serviette, oreilles…). */
internal fun DrawScope.drawSeasonBack(season: PierrotSeason, f: PierrotFrame) = with(f) {
    when (season) {
        PierrotSeason.ETE -> {
            // Parasol planté derrière lui
            val poleBottom = Offset(cx + w * 0.44f, s * 0.92f)
            val canopy = Offset(cx + w * 0.3f, s * 0.2f)
            drawLine(Color(0xFFE9E3D5), poleBottom, canopy, s * 0.016f, cap = StrokeCap.Round)
            val r = s * 0.25f
            rotate(14f, canopy) {
                val colors = listOf(Color(0xFFFF6B6B), Color.White, Color(0xFFFF6B6B), Color.White, Color(0xFFFF6B6B), Color.White)
                val step = 180f / colors.size
                colors.forEachIndexed { i, c ->
                    drawArc(c, 180f + i * step, step, true, topLeft = Offset(canopy.x - r, canopy.y - r * 0.75f), size = Size(r * 2f, r * 1.5f))
                }
                drawArc(
                    Color(0xFFB23A3A).copy(alpha = 0.5f), 180f, 180f, false,
                    topLeft = Offset(canopy.x - r, canopy.y - r * 0.75f), size = Size(r * 2f, r * 1.5f),
                    style = Stroke(s * 0.006f)
                )
                drawCircle(Color(0xFFE9E3D5), radius = s * 0.016f, center = Offset(canopy.x, canopy.y - r * 0.75f))
            }
            // Serviette rayée posée au sol
            val towel = Path().apply {
                moveTo(cx - w * 0.6f, s * 0.97f)
                lineTo(cx - w * 0.46f, s * 0.85f)
                lineTo(cx + w * 0.62f, s * 0.85f)
                lineTo(cx + w * 0.5f, s * 0.97f)
                close()
            }
            drawPath(towel, Color(0xFF3FC1C9))
            clipPath(towel) {
                for (i in 0..6) {
                    val x = cx - w * 0.6f + i * w * 0.2f
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(x, s * 0.97f), Offset(x + w * 0.14f, s * 0.85f), s * 0.03f)
                }
            }
        }
        PierrotSeason.PAQUES -> {
            // Oreilles de lapin roses (la base est cachée par le corps)
            listOf(-1f, 1f).forEach { side ->
                val base = Offset(cx + side * w * 0.17f, headY + h * 0.08f)
                rotate(side * 14f, base) {
                    val ear = Rect(base.x - w * 0.075f, base.y - h * 0.42f, base.x + w * 0.075f, base.y + h * 0.05f)
                    drawOval(Color(0xFFF8D7E0), topLeft = ear.topLeft, size = ear.size)
                    drawOval(
                        Color(0xFFF48FB1),
                        topLeft = Offset(ear.left + ear.width * 0.28f, ear.top + ear.height * 0.12f),
                        size = Size(ear.width * 0.44f, ear.height * 0.7f)
                    )
                    drawOval(Color(0xFF6B5560).copy(alpha = 0.35f), topLeft = ear.topLeft, size = ear.size, style = Stroke(s * 0.006f))
                }
            }
        }
        else -> Unit
    }
}

/** Éléments dessinés devant le corps (chapeaux, fleurs, feuilles, œufs…). */
internal fun DrawScope.drawSeasonFront(season: PierrotSeason, f: PierrotFrame) = with(f) {
    when (season) {
        PierrotSeason.NOEL -> drawSantaHat(f)
        PierrotSeason.NOUVEL_AN -> drawPartyHat(f)
        PierrotSeason.HALLOWEEN -> drawWitchHat(f)
        PierrotSeason.PAQUES -> {
            drawEgg(Offset(cx - w * 0.5f, s * 0.9f), s * 0.08f, Color(0xFFFFD166), Color(0xFF6CC3A0), -10f)
            drawEgg(Offset(cx + w * 0.5f, s * 0.91f), s * 0.07f, Color(0xFF9AD0F5), Color(0xFFF48FB1), 12f)
            drawEgg(Offset(cx - w * 0.36f, s * 0.94f), s * 0.055f, Color(0xFFC7A6F2), Color(0xFFFFF1B8), 4f)
        }
        PierrotSeason.PRINTEMPS -> {
            // Couronne de fleurs
            val flowers = listOf(
                Triple(-0.3f, 0.1f, Color(0xFFF9A8D4)), Triple(-0.15f, 0.02f, Color.White),
                Triple(0f, 0f, Color(0xFFC4B5FD)), Triple(0.15f, 0.02f, Color(0xFFFDE68A)),
                Triple(0.3f, 0.1f, Color(0xFFF9A8D4))
            )
            flowers.forEach { (x, y, _) ->
                drawLeaf(Offset(cx + x * w + w * 0.05f, headY + y * h + h * 0.03f), s * 0.035f, 40f, Color(0xFF6DBE5A))
            }
            flowers.forEachIndexed { i, (x, y, c) ->
                drawFlower(Offset(cx + x * w, headY + y * h), s * (if (i % 2 == 0) 0.052f else 0.045f), c, t + i * 0.2f)
            }
        }
        PierrotSeason.AUTOMNE -> {
            // Feuilles mortes posées sur la tête + deux qui tombent
            drawLeaf(Offset(cx - w * 0.14f, headY + h * 0.02f), s * 0.07f, -30f, Color(0xFFE07A2E))
            drawLeaf(Offset(cx + w * 0.08f, headY - h * 0.02f), s * 0.075f, 20f, Color(0xFFC2412D))
            drawLeaf(Offset(cx + w * 0.26f, headY + h * 0.08f), s * 0.06f, 60f, Color(0xFFD9A441))
            for (i in 0..1) {
                val p = (t + i * 0.5f) % 1f
                val x = cx + (if (i == 0) -w * 0.5f else w * 0.5f) + sin(p * TAU * 1.5f) * s * 0.04f
                val y = s * 0.05f + p * s * 0.75f
                drawLeaf(Offset(x, y), s * 0.045f, p * 360f, if (i == 0) Color(0xFFD9A441) else Color(0xFF9C5B2E), alpha = 1f - p * 0.6f)
            }
        }
        PierrotSeason.CHANDELEUR -> {
            // Une crêpe posée sur la tête
            val c = Offset(cx + w * 0.02f, headY + h * 0.02f)
            val crepe = Path().apply {
                moveTo(c.x - w * 0.34f, c.y + h * 0.1f)
                cubicTo(c.x - w * 0.3f, c.y - h * 0.12f, c.x + w * 0.3f, c.y - h * 0.14f, c.x + w * 0.34f, c.y + h * 0.08f)
                cubicTo(c.x + w * 0.3f, c.y + h * 0.13f, c.x + w * 0.2f, c.y + h * 0.04f, c.x + w * 0.1f, c.y + h * 0.08f)
                cubicTo(c.x, c.y + h * 0.12f, c.x - w * 0.12f, c.y + h * 0.03f, c.x - w * 0.22f, c.y + h * 0.1f)
                cubicTo(c.x - w * 0.28f, c.y + h * 0.14f, c.x - w * 0.32f, c.y + h * 0.12f, c.x - w * 0.34f, c.y + h * 0.1f)
                close()
            }
            drawPath(crepe, Brush.verticalGradient(listOf(Color(0xFFF6D28B), Color(0xFFE2A957)), startY = c.y - h * 0.1f, endY = c.y + h * 0.12f))
            drawPath(crepe, Color(0xFFB9772F).copy(alpha = 0.5f), style = Stroke(s * 0.006f))
            listOf(Offset(-0.16f, 0f), Offset(0.06f, -0.04f), Offset(0.2f, 0.02f), Offset(-0.04f, 0.04f)).forEach { p ->
                drawCircle(Color(0xFFB9772F).copy(alpha = 0.55f), radius = s * 0.01f, center = Offset(c.x + p.x * w, c.y + p.y * h))
            }
        }
        PierrotSeason.SAINT_VALENTIN -> {
            for (i in 0..3) {
                val p = (t + i * 0.25f) % 1f
                val x = cx + (i - 1.5f) * w * 0.38f + sin((p + i) * TAU) * s * 0.02f
                val y = headY + h * 0.3f - p * s * 0.3f
                drawHeart(Offset(x, y), s * (0.035f + (i % 2) * 0.012f), Color(0xFFFF5C8A).copy(alpha = (1f - p).coerceIn(0f, 1f)))
            }
        }
        PierrotSeason.POISSON_AVRIL -> {
            // Poisson en papier scotché sur le flanc
            val c = Offset(cx + w * 0.3f, cy + h * 0.2f)
            rotate(-18f, c) {
                val fish = Path().apply {
                    moveTo(c.x - w * 0.14f, c.y)
                    quadraticTo(c.x, c.y - h * 0.13f, c.x + w * 0.1f, c.y)
                    quadraticTo(c.x, c.y + h * 0.13f, c.x - w * 0.14f, c.y)
                    moveTo(c.x + w * 0.08f, c.y)
                    lineTo(c.x + w * 0.17f, c.y - h * 0.08f)
                    lineTo(c.x + w * 0.17f, c.y + h * 0.08f)
                    close()
                }
                drawPath(fish, Color(0xFF7CC4F5))
                drawPath(fish, Color(0xFF2B6A99).copy(alpha = 0.6f), style = Stroke(s * 0.006f))
                drawCircle(Color(0xFF15181D), radius = s * 0.009f, center = Offset(c.x - w * 0.08f, c.y - h * 0.02f))
                drawRect(Color(0xFFFFF7D6).copy(alpha = 0.8f), topLeft = Offset(c.x - w * 0.02f, c.y - h * 0.1f), size = Size(w * 0.05f, h * 0.2f))
            }
        }
        PierrotSeason.FETE_MUSIQUE -> {
            for (i in 0..2) {
                val p = (t + i / 3f) % 1f
                val x = cx + (i - 1f) * w * 0.45f + sin((p + i) * TAU) * s * 0.03f
                val y = headY + h * 0.2f - p * s * 0.25f
                drawNote(Offset(x, y), s * 0.03f, listOf(Color(0xFFA78BFA), Color(0xFF60A5FA), Color(0xFFF472B6))[i].copy(alpha = (1f - p).coerceIn(0f, 1f)), double = i == 1)
            }
        }
        PierrotSeason.ETE -> {
            // Reflets de soleil qui scintillent
            for (i in 0..2) {
                val tw = (sin((t + i / 3f) * TAU) + 1f) / 2f
                drawCircle(Color(0xFFFFE08A).copy(alpha = 0.3f + tw * 0.5f), radius = s * (0.008f + tw * 0.008f), center = Offset(cx - w * 0.45f + i * w * 0.12f, s * 0.12f + i * s * 0.05f))
            }
        }
    }
}

private fun DrawScope.drawSantaHat(f: PierrotFrame) = with(f) {
    val y = headY
    val hat = Path().apply {
        moveTo(cx - w * 0.33f, y + h * 0.06f)
        cubicTo(cx - w * 0.26f, y - h * 0.22f, cx + w * 0.02f, y - h * 0.36f, cx + w * 0.38f, y - h * 0.2f)
        lineTo(cx + w * 0.46f, y - h * 0.06f)
        cubicTo(cx + w * 0.32f, y - h * 0.14f, cx + w * 0.28f, y - h * 0.04f, cx + w * 0.31f, y + h * 0.06f)
        close()
    }
    drawPath(hat, Brush.linearGradient(listOf(Color(0xFFE53935), Color(0xFFA51C1C)), start = Offset(cx - w * 0.3f, y - h * 0.3f), end = Offset(cx + w * 0.3f, y + h * 0.06f)))
    drawPath(
        Path().apply {
            moveTo(cx - w * 0.2f, y - h * 0.08f)
            cubicTo(cx - w * 0.12f, y - h * 0.2f, cx + w * 0.02f, y - h * 0.26f, cx + w * 0.16f, y - h * 0.24f)
        },
        Color.White.copy(alpha = 0.18f), style = Stroke(s * 0.02f, cap = StrokeCap.Round)
    )
    // Bordure en fourrure
    drawRoundRect(
        Color(0xFFF7F7F7),
        topLeft = Offset(cx - w * 0.37f, y - h * 0.03f),
        size = Size(w * 0.73f, h * 0.15f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.075f)
    )
    for (i in 0..5) {
        drawCircle(Color(0xFFDADDE2), radius = s * 0.008f, center = Offset(cx - w * 0.3f + i * w * 0.12f, y + h * 0.05f + (i % 2) * h * 0.02f))
    }
    // Pompon
    drawCircle(Color(0xFFF7F7F7), radius = s * 0.048f, center = Offset(cx + w * 0.46f, y - h * 0.05f))
    drawCircle(Color(0xFFDADDE2), radius = s * 0.048f, center = Offset(cx + w * 0.46f, y - h * 0.05f), style = Stroke(s * 0.005f))
}

private fun DrawScope.drawPartyHat(f: PierrotFrame) = with(f) {
    val base = Offset(cx + w * 0.04f, headY + h * 0.05f)
    rotate(-12f, base) {
        val cone = Path().apply {
            moveTo(base.x - w * 0.17f, base.y)
            lineTo(base.x, base.y - h * 0.36f)
            lineTo(base.x + w * 0.17f, base.y)
            close()
        }
        drawPath(cone, Color(0xFF8B5CF6))
        clipPath(cone) {
            val stripes = listOf(Color(0xFFFFD166), Color(0xFFFF6B9A))
            for (i in 0..5) {
                val yy = base.y - i * h * 0.075f
                drawLine(stripes[i % 2], Offset(base.x - w * 0.3f, yy + h * 0.06f), Offset(base.x + w * 0.3f, yy - h * 0.06f), s * 0.022f)
            }
        }
        drawCircle(Color(0xFFFFD166), radius = s * 0.032f, center = Offset(base.x, base.y - h * 0.37f))
        drawLine(Color(0xFFFF6B9A), Offset(base.x - w * 0.18f, base.y), Offset(base.x + w * 0.18f, base.y), s * 0.016f, cap = StrokeCap.Round)
    }
    // Confettis
    val confetti = listOf(Color(0xFFFFD166), Color(0xFF60A5FA), Color(0xFFFF6B9A), Color(0xFF34D399))
    for (i in 0..7) {
        val p = (t + i / 8f) % 1f
        val x = cx + (i - 3.5f) * w * 0.15f + sin((p * 2f + i) * TAU) * s * 0.02f
        val y = s * 0.02f + p * s * 0.5f
        rotate(p * 540f + i * 40f, Offset(x, y)) {
            drawRect(confetti[i % confetti.size].copy(alpha = (1f - p).coerceIn(0f, 1f)), topLeft = Offset(x - s * 0.01f, y - s * 0.005f), size = Size(s * 0.02f, s * 0.01f))
        }
    }
}

private fun DrawScope.drawWitchHat(f: PierrotFrame) = with(f) {
    val y = headY + h * 0.04f
    // Bord du chapeau
    drawOval(Color(0xFF3B2A4F), topLeft = Offset(cx - w * 0.42f, y - h * 0.07f), size = Size(w * 0.84f, h * 0.15f))
    val cone = Path().apply {
        moveTo(cx - w * 0.22f, y)
        cubicTo(cx - w * 0.16f, y - h * 0.2f, cx - w * 0.02f, y - h * 0.3f, cx + w * 0.2f, y - h * 0.34f)
        cubicTo(cx + w * 0.08f, y - h * 0.24f, cx + w * 0.16f, y - h * 0.1f, cx + w * 0.22f, y)
        close()
    }
    drawPath(cone, Brush.verticalGradient(listOf(Color(0xFF5B3F7A), Color(0xFF3B2A4F)), startY = y - h * 0.34f, endY = y))
    drawRect(Color(0xFFFF8A3D), topLeft = Offset(cx - w * 0.21f, y - h * 0.08f), size = Size(w * 0.42f, h * 0.06f))
    drawRect(Color(0xFFFFD166), topLeft = Offset(cx - w * 0.03f, y - h * 0.09f), size = Size(w * 0.06f, h * 0.08f), style = Stroke(s * 0.006f))
    // Petite citrouille à ses pieds
    val p = Offset(cx + w * 0.5f, s * 0.89f)
    val pr = s * 0.05f
    drawOval(Color(0xFFF08A24), topLeft = Offset(p.x - pr * 1.25f, p.y - pr), size = Size(pr * 2.5f, pr * 2f))
    drawOval(Color(0xFFD9701A), topLeft = Offset(p.x - pr * 0.5f, p.y - pr), size = Size(pr, pr * 2f))
    drawLine(Color(0xFF5E8C43), Offset(p.x, p.y - pr), Offset(p.x + pr * 0.2f, p.y - pr * 1.4f), s * 0.012f, cap = StrokeCap.Round)
}

private fun DrawScope.drawEgg(center: Offset, r: Float, color: Color, stripe: Color, tilt: Float) {
    rotate(tilt, center) {
        val egg = Path().apply { addOval(Rect(center.x - r * 0.8f, center.y - r * 1.05f, center.x + r * 0.8f, center.y + r)) }
        drawPath(egg, color)
        clipPath(egg) {
            val zig = Path().apply {
                moveTo(center.x - r, center.y)
                var x = center.x - r
                var up = true
                while (x < center.x + r) {
                    x += r * 0.3f
                    lineTo(x, center.y + if (up) -r * 0.2f else r * 0.05f)
                    up = !up
                }
            }
            drawPath(zig, stripe, style = Stroke(r * 0.22f))
            drawCircle(stripe, radius = r * 0.12f, center = center + Offset(-r * 0.3f, -r * 0.55f))
            drawCircle(stripe, radius = r * 0.12f, center = center + Offset(r * 0.25f, -r * 0.6f))
            drawCircle(stripe, radius = r * 0.12f, center = center + Offset(0f, r * 0.55f))
        }
        drawOval(Color.White.copy(alpha = 0.45f), topLeft = center + Offset(-r * 0.5f, -r * 0.8f), size = Size(r * 0.3f, r * 0.45f))
    }
}

private fun DrawScope.drawFlower(center: Offset, r: Float, color: Color, t: Float) {
    val spin = sin(t * TAU) * 8f
    rotate(spin, center) {
        for (i in 0 until 5) {
            val a = i * TAU / 5f - PI.toFloat() / 2f
            drawCircle(color, radius = r * 0.5f, center = center + Offset(cos(a) * r * 0.55f, sin(a) * r * 0.55f))
        }
    }
    drawCircle(Color(0xFFF59E0B), radius = r * 0.36f, center = center)
    drawCircle(Color.White.copy(alpha = 0.5f), radius = r * 0.12f, center = center + Offset(-r * 0.1f, -r * 0.1f))
}

private fun DrawScope.drawLeaf(center: Offset, r: Float, angle: Float, color: Color, alpha: Float = 1f) {
    rotate(angle, center) {
        val leaf = Path().apply {
            moveTo(center.x - r, center.y)
            quadraticTo(center.x, center.y - r * 0.75f, center.x + r, center.y)
            quadraticTo(center.x, center.y + r * 0.75f, center.x - r, center.y)
            close()
        }
        drawPath(leaf, color.copy(alpha = alpha))
        drawLine(Color.Black.copy(alpha = 0.22f * alpha), Offset(center.x - r * 1.2f, center.y), Offset(center.x + r * 0.8f, center.y), r * 0.12f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawHeart(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y + r)
        cubicTo(center.x - r * 1.6f, center.y - r * 0.2f, center.x - r * 0.6f, center.y - r * 1.4f, center.x, center.y - r * 0.4f)
        cubicTo(center.x + r * 0.6f, center.y - r * 1.4f, center.x + r * 1.6f, center.y - r * 0.2f, center.x, center.y + r)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawNote(pos: Offset, r: Float, color: Color, double: Boolean) {
    val stroke = r * 0.3f
    drawOval(color, topLeft = Offset(pos.x - r, pos.y - r * 0.7f), size = Size(r * 1.6f, r * 1.3f))
    drawLine(color, Offset(pos.x + r * 0.5f, pos.y), Offset(pos.x + r * 0.5f, pos.y - r * 3f), stroke)
    if (double) {
        drawOval(color, topLeft = Offset(pos.x + r * 1.6f, pos.y - r * 1.2f), size = Size(r * 1.6f, r * 1.3f))
        drawLine(color, Offset(pos.x + r * 3.1f, pos.y - r * 0.5f), Offset(pos.x + r * 3.1f, pos.y - r * 3.5f), stroke)
        drawLine(color, Offset(pos.x + r * 0.5f, pos.y - r * 3f), Offset(pos.x + r * 3.1f, pos.y - r * 3.5f), stroke * 1.4f)
    } else {
        drawLine(color, Offset(pos.x + r * 0.5f, pos.y - r * 3f), Offset(pos.x + r * 1.5f, pos.y - r * 2f), stroke, cap = StrokeCap.Round)
    }
}
