package app.ironweb.ui.day

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.ironweb.IronwebApp
import app.ironweb.data.BlockItem
import app.ironweb.domain.RecurrenceType
import app.ironweb.ui.TimeFormat
import app.ironweb.ui.components.Feedback
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.components.TemperBar
import app.ironweb.ui.components.TimePickDialog
import app.ironweb.ui.editor.EditorScreen
import app.ironweb.ui.editor.EditorValidation
import app.ironweb.ui.editor.EditorViewModel
import app.ironweb.ui.editor.deleteText
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

const val MOVES_SERIES = "Moves every day this block repeats."

private data class PendingMove(val blockId: Long, val start: Int, val end: Int)

/**
 * What the right pane shows on tablets: an existing block (start null) or a new one at [start].
 * [openId] is unique per open, so every open gets a fresh editor (never a closed or stale one).
 */
internal data class PaneTarget(val blockId: Long, val start: Int?, val openId: Int)

@Composable
fun DayScreen(
    vm: DayViewModel,
    onOpenEditor: (blockId: Long, epochDay: Long, startMinute: Int?) -> Unit,
    onBack: (() -> Unit)?,
    contentPadding: PaddingValues = PaddingValues(),
    onOpenLinks: (blockId: Long, epochDay: Long) -> Unit = { _, _ -> },
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val twoPane = windowWidth >= 600.dp
    var pane by remember { mutableStateOf<PaneTarget?>(null) }
    var opens by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.date) { pane = null }

    var pendingMove by remember { mutableStateOf<PendingMove?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var rescheduleId by rememberSaveable { mutableStateOf<Long?>(null) }

    fun item(id: Long): BlockItem? = state.items.firstOrNull { it.block.id == id }
    val open: (Long) -> Unit = { id ->
        if (twoPane) pane = PaneTarget(id, null, ++opens) else onOpenEditor(id, state.date.toEpochDay(), null)
    }
    val add: (Int?) -> Unit = { minute ->
        if (twoPane) pane = PaneTarget(0, minute, ++opens) else onOpenEditor(0, state.date.toEpochDay(), minute)
    }
    val move: (Long, Int, Int) -> Unit = { id, s, e ->
        val recurring = item(id)?.block?.recurrence?.type?.let { it != RecurrenceType.NONE } ?: false
        if (recurring) pendingMove = PendingMove(id, s, e) else vm.move(id, s, e)
    }

    val layoutDir = LocalLayoutDirection.current
    Box(
        Modifier
            .fillMaxSize()
            .padding(
                start = contentPadding.calculateStartPadding(layoutDir),
                end = contentPadding.calculateEndPadding(layoutDir),
                top = contentPadding.calculateTopPadding(),
            ),
    ) {
        Row(Modifier.fillMaxSize()) {
            DayPane(
                state = state,
                twoPane = twoPane,
                selectedId = pane?.blockId?.takeIf { it != 0L },
                onBack = onBack,
                onToggle = { id -> if (vm.toggle(id)) Feedback.complete(view, state.haptics, state.sound) },
                onOpen = open,
                onAdd = add,
                onMove = move,
                onDuplicate = vm::duplicate,
                onDelete = { deleteId = it },
                onReschedule = { rescheduleId = it },
                onOpenLinks = { onOpenLinks(it, state.date.toEpochDay()) },
                onPrev = vm::previousDay,
                onNext = vm::nextDay,
                onToday = { vm.goTo(state.today) },
                bottomPadding = contentPadding.calculateBottomPadding(),
                modifier = if (twoPane) Modifier.weight(1f).widthIn(max = 560.dp) else Modifier.fillMaxSize(),
            )
            if (twoPane) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .padding(bottom = contentPadding.calculateBottomPadding()),
                ) {
                    val app = LocalContext.current.applicationContext as IronwebApp
                    val day = state.date
                    EditorPane(
                        target = pane,
                        newEditor = { t ->
                            EditorViewModel(app.container.repository, app.container.settingsStore.settings, t.blockId, day, t.start)
                        },
                        onClose = { pane = null },
                        onAdd = { add(null) },
                    )
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }

    pendingMove?.let { m ->
        val b = item(m.blockId)?.block
        AlertDialog(
            onDismissRequest = { pendingMove = null },
            title = { Text("Move ${b?.title ?: "block"} to ${TimeFormat.range(m.start, m.end, state.is24h)}?") },
            text = { Text(MOVES_SERIES) },
            confirmButton = { TextButton(onClick = { pendingMove = null; vm.move(m.blockId, m.start, m.end) }) { Text("Move") } },
            dismissButton = { TextButton(onClick = { pendingMove = null }) { Text("Cancel") } },
        )
    }
    deleteId?.let { id ->
        val b = item(id)?.block
        if (b == null) { deleteId = null; return@let }
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Delete ${b.title}?") },
            text = { Text(deleteText(b.recurrence.type != RecurrenceType.NONE)) },
            confirmButton = { TextButton(onClick = { deleteId = null; if (pane?.blockId == id) pane = null; vm.delete(id) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Cancel") } },
        )
    }
    rescheduleId?.let { id ->
        val it = item(id)
        if (it == null) { rescheduleId = null; return@let }
        RescheduleDialog(
            item = it,
            is24h = state.is24h,
            onDismiss = { rescheduleId = null },
            onConfirm = { s, e -> rescheduleId = null; vm.move(id, s, e) },
        )
    }
}

@Composable
private fun DayPane(
    state: DayUiState,
    twoPane: Boolean,
    selectedId: Long?,
    onBack: (() -> Unit)?,
    onToggle: (Long) -> Unit,
    onOpen: (Long) -> Unit,
    onAdd: (Int?) -> Unit,
    onMove: (Long, Int, Int) -> Unit,
    onDuplicate: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onReschedule: (Long) -> Unit,
    onOpenLinks: (Long) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current.density
    // Scroll to the first block (or now, on today) once per date.
    LaunchedEffect(state.date, state.loading) {
        if (state.loading) return@LaunchedEffect
        val first = state.items.minOfOrNull { it.block.startMinute }
        val now = state.nowMinute?.takeIf { it >= FIRST_HOUR * 60 }
        val anchor = listOfNotNull(first, now).minOrNull() ?: (8 * 60)
        scroll.scrollTo(timelineOffsetPx((anchor - 45).coerceAtLeast(0), density))
    }
    Column(modifier) {
        DayHeader(state, onBack, onPrev, onNext, onToday, onAdd = { onAdd(null) })
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (!state.loading && state.items.isEmpty()) EmptyDay(state.isFuture, onAdd = { onAdd(null) })
        Timeline(
            items = state.items,
            is24h = state.is24h,
            onToggle = onToggle,
            onOpen = onOpen,
            onMove = onMove,
            nowMinute = state.nowMinute,
            canComplete = !state.isFuture,
            selectedId = selectedId,
            onDuplicate = onDuplicate,
            onDelete = onDelete,
            onReschedule = onReschedule,
            onOpenLinks = onOpenLinks,
            onAddAt = { onAdd(it) },
            scrollState = scroll,
            haptics = state.haptics,
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

private fun relativeLabel(date: LocalDate, today: LocalDate): String? = when (date) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    today.minusDays(1) -> "Yesterday"
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayHeader(
    state: DayUiState,
    onBack: (() -> Unit)?,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onAdd: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val locale = Locale.getDefault()
    val date = state.date
    val relative = relativeLabel(date, state.today)
    Column(Modifier.padding(top = 6.dp, bottom = 10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = if (onBack != null) 4.dp else 16.dp, end = 4.dp),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(IronIcons.Back, contentDescription = "Back") }
                Spacer(Modifier.width(2.dp))
            }
            Text(
                date.dayOfMonth.toString(),
                style = NumeralStyle.copy(fontSize = 40.sp, lineHeight = 44.sp),
                modifier = Modifier.clearAndSetSemantics { },
            )
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        heading()
                        contentDescription = listOfNotNull(
                            relative,
                            date.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale)),
                        ).joinToString(", ")
                    },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (relative != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            relative,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isToday) colors.onPrimary else colors.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier
                                .background(if (state.isToday) colors.primary else colors.surfaceContainerHigh, PlateShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    date.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onPrev) { Icon(IronIcons.ChevronLeft, contentDescription = "Previous day") }
            IconButton(onClick = onNext) { Icon(IronIcons.ChevronRight, contentDescription = "Next day") }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            maxItemsInEachRow = 3,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .widthIn(min = 120.dp),
            ) {
                val p = state.progress
                when {
                    state.items.isEmpty() -> Unit
                    state.isFuture -> Text(
                        "$FUTURE_DAY_REASON.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    else -> {
                        Text(
                            "${p.completed} of ${p.scheduled} done",
                            style = NumeralStyle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        TemperBar(if (p.scheduled == 0) 0f else p.completed.toFloat() / p.scheduled, height = 6.dp)
                    }
                }
            }
            if (!state.isToday) {
                OutlinedButton(
                    onClick = onToday,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Today") }
            }
            Button(
                onClick = onAdd,
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(IronIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add")
            }
        }
    }
}

@Composable
private fun EmptyDay(future: Boolean, onAdd: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            if (future) "Nothing planned yet. Tap an hour below or add a block."
            else "Nothing planned for this day. Tap an hour below or add a block.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onAdd, shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(IronIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add block")
        }
    }
}

