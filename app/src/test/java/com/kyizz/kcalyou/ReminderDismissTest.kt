package com.kyizz.kcalyou

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.reminders.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReminderDismissTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun shown(): Int = context.getSystemService(NotificationManager::class.java).activeNotifications.size

    @Test
    fun noter_un_repas_ne_retire_que_son_rappel() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        NotificationHelper.showMealReminder(context, MealType.DEJEUNER)
        NotificationHelper.showMealReminder(context, MealType.GOUTER)
        assertEquals(2, shown())

        NotificationHelper.dismissMealReminder(context, MealType.DINER, LocalDate.now())
        assertEquals(2, shown())

        NotificationHelper.dismissMealReminder(context, MealType.DEJEUNER, LocalDate.now())
        assertEquals(1, shown())
    }

    @Test
    fun un_repas_d_hier_ne_repond_pas_au_rappel_du_jour() {
        val today = LocalDate.of(2026, 12, 28)
        assertFalse(NotificationHelper.isReminderSettled(today, today.minusDays(1)))
        assertTrue(NotificationHelper.isReminderSettled(today, today))
        // Dîner d'hier noté après minuit, rappel d'hier encore affiché
        assertTrue(NotificationHelper.isReminderSettled(today.minusDays(1), today.minusDays(1)))
    }
}
