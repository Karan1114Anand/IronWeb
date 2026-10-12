package app.ironweb.ui.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.domain.BadgeKey
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.components.TemperBar
import app.ironweb.ui.home.Gutter
import app.ironweb.ui.home.QuestList
import app.ironweb.ui.home.SectionHeading
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import app.ironweb.ui.theme.Temper
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    vm: ProgressViewModel,
    contentPadding: PaddingValues = PaddingValues(),
    onOpenToday: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    ProgressContent(state, contentPadding, onOpenToday)
}

@Composable
fun ProgressContent(
    state: ProgressState,
    contentPadding: PaddingValues,
    onOpenToday: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            contentPadding = contentPadding,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
        ) {
            item(key = "header") { ProgressHeader(state) }
            if (state.loading) return@LazyColumn
            if (state.totalXp == 0 && state.earnedCount == 0) item(key = "invite") { Invitation(onOpenToday) }
            if (state.quests.isNotEmpty()) item(key = "quests") { QuestList(state.quests) }
            item(key = "badges") { BadgeSection(state.badgeDates) }
            item(key = "end") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressHeader(state: ProgressState) {
    val level = state.level
    Column(Modifier.padding(start = Gutter, end = Gutter, top = 20.dp)) {
        Text(
            level.title,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(14.dp))
        TemperBar(level.fraction, height = 12.dp)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Level ${level.level}", style = NumeralStyle.copy(fontSize = 15.sp, lineHeight = 20.sp))
            Text(
                ProgressText.toNextTitle(level),
                style = NumeralStyle.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat("Total XP", "${state.totalXp}", Modifier.weight(1f).testTag("stat-xp"))
            Stat("Week average", "${(state.weekAverage * 100).roundToInt()}%", Modifier.weight(1f).testTag("stat-week"))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat("Streak", ProgressText.streak(state.streak), Modifier.weight(1f).testTag("stat-streak"), flame = state.streak > 0)
            Stat(
                "Best streak",
                if (state.bestStreak == 0) "None yet" else ProgressText.streak(state.bestStreak),
                Modifier.weight(1f).testTag("stat-best"),
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier, flame: Boolean = false) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (flame) {
                Icon(IronIcons.Flame, contentDescription = null, tint = Temper.Bronze, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(value, style = NumeralStyle.copy(fontSize = 24.sp, lineHeight = 30.sp))
        }
    }
}

@Composable
private fun Invitation(onOpenToday: () -> Unit) {
    Column(Modifier.padding(start = Gutter, end = Gutter, top = 28.dp)) {
        Text(
            "No XP yet. Complete a block today to start your first streak and earn your first badge.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenToday, shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Go to today")
        }
    }
}

@Composable
fun BadgeSection(dates: Map<BadgeKey, LocalDate>, locale: Locale = Locale.getDefault()) {
    Column(Modifier.padding(top = 32.dp)) {
        SectionHeading("Badges", trailing = "${dates.size} of ${BadgeKey.entries.size}")
        Spacer(Modifier.height(12.dp))
        BadgeGrid(dates, locale, Modifier.padding(horizontal = Gutter))
    }
}

/** Two columns on phones, four once the content is wide enough. */
@Composable
fun BadgeGrid(dates: Map<BadgeKey, LocalDate>, locale: Locale = Locale.getDefault(), modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 640.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BadgeKey.entries.chunked(columns).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                ) {
                    row.forEach { key ->
                        BadgeCard(key, dates[key], locale, Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

internal fun badgeIcon(key: BadgeKey): ImageVector = when (key) {
    BadgeKey.FIRST_BLOCK -> IronIcons.BadgeFirstBlock
    BadgeKey.STREAK_7 -> IronIcons.BadgeStreak
    BadgeKey.WEEK_30_BLOCKS -> IronIcons.BadgeWeek
    BadgeKey.VIDEOS_10 -> IronIcons.BadgeVideo
}

/** One Temper stop per badge, so the set reads as a heated strip of steel. */
internal fun badgeColor(key: BadgeKey): Color = when (key) {
    BadgeKey.FIRST_BLOCK -> Temper.Straw
    BadgeKey.STREAK_7 -> Temper.Bronze
    BadgeKey.WEEK_30_BLOCKS -> Temper.Violet
    BadgeKey.VIDEOS_10 -> Temper.Blue
}

@Composable
private fun BadgeCard(key: BadgeKey, unlocked: LocalDate?, locale: Locale, modifier: Modifier = Modifier) {
    val name = ProgressText.badgeName(key)
    val earned = unlocked != null
    val temper = badgeColor(key)
    val description = if (earned) {
        "$name badge. ${ProgressText.unlockedOn(unlocked!!, locale)}"
    } else {
        "$name badge, locked. ${ProgressText.badgeHint(key)}"
    }
    Surface(
        shape = PlateShape,
        color = if (earned) temper.copy(alpha = 0.16f) else Color.Transparent,
        border = BorderStroke(if (earned) 1.5.dp else 1.dp, if (earned) temper else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(
                badgeIcon(key),
                contentDescription = null,
                tint = if (earned) temper else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                color = if (earned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            if (earned) {
                Text(
                    ProgressText.unlockedOn(unlocked!!, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("Locked", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    ProgressText.badgeHint(key),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
