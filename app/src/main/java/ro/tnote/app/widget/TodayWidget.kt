package ro.tnote.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first
import ro.tnote.app.R
import ro.tnote.app.alarm.DeepLink
import ro.tnote.app.alarm.Notifications
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.DayQuery
import ro.tnote.app.ui.common.formatMinute
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val theme = WTheme.from(e.settings().settings.first())
        val hidden = widgetPrefs(context, id)[WKeys.Hidden] ?: false
        val today = LocalDate.now()
        val cal = e.calendar()
        val occ = cal.allOccurrences()
        val items = if (hidden) emptyList() else DayQuery.itemsOn(
            cal.allTasks(), occ.filter { it.done }.map { it.taskId to it.dateEpochDay }.toSet(),
            occ.filter { it.skipped }.map { it.taskId to it.dateEpochDay }.toSet(), today,
        )
        val cats = e.categories().all()
        WidgetUpdater.scheduleMidnight(context)

        provideContent {
            val openDay = actionStartActivity(Notifications.deepLinkIntent(context, DeepLink.TYPE_DAY, today.toEpochDay()))
            Box(GlanceModifier.fillMaxSize().background(theme.bgP).cornerRadius(20.dp)) {
                Column(GlanceModifier.fillMaxSize()) {
                    WHeader(
                        if (hidden) context.getString(R.string.tab_calendar)
                        else today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                        hidden, theme, openDay,
                    )
                    if (hidden) HiddenBlock(theme) else if (items.isEmpty()) {
                        Box(GlanceModifier.fillMaxSize().clickable(openDay), contentAlignment = Alignment.Center) {
                            Text(context.getString(R.string.widget_no_tasks_today), style = TextStyle(color = theme.mutedP, fontSize = 13.sp))
                        }
                    } else LazyColumn(GlanceModifier.fillMaxSize().padding(horizontal = 6.dp)) {
                        items(items, itemId = { it.task.id }) { item -> TaskRow(item, theme, cats.firstOrNull { it.id == item.task.categoryId }?.colorArgb) }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun TaskRow(item: DayItem, theme: WTheme, catColor: Int?) {
    val t = item.task
    val time = if (t.allDay || t.startMinute == null) "" else formatMinute(t.startMinute) + "  "
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (catColor != null) Box(GlanceModifier.size(width = 4.dp, height = 22.dp).background(ColorProvider(Color(catColor)))) {}
        CheckBox(
            checked = item.done,
            onCheckedChange = actionRunCallback<ToggleTaskAction>(
                actionParametersOf(WKeys.TaskId to t.id, WKeys.EpochDay to item.date.toEpochDay(), WKeys.Done to !item.done),
            ),
            text = time + t.title,
            style = TextStyle(
                color = if (item.done) theme.mutedP else theme.textP, fontSize = 14.sp,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            ),
            colors = CheckboxDefaults.colors(checkedColor = theme.accentP, uncheckedColor = theme.mutedP),
        )
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
