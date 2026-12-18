package com.kyizz.kcalyou.util

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

object DateUtils {

    private val MONTHS_FULL = listOf(
        "janvier", "février", "mars", "avril", "mai", "juin",
        "juillet", "août", "septembre", "octobre", "novembre", "décembre"
    )

    /** Abréviations françaises (identiques à java.time / Locale.FRENCH). */
    private val MONTHS_SHORT = listOf(
        "janv.", "févr.", "mars", "avr.", "mai", "juin",
        "juil.", "août", "sept.", "oct.", "nov.", "déc."
    )

    private val DAYS_FULL = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

    /** Format de stockage de MealEntity.dateJour : yyyy-MM-dd. */
    fun toStorage(date: LocalDate): String = date.toString()

    fun fromStorage(value: String): LocalDate = LocalDate.parse(value)

    /** Lundi de la semaine contenant [date]. */
    fun weekStart(date: LocalDate): LocalDate = date.minusDays(date.dayOfWeek.number - 1)

    /** Les 7 jours (lundi → dimanche) de la semaine contenant [date]. */
    fun weekDays(date: LocalDate): List<LocalDate> {
        val start = weekStart(date)
        return (0 until 7).map { start.plusDays(it) }
    }

    /** Initiale française du jour : L, M, M, J, V, S, D. */
    fun dayLetter(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "L"
        DayOfWeek.TUESDAY -> "M"
        DayOfWeek.WEDNESDAY -> "M"
        DayOfWeek.THURSDAY -> "J"
        DayOfWeek.FRIDAY -> "V"
        DayOfWeek.SATURDAY -> "S"
        else -> "D"
    }

    /** "Lundi", "Mardi"… */
    fun dayFullLabel(day: DayOfWeek): String =
        DAYS_FULL[day.number - 1].replaceFirstChar { it.uppercaseChar() }

    /** "lun.", "mar."… */
    fun dayShortLabel(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "lun."
        DayOfWeek.TUESDAY -> "mar."
        DayOfWeek.WEDNESDAY -> "mer."
        DayOfWeek.THURSDAY -> "jeu."
        DayOfWeek.FRIDAY -> "ven."
        DayOfWeek.SATURDAY -> "sam."
        else -> "dim."
    }

    /** "Mercredi 19 novembre". */
    fun fullLabel(date: LocalDate): String =
        "${DAYS_FULL[date.dayOfWeek.number - 1]} ${date.dayOfMonth} ${MONTHS_FULL[date.monthNumber - 1]}"
            .replaceFirstChar { it.uppercaseChar() }

    /** Mois abrégé : "nov.". */
    fun shortMonth(date: LocalDate): String = MONTHS_SHORT[date.monthNumber - 1]

    /** "19 nov." */
    fun shortDate(date: LocalDate): String = "${date.dayOfMonth} ${shortMonth(date)}"

    /** "19 novembre 2025" */
    fun longDate(date: LocalDate): String = "${date.dayOfMonth} ${MONTHS_FULL[date.monthNumber - 1]} ${date.year}"

    /** "08:05" */
    fun timeLabel(time: LocalTime): String = "${pad2(time.hour)}:${pad2(time.minute)}"

    /** "Aujourd'hui", "Hier" ou la date complète. */
    fun relativeLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Aujourd'hui"
        today.minusDays(1) -> "Hier"
        else -> fullLabel(date)
    }

    /** "17 nov. – 23 nov." pour l'en-tête de la semaine. */
    fun weekRangeLabel(date: LocalDate): String {
        val start = weekStart(date)
        return "${shortDate(start)} – ${shortDate(start.plusDays(6))}"
    }
}
