package ro.tnote.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.room.InvalidationTracker
import dagger.hilt.android.qualifiers.ApplicationContext
import ro.tnote.app.R
import ro.tnote.app.data.CalendarRepository
import ro.tnote.app.data.TodoRepository
import ro.tnote.app.data.db.CalendarDao
import ro.tnote.app.data.db.NoteDao
import ro.tnote.app.data.db.TNoteDatabase
import ro.tnote.app.data.db.TodoDao
import ro.tnote.app.data.prefs.AppSettings
import ro.tnote.app.data.prefs.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntry {
    fun notes(): NoteDao
    fun todo(): TodoDao
    fun todoRepo(): TodoRepository
    fun calendar(): CalendarDao
    fun calendarRepo(): CalendarRepository
    fun settings(): SettingsRepository
    fun categories(): ro.tnote.app.data.db.CategoryDao
}

fun entry(ctx: Context): WidgetEntry = EntryPointAccessors.fromApplication(ctx.applicationContext, WidgetEntry::class.java)

/** Culorile widgeturilor, derivate din tema si accentul alese in aplicatie. */
class WTheme(val bg: Color, val surface: Color, val text: Color, val muted: Color, val accent: Color, val danger: Color) {
    val bgP = ColorProvider(bg)
    val surfaceP = ColorProvider(surface)
    val textP = ColorProvider(text)
    val mutedP = ColorProvider(muted)
    val accentP = ColorProvider(accent)
    val dangerP = ColorProvider(danger)

    companion object {
        fun from(s: AppSettings) = WTheme(
            bg = s.theme.bg.copy(alpha = 0.94f), surface = s.theme.surfaceHigh,
            text = Color(0xFFE6E8EC), muted = Color(0xFFA9AFBA), accent = s.accent.color, danger = Color(0xFFFF6B6B),
        )
    }
}

object WKeys {
    val NoteId = longPreferencesKey("noteId")
    val ListId = longPreferencesKey("listId")
    val Hidden = booleanPreferencesKey("hidden")
    val MonthOffset = intPreferencesKey("monthOffset")

    val ItemId = ActionParameters.Key<Long>("itemId")
    val Done = ActionParameters.Key<Boolean>("done")
    val TaskId = ActionParameters.Key<Long>("taskId")
    val EpochDay = ActionParameters.Key<Long>("epochDay")
    val Delta = ActionParameters.Key<Int>("delta")
}

suspend fun widgetPrefs(ctx: Context, id: GlanceId): Preferences =
    getAppWidgetState(ctx, PreferencesGlanceStateDefinition, id)

// ---------- actiuni ----------

class ToggleHiddenAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { it[WKeys.Hidden] = !(it[WKeys.Hidden] ?: false) }
        WidgetUpdater.updateNow(context)
    }
}

class ToggleTodoItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WKeys.ItemId] ?: return
        val done = parameters[WKeys.Done] ?: return
        entry(context).todoRepo().setDone(id, done)
        WidgetUpdater.updateNow(context)
    }
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WKeys.TaskId] ?: return
        val day = parameters[WKeys.EpochDay] ?: return
        val done = parameters[WKeys.Done] ?: return
        entry(context).calendarRepo().setDone(id, day, done)
        WidgetUpdater.updateNow(context)
    }
}

class ChangeMonthAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[WKeys.Delta] ?: return
        updateAppWidgetState(context, glanceId) {
            it[WKeys.MonthOffset] = if (delta == 0) 0 else (it[WKeys.MonthOffset] ?: 0) + delta
        }
        MonthWidget().update(context, glanceId)
    }
}

// ---------- elemente comune ----------

fun toggleHiddenAction(): Action = actionRunCallback<ToggleHiddenAction>()

@androidx.compose.runtime.Composable
fun IconBtn(res: Int, desc: String, theme: WTheme, action: Action, tint: ColorProvider = theme.mutedP) {
    Box(GlanceModifier.size(32.dp).clickable(action), contentAlignment = Alignment.Center) {
        Image(ImageProvider(res), desc, GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(tint))
    }
}

/** Antet: titlu + ochi (ascunde/arata continutul). */
@androidx.compose.runtime.Composable
fun WHeader(title: String, hidden: Boolean, theme: WTheme, titleAction: Action? = null) {
    Row(GlanceModifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val m = GlanceModifier.defaultWeight().let { if (titleAction != null) it.clickable(titleAction) else it }
        Text(title, m, style = TextStyle(color = theme.accentP, fontWeight = FontWeight.Bold, fontSize = 14.sp), maxLines = 1)
        IconBtn(if (hidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility, "toggle", theme, toggleHiddenAction())
    }
}

@androidx.compose.runtime.Composable
fun HiddenBlock(theme: WTheme, lines: Int = 4) {
    Column(GlanceModifier.fillMaxWidth().padding(12.dp)) {
        repeat(lines) { i ->
            Text("••••••••••••".take(8 + (i * 3) % 5), style = TextStyle(color = theme.mutedP, fontSize = 16.sp))
            Spacer(GlanceModifier.height(4.dp))
        }
    }
}

// ---------- actualizare ----------

/** Reimprospateaza widgeturile doar cand se schimba datele (fara actualizari periodice). */
@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: TNoteDatabase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun start() {
        db.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(arrayOf("note", "todo_list", "todo_item", "calendar_task", "task_occurrence", "category")) {
                override fun onInvalidated(tables: Set<String>) { request() }
            },
        )
    }

    fun request() {
        job?.cancel()
        job = scope.launch { delay(800); updateNow(ctx) }
    }

    companion object {
        suspend fun updateNow(ctx: Context) {
            NoteWidget().updateAll(ctx)
            TodoWidget().updateAll(ctx)
            TodayWidget().updateAll(ctx)
            MonthWidget().updateAll(ctx)
        }

        suspend fun hasToday(ctx: Context) =
            GlanceAppWidgetManager(ctx).getGlanceIds(TodayWidget::class.java).isNotEmpty() ||
                GlanceAppWidgetManager(ctx).getGlanceIds(MonthWidget::class.java).isNotEmpty()

        /** O singura alarma inexacta/zi (dupa miezul noptii) pentru widgeturile "Azi" si "Luna". */
        fun scheduleMidnight(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val at = java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).plusSeconds(5)
                .toInstant().toEpochMilli()
            val pi = android.app.PendingIntent.getBroadcast(
                ctx, 0, android.content.Intent(ctx, MidnightReceiver::class.java).setAction("ro.tnote.app.MIDNIGHT"),
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
            )
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC, at, pi)
        }
    }
}

class MidnightReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: android.content.Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                WidgetUpdater.updateNow(ctx)
                if (WidgetUpdater.hasToday(ctx)) WidgetUpdater.scheduleMidnight(ctx)
            } finally { pending.finish() }
        }
    }
}
