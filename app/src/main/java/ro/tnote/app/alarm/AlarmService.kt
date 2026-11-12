package ro.tnote.app.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ro.tnote.app.R
import ro.tnote.app.data.TodoRepository
import ro.tnote.app.data.db.TodoListEntity
import ro.tnote.app.domain.alarm.VibrationPatterns
import javax.inject.Inject

/** Ruleaza doar cat suna alarma (max 5 minute), apoi se opreste. */
@AndroidEntryPoint
class AlarmService : Service() {
    @Inject lateinit var todo: TodoRepository
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var settingsRepo: ro.tnote.app.data.prefs.SettingsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var listId = -1L
    private var calId = -1L
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SNOOZE -> { snooze(); return START_NOT_STICKY }
            ACTION_STOP -> { stopAlarm(); return START_NOT_STICKY }
        }
        listId = intent?.getLongExtra(EXTRA_LIST_ID, -1) ?: -1
        calId = intent?.getLongExtra(EXTRA_CAL_ID, -1) ?: -1
        val isSnooze = intent?.getBooleanExtra(EXTRA_SNOOZE, false) ?: false
        startForegroundCompat()
        if (running) return START_NOT_STICKY
        running = true
        scope.launch(Dispatchers.IO) {
            val list = if (calId >= 0) null else todo.getList(listId)
            if (!isSnooze) {
                if (calId >= 0) scheduler.scheduleCalendarTask(calId) else todo.onAlarmFired(listId)
            }
            val defaults = settingsRepo.settings.first()
            handler.post { startSignals(list, defaults) }
        }
        handler.postDelayed({ stopAlarm() }, TIMEOUT_MS)
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val full = PendingIntent.getActivity(
            this, 0, Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun action(a: String, label: Int, code: Int) = NotificationCompat.Action(
            0, getString(label),
            PendingIntent.getService(this, code, Intent(this, AlarmService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE),
        )
        val n = NotificationCompat.Builder(this, Notifications.CH_ALARM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.alarm_title))
            .setContentText(getString(R.string.alarm_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(action(ACTION_SNOOZE, R.string.alarm_snooze, 1))
            .addAction(action(ACTION_STOP, R.string.alarm_stop, 2))
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, n)
    }

    private fun startSignals(list: TodoListEntity?, defaults: ro.tnote.app.data.prefs.AppSettings) {
        val target = ((list?.volumePercent ?: 80) / 100f).coerceIn(0.05f, 1f)
        val gradual = list?.gradualVolume ?: true
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val uris = listOfNotNull(
            list?.ringtoneUri?.let { Uri.parse(it) },
            defaults.defaultRingtone?.let { Uri.parse(it) },
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (u in uris) {
            val mp = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(this@AlarmService, u)
                    isLooping = true
                    prepare()
                    setVolume(if (gradual) 0.1f * target else target, if (gradual) 0.1f * target else target)
                    start()
                }
            }.getOrNull()
            if (mp != null) { player = mp; break }
        }
        if (gradual) ramp(target, 0)
        vibrate(list?.vibrationPattern ?: defaults.defaultVibration, attrs)
    }

    private fun ramp(target: Float, step: Int) {
        val mp = player ?: return
        val steps = 20
        val v = target * (0.1f + 0.9f * (step.toFloat() / steps))
        runCatching { mp.setVolume(v, v) }
        if (step < steps) handler.postDelayed({ ramp(target, step + 1) }, 1500)
    }

    @Suppress("DEPRECATION")
    private fun vibrate(patternIdx: Int, attrs: AudioAttributes) {
        val pattern = VibrationPatterns.patterns.getOrNull(patternIdx) ?: return
        val vib = if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java).defaultVibrator
        else getSystemService(Vibrator::class.java)
        runCatching { vib.vibrate(VibrationEffect.createWaveform(pattern, 0), attrs) }
    }

    private fun snooze() {
        val at = System.currentTimeMillis() + SNOOZE_MS
        if (calId >= 0) scheduler.scheduleAlarmClock(AlarmScheduler.Kind.CAL_SNOOZE, calId, at, DeepLink.TYPE_CAL)
        else if (listId >= 0) scheduler.scheduleAlarm(listId, at, snooze = true)
        stopAlarm()
    }

    private fun stopAlarm() {
        handler.removeCallbacksAndMessages(null)
        runCatching { player?.stop() }
        player?.release(); player = null
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
            else getSystemService(Vibrator::class.java)
            vib.cancel()
        }
        sendBroadcast(Intent(ACTION_DISMISSED).setPackage(packageName))
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release(); player = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "ro.tnote.app.alarm.START"
        const val ACTION_SNOOZE = "ro.tnote.app.alarm.SNOOZE"
        const val ACTION_STOP = "ro.tnote.app.alarm.STOP"
        const val ACTION_DISMISSED = "ro.tnote.app.alarm.DISMISSED"
        const val EXTRA_LIST_ID = "listId"
        const val EXTRA_CAL_ID = "calId"
        const val EXTRA_SNOOZE = "snooze"
        private const val NOTIF_ID = 4242
        private const val TIMEOUT_MS = 5 * 60 * 1000L
        private const val SNOOZE_MS = 5 * 60 * 1000L
    }
}
