package com.kyizz.kcalyou.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.platform.MealReminders
import com.kyizz.kcalyou.util.atTime
import com.kyizz.kcalyou.util.isAfter
import com.kyizz.kcalyou.util.now
import com.kyizz.kcalyou.util.number
import com.kyizz.kcalyou.util.plusDays
import com.kyizz.kcalyou.util.plusSeconds
import com.kyizz.kcalyou.util.toEpochMillis
import com.kyizz.kcalyou.util.toLocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

/**
 * Planifie les rappels quotidiens de repas avec AlarmManager.
 *
 * Alarmes inexactes "allow while idle" : aucune permission spéciale requise (contrairement aux
 * alarmes exactes), délivrées même en mode économie d'énergie, avec quelques minutes de marge
 * au plus — largement suffisant pour un rappel de repas. Chaque alarme se replanifie pour le
 * lendemain lorsqu'elle se déclenche (voir [ReminderReceiver]).
 */
object ReminderScheduler {

    const val ACTION_MEAL_REMINDER = "com.kyizz.kcalyou.action.MEAL_REMINDER"
    const val EXTRA_MEAL_TYPE = "meal_type"

    /** Applique l'état complet des rappels : planifie les actifs, annule les autres. */
    fun applyAll(context: Context, reminders: List<ReminderEntity>) {
        reminders.forEach { reminder ->
            if (reminder.enabled && reminder.weekTimes().any { it != null }) schedule(context, reminder) else cancel(context, reminder.mealType)
        }
    }

    fun schedule(context: Context, reminder: ReminderEntity) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = nextTriggerMillis(reminder)
        if (triggerAt == null) {
            cancel(context, reminder.mealType)
            return
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent(context, reminder.mealType)
        )
    }

    fun cancel(context: Context, type: MealType) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(context, type))
    }

    fun cancelAll(context: Context) {
        MealType.entries.forEach { cancel(context, it) }
    }

    /** Prochaine occurrence du rappel, en tenant compte de l'heure propre à chaque jour. Null si aucun jour. */
    fun nextTriggerMillis(reminder: ReminderEntity, now: LocalDateTime = LocalDateTime.now()): Long? {
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset)
            val time = reminder.timeOn(date.dayOfWeek) ?: continue
            val candidate = date.atTime(time)
            if (candidate.isAfter(now.plusSeconds(30))) {
                return candidate.toEpochMillis()
            }
        }
        return null
    }

    /**
     * Prochaine occurrence de hh:mm un jour actif ([days] : bit 0 = lundi … bit 6 = dimanche).
     * Null si aucun jour n'est sélectionné.
     */
    fun nextTriggerMillis(
        hour: Int,
        minute: Int,
        days: Int = ReminderEntity.ALL_DAYS,
        now: LocalDateTime = LocalDateTime.now()
    ): Long? {
        if (days and ReminderEntity.ALL_DAYS == 0) return null
        for (offset in 0..7) {
            val candidate = now.toLocalDate().plusDays(offset).atTime(LocalTime(hour, minute))
            val dayActive = days and (1 shl (candidate.date.dayOfWeek.number - 1)) != 0
            if (dayActive && candidate.isAfter(now.plusSeconds(30))) {
                return candidate.toEpochMillis()
            }
        }
        return null
    }

    private fun pendingIntent(context: Context, type: MealType): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_MEAL_REMINDER)
            .putExtra(EXTRA_MEAL_TYPE, type.name)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BASE + type.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val REQUEST_CODE_BASE = 4200
}

/** Rappels Android fournis au code partagé : AlarmManager + notifications. */
class AndroidMealReminders(context: Context) : MealReminders {
    private val app = context.applicationContext

    override suspend fun canNotify(): Boolean = NotificationHelper.canNotify(app)
    override fun showTest(type: MealType) = NotificationHelper.showMealReminder(app, type)
    override fun schedule(reminder: ReminderEntity) = ReminderScheduler.schedule(app, reminder)
    override fun cancel(type: MealType) = ReminderScheduler.cancel(app, type)
    override fun cancelAll() = ReminderScheduler.cancelAll(app)
}
