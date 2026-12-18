package com.kyizz.kcalyou.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateUtils {

    /** Format de stockage de MealEntity.dateJour : yyyy-MM-dd. */
    private val STORAGE_FORMAT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val FULL_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val SHORT_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

    fun toStorage(date: LocalDate): String = date.format(STORAGE_FORMAT)

    fun fromStorage(value: String): LocalDate = LocalDate.parse(value, STORAGE_FORMAT)

    /** Lundi de la semaine contenant [date]. */
    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Les 7 jours (lundi → dimanche) de la semaine contenant [date]. */
    fun weekDays(date: LocalDate): List<LocalDate> {
        val start = weekStart(date)
        return (0L until 7L).map { start.plusDays(it) }
    }

    /** Initiale française du jour : L, M, M, J, V, S, D. */
    fun dayLetter(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "L"
        DayOfWeek.TUESDAY -> "M"
        DayOfWeek.WEDNESDAY -> "M"
        DayOfWeek.THURSDAY -> "J"
        DayOfWeek.FRIDAY -> "V"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "D"
    }

    /** "Lundi", "Mardi"… */
    fun dayFullLabel(day: DayOfWeek): String =
        day.getDisplayName(java.time.format.TextStyle.FULL, Locale.FRENCH).replaceFirstChar { it.titlecase(Locale.FRENCH) }

    /** "lun.", "mar."… */
    fun dayShortLabel(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "lun."
        DayOfWeek.TUESDAY -> "mar."
        DayOfWeek.WEDNESDAY -> "mer."
        DayOfWeek.THURSDAY -> "jeu."
        DayOfWeek.FRIDAY -> "ven."
        DayOfWeek.SATURDAY -> "sam."
        DayOfWeek.SUNDAY -> "dim."
    }

    /** "Mercredi 19 novembre". */
    fun fullLabel(date: LocalDate): String =
        date.format(FULL_FORMAT).replaceFirstChar { it.titlecase(Locale.FRENCH) }

    /** Mois abrégé : "nov.". */
    fun shortMonth(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("MMM", Locale.FRENCH))

    /** "Aujourd'hui", "Hier" ou la date complète. */
    fun relativeLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Aujourd'hui"
        today.minusDays(1) -> "Hier"
        else -> fullLabel(date)
    }

    /** "17 nov. – 23 nov." pour l'en-tête de la semaine. */
    fun weekRangeLabel(date: LocalDate): String {
        val start = weekStart(date)
        return "${start.format(SHORT_FORMAT)} – ${start.plusDays(6).format(SHORT_FORMAT)}"
    }
}
