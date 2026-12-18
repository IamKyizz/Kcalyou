package com.kyizz.kcalyou.util

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/*
 * Formatage des nombres sans String.format (indisponible en Kotlin multiplateforme).
 */

/** "7" → "07". */
fun pad2(value: Int): String = value.toString().padStart(2, '0')

/**
 * Nombre décimal arrondi à [decimals] chiffres (arrondi au plus proche, comme "%.1f").
 * [comma] = true : virgule décimale française.
 */
fun Double.formatDecimals(decimals: Int, comma: Boolean = false): String {
    val factor = 10.0.pow(decimals)
    val scaled = (abs(this) * factor).roundToLong()
    val negative = this < 0 && scaled != 0L
    val intPart = scaled / factor.toLong()
    val sep = if (comma) "," else "."
    val text = if (decimals == 0) {
        intPart.toString()
    } else {
        val frac = (scaled % factor.toLong()).toString().padStart(decimals, '0')
        "$intPart$sep$frac"
    }
    return if (negative) "-$text" else text
}

/** Séparateur de milliers français (espace fine insécable, comme Locale.FRENCH) : 12 345. */
fun Int.formatThousands(): String {
    val digits = abs(this.toLong()).toString()
    val grouped = digits.reversed().chunked(3).joinToString("\u202F").reversed()
    return if (this < 0) "-$grouped" else grouped
}

/** Degrés → radians (équivalent de Math.toRadians). */
fun toRadians(degrees: Double): Double = degrees * kotlin.math.PI / 180.0
