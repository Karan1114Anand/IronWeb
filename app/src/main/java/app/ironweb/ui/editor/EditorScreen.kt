package app.ironweb.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CutCornerShape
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.RecurrenceType
import app.ironweb.ui.TimeFormat
import app.ironweb.ui.components.DatePickDialog
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.components.TimePickDialog
import app.ironweb.ui.links.LinkPreviewLine
import app.ironweb.ui.components.categoryName
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import app.ironweb.ui.theme.Temper
import app.ironweb.ui.theme.color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object EditorTags {
    const val TITLE = "editor-title"
}

private val LeadChoices = listOf(5, 10, 15, 30, 60)

/** Full editor bound to [vm]: unsaved-changes confirmation on back/cancel, delete confirmation. */
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    BackHandler(enabled = state.dirty && !state.closed) { confirmDiscard = true }
    val cancel = { if (state.dirty) confirmDiscard = true else onClose() }

    when {
        state.loading -> Box(modifier.fillMaxSize())
        state.missing -> Column(
            modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(16.dp),
        ) {
            Text("This block no longer exists on this day.", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onClose, shape = MaterialTheme.shapes.small) { Text("Close") }
        }
        else -> EditorContent(
            form = state.form,
            onChange = vm::update,
            isNew = state.isNew,
            is24h = state.is24h,
            defaultLead = state.defaultLead,
            repeatStart = state.repeatStart,
            others = state.others,
            onSave = vm::save,
            onCancel = cancel,
            onDelete = if (state.isNew) null else ({ confirmDelete = true }),
            saving = state.saving,
            error = state.error,
            modifier = modifier,
            contentPadding = contentPadding,
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits to this block haven't been saved.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; onClose() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (confirmDelete) {
        val f = state.original
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${f.title}?") },
            text = { Text(deleteText(f.repeat != RecurrenceType.NONE)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

fun deleteText(recurring: Boolean): String =
    if (recurring) "Removes it from today onward, on every day it repeats. Past completions stay in your history."
    else "Removes this block. Past completions stay in your history."

/** Stateless editor form: errors are derived from [form] with [EditorValidation]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorContent(
    form: EditorForm,
    onChange: (EditorForm) -> Unit,
    isNew: Boolean,
    is24h: Boolean,
    defaultLead: Int,
    repeatStart: LocalDate,
    others: List<Block>,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
    error: String? = null,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var titleTouched by rememberSaveable { mutableStateOf(!isNew) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val errors = form.errors(repeatStart)
    val titleError = EditorValidation.TITLE_BLANK in errors && titleTouched
    val timeErrors = form.timeErrors()
    val repeatError = EditorValidation.validateRepeatEnd(repeatStart, form.repeatEnd.takeIf { form.repeat != RecurrenceType.NONE })
    val overlap = EditorValidation.overlapWarning(form.start, form.end, others, is24h)
    val canSave = errors.isEmpty() && !saving

    Column(
        modifier
            .fillMaxSize()
            .padding(contentPadding)
            .imePadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = 4.dp, end = 16.dp),
        ) {
            IconButton(onClick = onCancel) { Icon(IronIcons.Close, contentDescription = "Cancel") }
            Text(
                if (isNew) "New block" else "Edit block",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
                    .semantics { heading() },
            )
            Button(onClick = onSave, enabled = canSave, shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Save")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            OutlinedTextField(
                value = form.title,
                onValueChange = { titleTouched = true; onChange(form.copy(title = it)) },
                label = { Text("Title") },
                singleLine = true,
                isError = titleError,
                supportingText = if (titleError) ({ Text(EditorValidation.TITLE_BLANK) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(EditorTags.TITLE),
            )

            SectionLabel("Time")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TimeTile("Starts", form.start, is24h, error = timeErrors.isNotEmpty(), modifier = Modifier.weight(1f)) { picking = "start" }
                TimeTile("Ends", form.end, is24h, error = timeErrors.isNotEmpty(), modifier = Modifier.weight(1f)) { picking = "end" }
            }
            if (timeErrors.isEmpty()) {
                Text(
                    TimeFormat.duration(form.end - form.start),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            timeErrors.forEach { ErrorLine(it) }
            if (overlap != null && timeErrors.isEmpty()) {
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(IronIcons.Warning, contentDescription = null, tint = Temper.Bronze, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(overlap, style = MaterialTheme.typography.bodyMedium)
                }
            }

            SectionLabel("Category")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { c ->
                    val selected = form.category == c
                    FilterChip(
                        selected = selected,
                        onClick = { onChange(form.copy(category = c)) },
                        label = { Text(categoryName(c)) },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .background(c.color(), CutCornerShape(topEnd = 4.dp)),
                            )
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.color().copy(alpha = 0.18f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = c.color(),
                            selectedBorderWidth = 1.5.dp,
                        ),
                    )
                }
            }

            SectionLabel("Repeats")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecurrenceType.entries.forEach { r ->
                    ChoiceChip(repeatLabel(r), form.repeat == r) { onChange(form.copy(repeat = r)) }
                }
            }
            if (form.repeat != RecurrenceType.NONE) {
                if (form.repeat == RecurrenceType.WEEKLY) {
                    Text(
                        "Repeats on ${repeatStart.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}s.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { picking = "repeatEnd" },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(IronIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            form.repeatEnd?.let { "Ends ${it.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))}" }
                                ?: "Never ends",
                        )
                    }
                    if (form.repeatEnd != null) {
                        TextButton(onClick = { onChange(form.copy(repeatEnd = null)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Remove end date")
                        }
                    }
                }
                repeatError?.let { ErrorLine(it) }
            }

            SectionLabel("Reminder before start")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("Use default ($defaultLead min)", form.lead == null) { onChange(form.copy(lead = null)) }
                LeadChoices.forEach { m ->
                    ChoiceChip("$m min", form.lead == m) { onChange(form.copy(lead = m)) }
                }
            }

            SectionLabel("Notes")
            OutlinedTextField(
                value = form.notes,
                onValueChange = { onChange(form.copy(notes = it)) },
                placeholder = { Text("Anything to remember for this block") },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel("Links")
            form.links.forEachIndexed { i, link ->
                LinkEditorRow(
                    link = link,
                    number = i + 1,
                    onChange = { new -> onChange(form.copy(links = form.links.map { if (it.key == link.key) new else it })) },
                    onRemove = { onChange(form.copy(links = form.links.filter { it.key != link.key })) },
                )
            }
            TextButton(onClick = { onChange(form.withLink()) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(IronIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add link")
            }

            error?.let { ErrorLine(it) }
            if (onDelete != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onDelete,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(IronIcons.Trash, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete block")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (picking) {
        "start" -> TimePickDialog(
            title = "Start time",
            initialMinute = form.start,
            is24h = is24h,
            onDismiss = { picking = null },
            onPick = { m ->
                picking = null
                // Moving the start keeps the duration when it still fits the day.
                val duration = (form.end - form.start).takeIf { it > 0 } ?: 60
                onChange(form.copy(start = m, end = minOf(m + duration, 1440)))
            },
        )
        "end" -> TimePickDialog(
            title = "End time",
            initialMinute = form.end,
            is24h = is24h,
            allowEndOfDay = true,
            onDismiss = { picking = null },
            onPick = { m -> picking = null; onChange(form.copy(end = if (m == 0) 1440 else m)) },
        )
        "repeatEnd" -> DatePickDialog(
            initial = form.repeatEnd ?: repeatStart.plusWeeks(4),
            notBefore = repeatStart,
            onDismiss = { picking = null },
            onPick = { d -> picking = null; onChange(form.copy(repeatEnd = d)) },
        )
    }
}

fun repeatLabel(r: RecurrenceType) = when (r) {
    RecurrenceType.NONE -> "Does not repeat"
    RecurrenceType.DAILY -> "Every day"
    RecurrenceType.WEEKDAYS -> "Weekdays"
    RecurrenceType.WEEKLY -> "Every week"
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(top = 14.dp)
            .semantics { heading() },
    )
}

@Composable
private fun ErrorLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = MaterialTheme.shapes.small,
    )
}

/** A chamfered tile with the time in large tabular numerals; tapping opens the time picker. */
@Composable
private fun TimeTile(label: String, minute: Int, is24h: Boolean, error: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val value = TimeFormat.format(minute, is24h)
    Surface(
        shape = PlateShape,
        color = colors.surface,
        border = BorderStroke(if (error) 1.5.dp else 1.dp, if (error) colors.error else colors.outline),
        modifier = modifier
            .clickable(onClickLabel = "Change $label time".lowercase().replaceFirstChar { it.uppercase() }, onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "$label at $value"
            },
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
            Text(
                value,
                style = NumeralStyle.copy(fontSize = 28.sp, lineHeight = 34.sp),
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun LinkEditorRow(link: LinkRow, number: Int, onChange: (LinkRow) -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = link.url,
                onValueChange = { onChange(link.copy(url = it)) },
                label = { Text("Link $number URL") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
            LinkPreviewLine(link.url)
            OutlinedTextField(
                value = link.title,
                onValueChange = { onChange(link.copy(title = it)) },
                label = { Text("Title (optional)") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.padding(top = 6.dp)) {
            Icon(IronIcons.Trash, contentDescription = "Remove link $number")
        }
    }
    Spacer(Modifier.height(6.dp))
}
