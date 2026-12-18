package com.kyizz.kcalyou.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kyizz.kcalyou.data.local.KcalDatabase
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.kyizz.kcalyou.util.now
import kotlinx.datetime.LocalDate

/**
 * Déclenché à l'heure d'un rappel : affiche la notification (sauf si le repas est déjà noté et
 * que les rappels intelligents sont actifs) puis replanifie le rappel du lendemain.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_MEAL_REMINDER) return
        val type = intent.getStringExtra(ReminderScheduler.EXTRA_MEAL_TYPE)
            ?.let { name -> MealType.entries.firstOrNull { it.name == name } } ?: return

        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val dao = KcalDatabase.get(appContext).appDao()
                val reminder = dao.getReminders().firstOrNull { it.mealType == type }
                if (reminder != null && reminder.enabled) {
                    val settings = dao.getSettings()
                    val today = LocalDate.now()
                    val alreadyLogged = dao.countMeals(DateUtils.toStorage(today), type) > 0
                    val skip = !reminder.isActiveOn(today.dayOfWeek) ||
                        ((settings?.rappelsIntelligents ?: true) && alreadyLogged)
                    if (!skip) NotificationHelper.showMealReminder(appContext, type)
                    // Replanification pour le lendemain.
                    ReminderScheduler.schedule(appContext, reminder)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Les alarmes sont effacées au redémarrage du téléphone, à la mise à jour de l'app ou lors d'un
 * changement d'heure : on les replanifie toutes.
 */
class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val dao = KcalDatabase.get(appContext).appDao()
                if (dao.getUser() != null) {
                    ReminderScheduler.applyAll(appContext, dao.getReminders())
                }
            } finally {
                pending.finish()
            }
        }
    }
}
