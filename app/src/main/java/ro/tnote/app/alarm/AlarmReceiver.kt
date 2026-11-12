package ro.tnote.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler

    override fun onReceive(ctx: Context, intent: Intent) {
        val kind = intent.getStringExtra(EXTRA_KIND) ?: return
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id < 0) return
        when (kind) {
            AlarmScheduler.Kind.NOTE.code -> Notifications.showReminder(ctx, DeepLink.TYPE_NOTE, id)
            AlarmScheduler.Kind.TODO.code -> Notifications.showReminder(ctx, DeepLink.TYPE_TODO, id)
            AlarmScheduler.Kind.CAL_NOTIFY.code -> {
                Notifications.showReminder(ctx, DeepLink.TYPE_CAL, id)
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try { scheduler.scheduleCalendarTask(id) } finally { pending.finish() }
                }
            }
            AlarmScheduler.Kind.CAL_ALARM.code, AlarmScheduler.Kind.CAL_SNOOZE.code -> {
                val svc = Intent(ctx, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_START
                    putExtra(AlarmService.EXTRA_CAL_ID, id)
                    putExtra(AlarmService.EXTRA_SNOOZE, kind == AlarmScheduler.Kind.CAL_SNOOZE.code)
                }
                ContextCompat.startForegroundService(ctx, svc)
            }
            AlarmScheduler.Kind.ALARM.code, AlarmScheduler.Kind.SNOOZE.code -> {
                val svc = Intent(ctx, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_START
                    putExtra(AlarmService.EXTRA_LIST_ID, id)
                    putExtra(AlarmService.EXTRA_SNOOZE, kind == AlarmScheduler.Kind.SNOOZE.code)
                }
                ContextCompat.startForegroundService(ctx, svc)
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "ro.tnote.app.FIRE"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ID = "id"
    }
}

/** Reprogrameaza alarmele dupa boot, schimbarea orei/fusului sau actualizarea aplicatiei. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            "android.intent.action.TIME_SET", Intent.ACTION_TIMEZONE_CHANGED,
        )
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                scheduler.rescheduleAll()
                ro.tnote.app.widget.WidgetUpdater.updateNow(ctx)
                if (ro.tnote.app.widget.WidgetUpdater.hasToday(ctx)) ro.tnote.app.widget.WidgetUpdater.scheduleMidnight(ctx)
            } finally { pending.finish() }
        }
    }
}
