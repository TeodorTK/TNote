package ro.tnote.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.action.actionParametersOf
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import kotlinx.coroutines.flow.first
import ro.tnote.app.R
import ro.tnote.app.alarm.DeepLink
import ro.tnote.app.alarm.Notifications
import ro.tnote.app.data.db.TodoItemEntity

class TodoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val theme = WTheme.from(e.settings().settings.first())
        val prefs = widgetPrefs(context, id)
        val listId = prefs[WKeys.ListId]
        val hidden = prefs[WKeys.Hidden] ?: false
        val list = listId?.let { e.todo().getList(it) }
        val items: List<Pair<TodoItemEntity, Boolean>> = if (list == null || hidden) emptyList() else {
            val all = e.todo().getItems(list.id)
            val ids = all.map { it.id }.toSet()
            val tops = all.filter { it.parentId == null || it.parentId !in ids }.sortedWith(compareBy({ it.done }, { it.sortOrder }, { it.id }))
            tops.flatMap { t ->
                listOf(t to false) + all.filter { it.parentId == t.id }.sortedWith(compareBy({ it.done }, { it.sortOrder }, { it.id })).map { it to true }
            }
        }
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val pickIntent = Intent(context, TodoWidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .setData(android.net.Uri.parse("tnote://widget/todo/$appWidgetId"))

        provideContent {
            Box(GlanceModifier.fillMaxSize().background(theme.bgP).cornerRadius(20.dp)) {
                Column(GlanceModifier.fillMaxSize()) {
                    if (list == null) {
                        Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity(pickIntent)), contentAlignment = Alignment.Center) {
                            Text(
                                context.getString(if (listId == null) R.string.widget_pick_list else R.string.widget_list_missing),
                                style = TextStyle(color = theme.mutedP, fontSize = 14.sp), modifier = GlanceModifier.padding(12.dp),
                            )
                        }
                    } else {
                        val open = actionStartActivity(Notifications.deepLinkIntent(context, DeepLink.TYPE_TODO, list.id))
                        WHeader(if (hidden) context.getString(R.string.tab_todo) else list.name, hidden, theme, open)
                        if (hidden) HiddenBlock(theme) else if (items.isEmpty()) {
                            Box(GlanceModifier.fillMaxSize().clickable(open), contentAlignment = Alignment.Center) {
                                Text(context.getString(R.string.widget_list_empty), style = TextStyle(color = theme.mutedP, fontSize = 13.sp))
                            }
                        } else LazyColumn(GlanceModifier.fillMaxSize().padding(horizontal = 6.dp)) {
                            items(items, itemId = { it.first.id }) { (item, child) ->
                                CheckBox(
                                    checked = item.done,
                                    onCheckedChange = actionRunCallback<ToggleTodoItemAction>(
                                        actionParametersOf(WKeys.ItemId to item.id, WKeys.Done to !item.done),
                                    ),
                                    text = item.text,
                                    modifier = GlanceModifier.padding(start = if (child) 22.dp else 0.dp),
                                    style = TextStyle(
                                        color = if (item.done) theme.mutedP else theme.textP, fontSize = 14.sp,
                                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                                    ),
                                    colors = CheckboxDefaults.colors(checkedColor = theme.accentP, uncheckedColor = theme.mutedP),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoWidget()
}
