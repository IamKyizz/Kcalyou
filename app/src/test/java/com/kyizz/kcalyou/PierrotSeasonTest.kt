package com.kyizz.kcalyou

import com.kyizz.kcalyou.ui.mascot.PierrotSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PierrotSeasonTest {

    @Test
    fun dimanche_de_paques() {
        assertEquals(LocalDate.of(2026, 4, 5), PierrotSeason.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), PierrotSeason.easterSunday(2027))
        assertEquals(LocalDate.of(2025, 4, 20), PierrotSeason.easterSunday(2025))
    }

    @Test
    fun tenue_selon_la_date() {
        fun s(y: Int, m: Int, d: Int) = PierrotSeason.forDate(LocalDate.of(y, m, d))
        assertEquals(PierrotSeason.NOEL, s(2026, 12, 2))
        assertEquals(PierrotSeason.NOEL, s(2026, 12, 31))
        assertEquals(PierrotSeason.NOUVEL_AN, s(2027, 1, 1))
        assertNull(s(2027, 1, 2))
        assertEquals(PierrotSeason.CHANDELEUR, s(2027, 2, 2))
        assertEquals(PierrotSeason.SAINT_VALENTIN, s(2027, 2, 14))
        assertEquals(PierrotSeason.PRINTEMPS, s(2027, 3, 21))
        // Pâques 2027 (28 mars) tombe pendant le printemps : Pâques passe avant
        assertEquals(PierrotSeason.PAQUES, s(2027, 3, 26))
        assertEquals(PierrotSeason.PAQUES, s(2027, 3, 29))
        assertEquals(PierrotSeason.POISSON_AVRIL, s(2027, 4, 1))
        assertEquals(PierrotSeason.FETE_MUSIQUE, s(2027, 6, 21))
        assertEquals(PierrotSeason.ETE, s(2027, 7, 14))
        assertEquals(PierrotSeason.ETE, s(2027, 8, 31))
        assertNull(s(2027, 9, 10))
        assertEquals(PierrotSeason.AUTOMNE, s(2027, 9, 23))
        assertEquals(PierrotSeason.HALLOWEEN, s(2027, 10, 31))
        assertNull(s(2027, 11, 15))
    }
}
