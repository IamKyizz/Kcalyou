@file:OptIn(ExperimentalTime::class)

package com.kyizz.kcalyou.util

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/*
 * Petits raccourcis au-dessus de kotlinx-datetime (multiplateforme), avec les mêmes noms que
 * java.time pour garder le code lisible : LocalDate.now(), plusDays(), isAfter()…
 */

private val zone: TimeZone get() = TimeZone.currentSystemDefault()

/** Équivalent de System.currentTimeMillis(). */
fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

fun LocalDate.Companion.now(): LocalDate = Clock.System.todayIn(zone)
fun LocalDateTime.Companion.now(): LocalDateTime = Clock.System.now().toLocalDateTime(zone)

fun LocalDate.plusDays(days: Long): LocalDate = plus(days.toInt(), DateTimeUnit.DAY)
fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)
fun LocalDate.minusDays(days: Long): LocalDate = minus(days.toInt(), DateTimeUnit.DAY)
fun LocalDate.minusDays(days: Int): LocalDate = minus(days, DateTimeUnit.DAY)
fun LocalDate.plusWeeks(weeks: Int): LocalDate = plus(weeks, DateTimeUnit.WEEK)
fun LocalDate.minusWeeks(weeks: Int): LocalDate = minus(weeks, DateTimeUnit.WEEK)

fun LocalDate.isAfter(other: LocalDate): Boolean = this > other
fun LocalDate.isBefore(other: LocalDate): Boolean = this < other
fun LocalDateTime.isAfter(other: LocalDateTime): Boolean = this > other

fun LocalDate.atTime(time: LocalTime): LocalDateTime = LocalDateTime(this, time)
fun LocalDate.atTime(hour: Int, minute: Int): LocalDateTime = LocalDateTime(this, LocalTime(hour, minute))
fun LocalDateTime.toLocalDate(): LocalDate = date
fun LocalDateTime.toLocalTime(): LocalTime = time

/** Instant (ms) correspondant à cette date/heure dans le fuseau du téléphone. */
fun LocalDateTime.toEpochMillis(): Long = toInstant(zone).toEpochMilliseconds()

fun LocalDateTime.plusSeconds(seconds: Long): LocalDateTime =
    (toInstant(zone).toEpochMilliseconds() + seconds * 1000).let { epochToLocalDateTime(it) }

fun epochToLocalDateTime(millis: Long): LocalDateTime =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone)

/** Nombre de jours de [from] à [to] (négatif si [to] est avant). */
fun daysBetween(from: LocalDate, to: LocalDate): Long = (to.toEpochDays() - from.toEpochDays()).toLong()

/** Numéro ISO du jour : 1 = lundi … 7 = dimanche (équivalent de java.time.DayOfWeek.value). */
val DayOfWeek.number: Int get() = isoDayNumber

/** Les 7 jours dans l'ordre lundi → dimanche. */
val WEEK_DAYS: List<DayOfWeek> = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
)
