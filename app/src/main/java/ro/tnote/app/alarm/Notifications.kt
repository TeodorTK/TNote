package ro.tnote.app.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ro.tnote.app.MainActivity
import ro.tnote.app.R

object Notifications {
    const val CH_REMINDERS = "reminders"
    const val CH_ALARM = "alarm"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDERS, ctx.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, ctx.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)       // sunetul/vibratia le gestioneaza AlarmService
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
    }

    fun deepLinkIntent(ctx: Context, type: String?, id: Long): Intent =
        Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (type != null) {
                putExtra(DeepLink.EXTRA_TYPE, type)
                putExtra(DeepLink.EXTRA_ID, id)
            }
            data = Uri.parse("tnote://open/${type ?: "app"}/$id")
        }

    fun openAppIntent(ctx: Context, type: String?, id: Long): PendingIntent =
        PendingIntent.getActivity(ctx, 0, deepLinkIntent(ctx, type, id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Notificare GENERICA: nu contine titlul notitei/listei. */
    fun showReminder(ctx: Context, type: String, id: Long) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val text = ctx.getString(
            when (type) {
                DeepLink.TYPE_NOTE -> R.string.notif_reminder_note
                DeepLink.TYPE_CAL -> R.string.notif_reminder_cal
                else -> R.string.notif_reminder_todo
            },
        )
        val n = NotificationCompat.Builder(ctx, CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.app_name))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(ctx, type, id))
            .build()
        NotificationManagerCompat.from(ctx).notify((type.hashCode() * 31 + id.toInt()), n)
    }
}
