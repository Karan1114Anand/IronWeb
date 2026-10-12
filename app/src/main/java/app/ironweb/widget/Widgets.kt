package app.ironweb.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.ironweb.IronwebApp
import app.ironweb.MainActivity
import app.ironweb.ui.TimeFormat
import app.ironweb.data.DayState
import app.ironweb.ui.home.NextBlock
import app.ironweb.ui.theme.Temper
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

// Theme-like constants copied from ui/theme/Color.kt (Glance cannot read the Compose theme).
private val Iron = Color(0xFF12161B)
private val FrostText = Color(0xFFE6EAEE)
private val Muted = Color(0xFF8FB1E6)
private val Verdigris = Color(0xFF2E9A8C)

private fun style(c: Color, size: Int, bold: Boolean = false) =
    TextStyle(color = ColorProvider(c), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

private fun openDay(context: Context) = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
)

private fun nowMinute(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

private suspend fun today(context: Context): DayState {
    val repo = (context.applicationContext as IronwebApp).container.repository
    val d = LocalDate.now()
    runCatching { repo.ensureQuests(d) }
    return repo.observeDay(d).first()
}

class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 110.dp), DpSize(250.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val day = today(context)
        val now = nowMinute()
        val next = NextBlock.select(day.items, now)
        val later = day.items.filter { !it.completed && it.block.startMinute > now && it != next?.item }
            .sortedBy { it.block.startMinute }.take(3)
        provideContent {
            val wide = LocalSize.current.width >= 250.dp
            Column(
                GlanceModifier.fillMaxSize().background(Iron).cornerRadius(16.dp).padding(12.dp).clickable(openDay(context)),
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Today", GlanceModifier.defaultWeight(), style = style(Muted, 12))
                    Text("Quests ${WidgetMath.questProgress(day.quests)}", style = style(Muted, 12))
                }
                Spacer(GlanceModifier.height(6.dp))
                if (next == null) {
                    Text(WidgetMath.EMPTY, style = style(FrostText, 15, bold = true))
                } else {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(GlanceModifier.defaultWeight()) {
                            Text(next.item.block.title, style = style(FrostText, 16, bold = true), maxLines = 2)
                            Text(WidgetMath.remainingText(next.inProgress, next.minutes), style = style(Muted, 13))
                        }
                        Text(
                            "  ✓  ",
                            GlanceModifier.background(Verdigris).cornerRadius(20.dp).padding(8.dp)
                                .clickable(actionRunCallback<CompleteNextAction>()),
                            style = style(FrostText, 16, bold = true),
                        )
                    }
                    if (wide) {
                        Spacer(GlanceModifier.height(6.dp))
                        later.forEach {
                            Text("${TimeFormat.format(it.block.startMinute, true)}  ${it.block.title}", style = style(FrostText, 12), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Marks the widget's current next block done for today. */
class CompleteNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = (context.applicationContext as IronwebApp).container.repository
        val day = repo.observeDay(LocalDate.now()).first()
        val next = NextBlock.select(day.items, nowMinute()) ?: return
        try {
            repo.setCompleted(next.item.block.id, day.date, true)
        } catch (_: IllegalArgumentException) {
            // e.g. an upcoming block that has not started yet on a later date; nothing to do
        }
        WidgetUpdater.refreshAll(context)
    }
}

class StreakWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val totals = (context.applicationContext as IronwebApp).container.repository.observeTotals().first()
        provideContent {
            Column(GlanceModifier.fillMaxSize().background(Iron).cornerRadius(16.dp).padding(10.dp).clickable(openDay(context))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔥 ${totals.streak}", style = style(FrostText, 18, bold = true))
                    Spacer(GlanceModifier.width(8.dp))
                    Text("Lv ${totals.level.level} ${totals.level.title}", style = style(Muted, 12), maxLines = 1)
                }
                Spacer(GlanceModifier.height(6.dp))
                LinearProgressIndicator(
                    progress = totals.level.fraction,
                    modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                    color = ColorProvider(Temper.at(totals.level.fraction)),
                    backgroundColor = ColorProvider(Color(0xFF1E252D)),
                )
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = TodayWidget() }
class StreakWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = StreakWidget() }

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        runCatching { TodayWidget().updateAll(context) }
        runCatching { StreakWidget().updateAll(context) }
    }

    fun schedulePeriodic(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "widget_refresh", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES).build(),
        )
    }
}

class WidgetRefreshWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result { WidgetUpdater.refreshAll(applicationContext); return Result.success() }
}
