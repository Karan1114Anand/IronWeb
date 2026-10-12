package app.ironweb.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.data.BlockItem
import app.ironweb.data.QuestState
import app.ironweb.domain.Quests
import app.ironweb.ui.components.Feedback
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.components.Plate
import app.ironweb.ui.components.TemperBar
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.Temper
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onOpenBlock: (blockId: Long, epochDay: Long) -> Unit,
    onAddBlock: (epochDay: Long) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    onOpenDay: (epochDay: Long) -> Unit = {},
    onOpenLinks: (blockId: Long, epochDay: Long) -> Unit = { _, _ -> },
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.onOpened() }
    val view = LocalView.current
    HomeContent(
        state = state,
        contentPadding = contentPadding,
        onToggle = { item ->
            if (!item.completed) Feedback.complete(view, state.haptics, state.sound)
            vm.setCompleted(item, !item.completed)
        },
        onOpen = { onOpenBlock(it.block.id, state.date.toEpochDay()) },
        onAdd = { onAddBlock(state.date.toEpochDay()) },
        onOpenDay = { onOpenDay(state.date.toEpochDay()) },
        onOpenLinks = { onOpenLinks(it.block.id, state.date.toEpochDay()) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeContent(
    state: HomeState,
    contentPadding: PaddingValues,
    onToggle: (BlockItem) -> Unit,
    onOpen: (BlockItem) -> Unit,
    onAdd: () -> Unit,
    onOpenDay: () -> Unit = {},
    onOpenLinks: (BlockItem) -> Unit = {},
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            contentPadding = contentPadding,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
        ) {
            item(key = "level") { LevelHeader(state) }
            if (state.loading) return@LazyColumn
            if (state.items.isEmpty()) {
                item(key = "empty") { EmptyDay(onAdd) }
                return@LazyColumn
            }
            if (state.quests.isNotEmpty()) item(key = "quests") { QuestList(state.quests) }
            item(key = "next") { NextSection(state, onToggle, onOpen, onOpenLinks) }
            item(key = "dayHeading") {
                SectionHeading(
                    "Today's blocks",
                    trailing = "${state.doneCount} of ${state.items.size} done",
                    modifier = Modifier.padding(top = 28.dp, bottom = 10.dp),
                )
            }
            items(state.items, key = { "block-${it.block.id}" }) { item ->
                Plate(
                    block = item,
                    is24h = state.is24h,
                    onToggle = { onToggle(item) },
                    onClick = { onOpen(item) },
                    onOpenLinks = { onOpenLinks(item) },
                    modifier = Modifier.padding(horizontal = Gutter, vertical = 5.dp),
                )
            }
            item(key = "add") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = Gutter, vertical = 16.dp),
                ) {
                    OutlinedButton(
                        onClick = onAdd,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(IronIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add block")
                    }
                    TextButton(onClick = onOpenDay, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(IronIcons.Clock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open timeline")
                    }
                }
            }
        }
    }
}

internal val Gutter = 16.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LevelHeader(state: HomeState) {
    val level = state.level
    val dateText = state.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    Column(Modifier.padding(start = Gutter, end = Gutter, top = 20.dp)) {
        Text(dateText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            level.title,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier
                .padding(top = 2.dp)
                .semantics { heading() },
        )
        Spacer(Modifier.height(14.dp))
        TemperBar(level.fraction, height = 12.dp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Level ${level.level}", style = NumeralStyle.copy(fontSize = 15.sp, lineHeight = 20.sp))
            Spacer(Modifier.weight(1f))
            Text(
                "${level.xpIntoLevel} of ${level.xpForNext} XP",
                style = NumeralStyle.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))
        // FlowRow: at 200% font on 360dp the week average wraps below the streak instead of breaking.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    IronIcons.Flame,
                    contentDescription = null,
                    tint = if (state.streak > 0) Temper.Bronze else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    when (state.streak) {
                        0 -> "No streak yet"
                        1 -> "1 day streak"
                        else -> "${state.streak} day streak"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                "${(state.weekAverage * 100).roundToInt()}% this week",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun SectionHeading(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                .semantics { heading() },
        )
        if (trailing != null) {
            Text(
                trailing,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .alignByBaseline(),
                style = NumeralStyle.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun QuestList(quests: List<QuestState>) {
    Column(Modifier.padding(top = 28.dp)) {
        SectionHeading("Quests", trailing = "+${Quests.ALL_DONE_BONUS_XP} XP for all three")
        Spacer(Modifier.height(4.dp))
        quests.forEach { QuestRow(it) }
    }
}

@Composable
private fun QuestRow(q: QuestState) {
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.outline
    val fill = MaterialTheme.colorScheme.primary
    val onFill = MaterialTheme.colorScheme.onPrimary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = Gutter)
            .semantics(mergeDescendants = true) { stateDescription = if (q.done) "Done" else "Not done" },
    ) {
        Canvas(Modifier.size(20.dp)) {
            val s = size.width
            val cut = s * 0.28f
            val box = Path().apply {
                moveTo(0f, 0f); lineTo(s - cut, 0f); lineTo(s, cut); lineTo(s, s); lineTo(0f, s); close()
            }
            if (q.done) {
                drawPath(box, fill)
                drawPath(
                    Path().apply {
                        moveTo(s * 0.24f, s * 0.53f); lineTo(s * 0.43f, s * 0.71f); lineTo(s * 0.77f, s * 0.33f)
                    },
                    onFill,
                    style = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            } else {
                drawPath(box, muted, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(
            QuestText.title(q.quest),
            style = MaterialTheme.typography.bodyLarge,
            color = if (q.done) MaterialTheme.colorScheme.onSurfaceVariant else ink,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            QuestText.progress(q),
            style = NumeralStyle.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NextSection(
    state: HomeState,
    onToggle: (BlockItem) -> Unit,
    onOpen: (BlockItem) -> Unit,
    onOpenLinks: (BlockItem) -> Unit,
) {
    val next = state.nextUp
    Column(Modifier.padding(top = 24.dp)) {
        SectionHeading(
            "Next",
            trailing = next?.let { QuestText.nextLabel(it.inProgress, it.minutes) },
        )
        Spacer(Modifier.height(10.dp))
        if (next == null) {
            Text(
                if (state.doneCount == state.items.size) "Every block is done. Good work today." else "Nothing else starts today.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Gutter),
            )
        } else {
            Plate(
                block = next.item,
                is24h = state.is24h,
                onToggle = { onToggle(next.item) },
                onClick = { onOpen(next.item) },
                onOpenLinks = { onOpenLinks(next.item) },
                modifier = Modifier.padding(horizontal = Gutter),
            )
        }
    }
}

@Composable
private fun EmptyDay(onAdd: () -> Unit) {
    Column(Modifier.padding(start = Gutter, end = Gutter, top = 40.dp)) {
        Text(
            "Nothing planned today. Add a block to start earning XP.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAdd, shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(IronIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add block")
        }
    }
}
