package ro.tnote.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first
import ro.tnote.app.R
import ro.tnote.app.alarm.DeepLink
import ro.tnote.app.alarm.Notifications
import ro.tnote.app.domain.calendar.DayQuery
import ro.tnote.app.domain.calendar.RoHolidays
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.time.temporal.WeekFields
import java.util.Locale

class MonthWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val theme = WTheme.from(e.settings().settings.first())
        val offset = widgetPrefs(context, id)[WKeys.MonthOffset] ?: 0
        val month = YearMonth.now().plusMonths(offset.toLong())
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val start = month.atDay(1).let { it.minusDays(((it.dayOfWeek.value - first.value + 7) % 7).toLong()) }
        val cal = e.calendar()
        val occ = cal.allOccurrences()
        val tasks = cal.allTasks()
        val done = occ.filter { it.done }.map { it.taskId to it.dateEpochDay }.toSet()
        val skipped = occ.filter { it.skipped }.map { it.taskId to it.dateEpochDay }.toSet()
        val counts = (0 until 42).associate { i ->
            val d = start.plusDays(i.toLong())
            d to DayQuery.itemsOn(tasks, done, skipped, d).let { it.count { x -> !x.done } to it.size }
        }
        val holidays = if (Locale.getDefault().language == "ro") (month.year - 1..month.year + 1).flatMap { RoHolidays.forYear(it).keys }.toSet() else emptySet()
        WidgetUpdater.scheduleMidnight(context)
        val today = LocalDate.now()

        provideContent {
            val size = LocalSize.current
            val headerH = 36.dp
            val weekH = 18.dp
            val cellH: Dp = ((size.height - headerH - weekH - 8.dp) / 6).coerceAtLeast(26.dp)
            val cellW: Dp = (size.width - 8.dp) / 7
            val numSp = (minOf(cellW.value * 0.42f, cellH.value * 0.4f)).coerceIn(10f, 22f)
            val roomy = cellH.value > 40f && cellW.value > 34f

            Box(GlanceModifier.fillMaxSize().background(theme.bgP).cornerRadius(20.dp)) {
                Column(GlanceModifier.fillMaxSize().padding(horizontal = 4.dp)) {
                    Row(GlanceModifier.fillMaxWidth().height(headerH), verticalAlignment = Alignment.CenterVertically) {
                        IconBtn(R.drawable.ic_chevron_left, "prev", theme, actionRunCallback<ChangeMonthAction>(actionParametersOf(WKeys.Delta to -1)))
                        Text(
                            month.month.getDisplayName(JTextStyle.FULL_STANDALONE, Locale.getDefault()).replaceFirstChar { it.uppercase() } + " " + month.year,
                            GlanceModifier.defaultWeight().clickable(actionRunCallback<ChangeMonthAction>(actionParametersOf(WKeys.Delta to 0))),
                            style = TextStyle(color = theme.accentP, fontWeight = FontWeight.Bold, fontSize = (numSp + 3).sp, textAlign = TextAlign.Center),
                            maxLines = 1,
                        )
                        IconBtn(R.drawable.ic_chevron_right, "next", theme, actionRunCallback<ChangeMonthAction>(actionParametersOf(WKeys.Delta to 1)))
                    }
                    Row(GlanceModifier.fillMaxWidth().height(weekH)) {
                        for (i in 0 until 7) {
                            Text(
                                first.plus(i.toLong()).getDisplayName(JTextStyle.SHORT, Locale.getDefault()).take(if (roomy) 3 else 1),
                                GlanceModifier.defaultWeight(),
                                style = TextStyle(color = theme.mutedP, fontSize = (numSp * 0.7f).coerceAtLeast(9f).sp, textAlign = TextAlign.Center),
                                maxLines = 1,
                            )
                        }
                    }
                    for (r in 0 until 6) {
                        Row(GlanceModifier.fillMaxWidth().height(cellH)) {
                            for (c in 0 until 7) {
                                val d = start.plusDays((r * 7 + c).toLong())
                                val (pending, total) = counts[d] ?: (0 to 0)
                                val inMonth = d.month == month.month
                                val isToday = d == today
                                Box(
                                    GlanceModifier.defaultWeight().height(cellH).padding(1.dp)
                                        .clickable(actionStartActivity(Notifications.deepLinkIntent(context, DeepLink.TYPE_DAY, d.toEpochDay()))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        GlanceModifier.fillMaxSize()
                                            .background(if (isToday) ColorProvider(theme.accent.copy(alpha = 0.30f)) else ColorProvider(Color.Transparent))
                                            .cornerRadius(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "${d.dayOfMonth}",
                                            style = TextStyle(
                                                color = when {
                                                    !inMonth -> ColorProvider(theme.muted.copy(alpha = 0.4f))
                                                    d in holidays -> theme.dangerP
                                                    isToday -> theme.accentP
                                                    else -> theme.textP
                                                },
                                                fontSize = numSp.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                                textAlign = TextAlign.Center,
                                            ),
                                        )
                                        if (total > 0 && inMonth) Text(
                                            if (roomy) (if (pending > 0) "$pending" else "✓") else "•",
                                            style = TextStyle(
                                                color = if (pending > 0) theme.accentP else theme.mutedP,
                                                fontSize = (numSp * 0.7f).coerceAtLeast(9f).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class MonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthWidget()
}