@Composable
private fun PanePrompt(onAdd: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
    ) {
        Text(
            "Select a block to edit it, or tap an hour to add one.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onAdd, shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(IronIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add block")
        }
    }
}

/** Tap-to-reschedule: start and end pickers for one block, validated like the editor. */
@Composable
private fun RescheduleDialog(item: BlockItem, is24h: Boolean, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val b = item.block
    var start by rememberSaveable { mutableStateOf(b.startMinute) }
    var end by rememberSaveable { mutableStateOf(b.endMinute) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val errors = EditorValidation.validate(b.title, start, end)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change time") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(b.title, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { picking = "start" },
                        shape = PlateShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    ) { Text("Starts ${TimeFormat.format(start, is24h)}", style = NumeralStyle.copy(fontSize = 15.sp)) }
                    OutlinedButton(
                        onClick = { picking = "end" },
                        shape = PlateShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                    ) { Text("Ends ${TimeFormat.format(end, is24h)}", style = NumeralStyle.copy(fontSize = 15.sp)) }
                }
                errors.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                if (b.recurrence.type != RecurrenceType.NONE) {
                    Text(MOVES_SERIES, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = errors.isEmpty() && (start != b.startMinute || end != b.endMinute),
                onClick = { onConfirm(start, end) },
            ) { Text("Move") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    when (picking) {
        "start" -> TimePickDialog("Start time", start, is24h, onDismiss = { picking = null }, onPick = { m ->
            picking = null
            val d = end - start
            start = m
            end = if (d > 0) minOf(m + d, 1440) else end
        })
        "end" -> TimePickDialog("End time", end, is24h, onDismiss = { picking = null }, allowEndOfDay = true, onPick = { m ->
            picking = null
            end = if (m == 0) 1440 else m
        })
    }
}

/**
 * The tablet editor pane. Each [PaneTarget.openId] gets its own ViewModelStore, cleared when that
 * open ends, so a saved, deleted or cancelled editor is never reused.
 */
@Composable
internal fun EditorPane(
    target: PaneTarget?,
    newEditor: (PaneTarget) -> EditorViewModel,
    onClose: () -> Unit,
    onAdd: () -> Unit,
) {
    if (target == null) {
        PanePrompt(onAdd = onAdd)
        return
    }
    key(target.openId) {
        val owner = remember {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
        DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
        val vm: EditorViewModel = viewModel(
            viewModelStoreOwner = owner,
            factory = viewModelFactory { initializer { newEditor(target) } },
        )
        EditorScreen(vm = vm, onClose = onClose)
    }
}
