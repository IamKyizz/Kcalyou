package com.kyizz.kcalyou.platform

import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.util.WEEK_DAYS
import com.kyizz.kcalyou.util.number
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * Rappels de repas iOS : notifications locales répétées chaque semaine, une par jour actif
 * (déclencheur calendaire : jour de la semaine + heure).
 *
 * Différence avec Android : iOS n'exécute pas de code au moment du rappel, donc les « rappels
 * intelligents » (pas de rappel si le repas est déjà noté) ne peuvent pas s'appliquer.
 */
class IosMealReminders : MealReminders {

    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun canNotify(): Boolean = suspendCancellableCoroutine { cont ->
        center.getNotificationSettingsWithCompletionHandler { settings ->
            val status = settings?.authorizationStatus
            cont.resume(
                status == UNAuthorizationStatusAuthorized ||
                    status == UNAuthorizationStatusProvisional ||
                    status == UNAuthorizationStatusEphemeral
            )
        }
    }

    override fun showTest(type: MealType) {
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, repeats = false)
        center.addNotificationRequest(
            UNNotificationRequest.requestWithIdentifier("meal_test_${type.name}", content(type), trigger),
            withCompletionHandler = null
        )
    }

    override fun schedule(reminder: ReminderEntity) {
        cancel(reminder.mealType)
        if (!reminder.enabled) return
        WEEK_DAYS.forEach { day ->
            val time = reminder.timeOn(day) ?: return@forEach
            val components = NSDateComponents().apply {
                // Calendrier Apple : 1 = dimanche, 2 = lundi … 7 = samedi.
                weekday = (day.number % 7 + 1).toLong()
                hour = time.hour.toLong()
                minute = time.minute.toLong()
            }
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = true)
            center.addNotificationRequest(
                UNNotificationRequest.requestWithIdentifier(id(reminder.mealType, day.number), content(reminder.mealType), trigger),
                withCompletionHandler = null
            )
        }
    }

    override fun cancel(type: MealType) {
        center.removePendingNotificationRequestsWithIdentifiers((1..7).map { id(type, it) })
    }

    override fun cancelAll() {
        MealType.entries.forEach { cancel(it) }
    }

    private fun id(type: MealType, isoDay: Int) = "meal_${type.name}_$isoDay"

    private fun content(type: MealType): UNMutableNotificationContent {
        val (heading, text) = message(type)
        val content = UNMutableNotificationContent()
        content.title = heading
        content.body = text
        content.sound = UNNotificationSound.defaultSound
        content.userInfo = mapOf<Any?, Any?>(KEY_MEAL to type.name)
        return content
    }

    private fun message(type: MealType): Pair<String, String> = when (type) {
        MealType.PETIT_DEJ -> "${type.emoji} C'est l'heure du petit-déjeuner" to "Bien démarrer la journée : pense à noter ce que tu manges."
        MealType.DEJEUNER -> "${type.emoji} Bon appétit !" to "Prends ton déjeuner en photo pour l'ajouter en un instant."
        MealType.GOUTER -> "${type.emoji} Petite pause goûter ?" to "Un en-cas ? Ajoute-le pour garder ton suivi à jour."
        MealType.DINER -> "${type.emoji} C'est l'heure du dîner" to "Note ton dîner pour compléter ta journée."
    }

    companion object {
        const val KEY_MEAL = "meal"
    }
}

/**
 * Appui sur un rappel → ouverture de l'ajout du bon repas. Affiche aussi les rappels quand
 * l'app est au premier plan.
 */
object NotificationRouter : NSObject(), UNUserNotificationCenterDelegateProtocol {

    /** Repas à ouvrir (consommé par l'interface). */
    val pendingMeal = MutableStateFlow<MealType?>(null)

    fun install() {
        UNUserNotificationCenter.currentNotificationCenter().delegate = this
    }

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit
    ) {
        val name = didReceiveNotificationResponse.notification.request.content.userInfo[IosMealReminders.KEY_MEAL] as? String
        pendingMeal.value = MealType.entries.firstOrNull { it.name == name }
        withCompletionHandler()
    }

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit
    ) {
        withCompletionHandler(
            UNNotificationPresentationOptionBanner or UNNotificationPresentationOptionList or UNNotificationPresentationOptionSound
        )
    }
}
