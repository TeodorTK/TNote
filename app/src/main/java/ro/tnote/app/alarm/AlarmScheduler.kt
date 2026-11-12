package ro.tnote.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import ro.tnote.app.data.db.CalendarDao
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.NoteDao
import ro.tnote.app.data.db.TodoDao
import ro.tnote.app.domain.alarm.AlarmTime
import ro.tnote.app.domain.calendar.CalendarSchedule
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Programeaza DOAR urmatoarea aparitie pentru fiecare element (fara servicii permanente).
 * Alarmele folosesc setAlarmClock (sigure in Doze), mementourile setExactAndAllowWhileIdle.
 */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val noteDao: NoteDao,
    private val todoDao: TodoDao,
    private val calendarDao: CalendarDao,
) {
    enum class Kind(val code: String) {
        NOTE("note"), TODO("todo"), ALARM("alarm"), SNOOZE("snooze"),
        CAL_NOTIFY("calnotify"), CAL_ALARM("calalarm"), CAL_SNOOZE("calsnooze")
    }

    private val am get() = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pi(kind: Kind, id: Long, create: Boolean = true): PendingIntent? {
        val i = Intent(ctx, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            data = Uri.parse("tnote://alarm/${kind.code}/$id")
            putExtra(AlarmReceiver.EXTRA_KIND, kind.code)
            putExtra(AlarmReceiver.EXTRA_ID, id)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or
            (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)
        return PendingIntent.getBroadcast(ctx, 0, i, flags)
    }

    private fun canExact() = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()

    fun scheduleReminder(kind: Kind, id: Long, atMillis: Long) {
        if (atMillis <= System.currentTimeMillis()) return
        val p = pi(kind, id)!!
        runCatching {
            if (canExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, p)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, p)
        }.onFailure { runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, p) } }
    }

    fun cancelReminder(kind: Kind, id: Long) = cancel(kind, id)

    fun scheduleAlarm(listId: Long, atMillis: Long, snooze: Boolean = false) =
        scheduleAlarmClock(if (snooze) Kind.SNOOZE else Kind.ALARM, listId, atMillis, DeepLink.TYPE_TODO)

    fun scheduleAlarmClock(kind: Kind, listId: Long, atMillis: Long, linkType: String) {
        val p = pi(kind, listId)!!
        val show = Notifications.openAppIntent(ctx, linkType, listId)
        runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), p) }
            .onFailure { runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, p) } }
    }

    fun cancelAlarm(listId: Long) {
        cancel(Kind.ALARM, listId)
        cancel(Kind.SNOOZE, listId)
    }

    /** Programeaza urmatoarea notificare si urmatoarea alarma pentru un task din calendar. */
    suspend fun scheduleCalendarTask(t: CalendarTaskEntity) {
        cancel(Kind.CAL_NOTIFY, t.id)
        cancel(Kind.CAL_ALARM, t.id)
        val excluded = calendarDao.occurrencesOf(t.id).filter { it.done || it.skipped }.map { it.dateEpochDay }.toSet()
        val tr = CalendarSchedule.nextTriggers(t, excluded, ZonedDateTime.now())
        tr.notifyAt?.let { scheduleReminder(Kind.CAL_NOTIFY, t.id, it.toInstant().toEpochMilli()) }
        tr.alarmAt?.let { scheduleAlarmClock(Kind.CAL_ALARM, t.id, it.toInstant().toEpochMilli(), DeepLink.TYPE_CAL) }
    }

    suspend fun scheduleCalendarTask(id: Long) { calendarDao.get(id)?.let { scheduleCalendarTask(it) } }

    fun cancelCalendarTask(id: Long) {
        cancel(Kind.CAL_NOTIFY, id); cancel(Kind.CAL_ALARM, id); cancel(Kind.CAL_SNOOZE, id)
    }

    private fun cancel(kind: Kind, id: Long) {
        pi(kind, id, create = false)?.let { am.cancel(it); it.cancel() }
    }

    /** Dupa restart / schimbare ora / update: reprogrameaza tot din baza de date. */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        noteDao.futureReminders(now).forEach { scheduleReminder(Kind.NOTE, it.id, it.reminderAt) }
        for (l in todoDao.allLists()) {
            l.reminderAt?.takeIf { it > now }?.let { scheduleReminder(Kind.TODO, l.id, it) }
            if (l.alarmEnabled) {
                val next = AlarmTime.next(l.alarmHour, l.alarmMinute, l.alarmDaysMask, l.alarmDateEpochDay, ZonedDateTime.now())
                if (next != null) scheduleAlarm(l.id, next.toInstant().toEpochMilli())
            }
        }
        for (t in calendarDao.allTasks()) scheduleCalendarTask(t)
    }
}
