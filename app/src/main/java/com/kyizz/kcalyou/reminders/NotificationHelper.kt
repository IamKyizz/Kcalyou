package com.kyizz.kcalyou.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kyizz.kcalyou.MainActivity
import com.kyizz.kcalyou.R
import com.kyizz.kcalyou.data.local.MealType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Canal et affichage des notifications de rappel de repas. */
object NotificationHelper {

    private const val CHANNEL_ID = "meal_reminders"
    const val EXTRA_OPEN_MEAL = "open_add_meal"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Rappels de repas",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Rappels pour noter tes repas aux heures choisies"
        }
        manager.createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun message(type: MealType): Pair<String, String> = when (type) {
        MealType.PETIT_DEJ -> "${type.emoji} C'est l'heure du petit-déjeuner" to "Bien démarrer la journée : pense à noter ce que tu manges."
        MealType.DEJEUNER -> "${type.emoji} Bon appétit !" to "Prends ton déjeuner en photo pour l'ajouter en un instant."
        MealType.GOUTER -> "${type.emoji} Petite pause goûter ?" to "Un en-cas ? Ajoute-le pour garder ton suivi à jour."
        MealType.DINER -> "${type.emoji} C'est l'heure du dîner" to "Note ton dîner pour compléter ta journée."
    }

    /** Affiche le rappel ; un appui ouvre directement l'ajout du bon repas. */
    fun showMealReminder(context: Context, type: MealType) {
        if (!canNotify(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_MEAL, type.name)
        val contentIntent = PendingIntent.getActivity(
            context,
            type.ordinal,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (title, text) = message(type)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .addAction(0, "Ajouter mon ${type.label.lowercase()}", contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_BASE + type.ordinal, notification)
        } catch (_: SecurityException) {
            // Permission retirée entre-temps : rien à afficher.
        }
    }

    /**
     * Repas noté : retire le rappel de CE repas s'il est encore affiché, même si l'app a été ouverte
     * sans passer par la notification. Les rappels des autres repas restent en place.
     */
    fun dismissMealReminder(context: Context, type: MealType, mealDay: LocalDate) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val id = NOTIFICATION_ID_BASE + type.ordinal
        val shown = manager.activeNotifications.firstOrNull { it.id == id } ?: return
        val shownDay = Instant.ofEpochMilli(shown.postTime).atZone(ZoneId.systemDefault()).toLocalDate()
        if (isReminderSettled(shownDay, mealDay)) manager.cancel(id)
    }

    /**
     * Un repas d'hier ajouté après coup ne répond pas au rappel d'aujourd'hui ; un repas du jour
     * répond au rappel du jour et rend caduc un rappel plus ancien.
     */
    internal fun isReminderSettled(reminderDay: LocalDate, mealDay: LocalDate): Boolean =
        !mealDay.isBefore(reminderDay)

    private const val NOTIFICATION_ID_BASE = 7300
}
