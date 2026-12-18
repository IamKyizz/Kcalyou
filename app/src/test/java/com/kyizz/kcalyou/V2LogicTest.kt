package com.kyizz.kcalyou

import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.reminders.ReminderScheduler
import com.kyizz.kcalyou.ui.MealReview
import com.kyizz.kcalyou.ui.mascot.PierrotMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class V2LogicTest {

    private fun at(millis: Long): LocalDateTime = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()

    @Test
    fun rappel_tous_les_jours_le_lendemain_si_heure_passee() {
        val now = LocalDateTime.of(2026, 11, 20, 13, 0) // vendredi
        val next = at(ReminderScheduler.nextTriggerMillis(12, 30, ReminderEntity.ALL_DAYS, now)!!)
        assertEquals(LocalDateTime.of(2026, 11, 21, 12, 30), next)
    }

    @Test
    fun rappel_en_semaine_saute_le_weekend() {
        val now = LocalDateTime.of(2026, 11, 20, 13, 0) // vendredi après l'heure
        val next = at(ReminderScheduler.nextTriggerMillis(12, 30, ReminderEntity.WEEKDAYS, now)!!)
        assertEquals(DayOfWeek.MONDAY, next.dayOfWeek)
        assertEquals(LocalDateTime.of(2026, 11, 23, 12, 30), next)
    }

    @Test
    fun rappel_sans_jour_aucune_alarme() {
        assertNull(ReminderScheduler.nextTriggerMillis(8, 0, 0, LocalDateTime.of(2026, 11, 20, 7, 0)))
    }

    @Test
    fun jours_actifs_bascule() {
        val r = ReminderEntity(MealType.DINER, true, 19, 30, ReminderEntity.WEEKDAYS)
        assertTrue(r.isActiveOn(DayOfWeek.MONDAY))
        assertFalse(r.isActiveOn(DayOfWeek.SUNDAY))
        val withSunday = r.toggleDay(DayOfWeek.SUNDAY)
        assertTrue(withSunday.isActiveOn(DayOfWeek.SUNDAY))
        assertFalse(withSunday.toggleDay(DayOfWeek.MONDAY).isActiveOn(DayOfWeek.MONDAY))
    }

    @Test
    fun rappel_heure_differente_selon_le_jour() {
        val base = ReminderEntity(MealType.DEJEUNER, true, 12, 30)
        val r = base
            .withTimes(DayOfWeek.entries.take(5), java.time.LocalTime.of(12, 30))
            .withTime(DayOfWeek.SATURDAY, java.time.LocalTime.of(13, 30))
            .withTime(DayOfWeek.SUNDAY, null)
        assertEquals(java.time.LocalTime.of(12, 30), r.timeOn(DayOfWeek.MONDAY))
        assertEquals(java.time.LocalTime.of(13, 30), r.timeOn(DayOfWeek.SATURDAY))
        assertNull(r.timeOn(DayOfWeek.SUNDAY))
        assertEquals(0b0111111, r.days)

        // Vendredi 14:00 → prochain rappel samedi 13:30 ; samedi 14:00 → lundi 12:30 (dimanche off)
        assertEquals(LocalDateTime.of(2026, 11, 21, 13, 30), at(ReminderScheduler.nextTriggerMillis(r, LocalDateTime.of(2026, 11, 20, 14, 0))!!))
        assertEquals(LocalDateTime.of(2026, 11, 23, 12, 30), at(ReminderScheduler.nextTriggerMillis(r, LocalDateTime.of(2026, 11, 21, 14, 0))!!))
    }

    @Test
    fun rappel_ancien_format_reste_compatible() {
        val legacy = ReminderEntity(MealType.DINER, true, 19, 30, ReminderEntity.WEEKEND)
        assertNull(legacy.timeOn(DayOfWeek.MONDAY))
        assertEquals(java.time.LocalTime.of(19, 30), legacy.timeOn(DayOfWeek.SUNDAY))
    }

    @Test
    fun humeurs_de_pierrot() {
        fun mood(consumed: Int, p: Float, hour: Int = 13, last: Long? = 0, streak: Int = 0, today: Boolean = true) =
            PierrotMood.compute(consumed, p, hour, today, last, streak)

        assertEquals(PierrotMood.SOMMEIL, mood(0, 0f, hour = 8))
        assertEquals(PierrotMood.INACTIF, mood(0, 0f, hour = 8, last = 3))
        assertEquals(PierrotMood.FAIM, mood(0, 0f, hour = 16))
        assertEquals(PierrotMood.RYTHME, mood(900, 0.45f))
        assertEquals(PierrotMood.FAIM, mood(900, 0.45f, hour = 21))
        assertEquals(PierrotMood.OBJECTIF, mood(1900, 0.9f))
        assertEquals(PierrotMood.STREAK, mood(1900, 0.9f, streak = 4))
        assertEquals(PierrotMood.LEGER_EXCES, mood(2200, 1.05f))
        assertEquals(PierrotMood.GROS_EXCES, mood(2600, 1.3f))
        assertEquals(PierrotMood.INACTIF, mood(0, 0f, today = false))
    }

    @Test
    fun validation_du_resultat() {
        val ok = MealReview("Omelette", "320", "18", "24", "15")
        assertTrue(ok.isValid())
        assertEquals(18 * 4 + 24 * 4 + 15 * 9, ok.macrosKcal())
        assertFalse(ok.copy(nom = " ").isValid())
        assertFalse(ok.copy(calories = "0").isValid())
        assertFalse(ok.copy(lipides = "abc").isValid())
    }
}
