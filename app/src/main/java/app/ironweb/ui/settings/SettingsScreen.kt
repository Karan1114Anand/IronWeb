package app.ironweb.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.unit.DpSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ironweb.data.Settings
import app.ironweb.domain.Category
import app.ironweb.ui.TimeFormat
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.components.TimePickDialog
import app.ironweb.ui.components.categoryName
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.PlateShape
import app.ironweb.ui.theme.color
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/** Everything the content composable can ask for; defaults make previews and tests terse. */
data class SettingsActions(
    val onWeekStart: (DayOfWeek) -> Unit = {},
    val onUse24h: (Boolean) -> Unit = {},
    val onMultiplier: (Category, Double) -> Unit = { _, _ -> },
    val onDefaultLead: (Int) -> Unit = {},
    val onSummaryMinute: (Int) -> Unit = {},
    val onStreakCheckMinute: (Int) -> Unit = {},
    val onWeeklyBonusMax: (Int) -> Unit = {},
    val onSound: (Boolean) -> Unit = {},
    val onHaptics: (Boolean) -> Unit = {},
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
)

data class AboutInfo(val versionName: String, val versionCode: Long)

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    snackbar: SnackbarHostState,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dialog by vm.dialog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { vm.export { text -> BackupFiles.write(resolver, uri, text) } }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { vm.chooseImport { BackupFiles.read(resolver, uri) } }
    }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val about = remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            AboutInfo(info.versionName ?: "unknown", info.longVersionCode)
        }.getOrElse { AboutInfo("unknown", 0) }
    }

    SettingsContent(
        settings = settings,
        about = about,
        contentPadding = contentPadding,
        actions = SettingsActions(
            onWeekStart = vm::setWeekStart,
            onUse24h = vm::setUse24h,
            onMultiplier = vm::setMultiplier,
            onDefaultLead = vm::setDefaultLead,
            onSummaryMinute = vm::setSummaryMinute,
            onStreakCheckMinute = vm::setStreakCheckMinute,
            onWeeklyBonusMax = vm::setWeeklyBonusMax,
            onSound = vm::setSound,
            onHaptics = vm::setHaptics,
            onExport = { exportLauncher.launch(BackupFileName.forDate(LocalDate.now())) },
            onImport = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
        ),
    )
    BackupDialogs(dialog, onConfirm = vm::confirmImport, onDismiss = vm::dismissDialog)
}

@Composable
fun BackupDialogs(dialog: BackupDialog, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    when (dialog) {
        BackupDialog.None -> Unit
        is BackupDialog.ConfirmImport -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Replace all current data?") },
            text = { Text("This can't be undone.") },
            confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text("Replace") } },
            dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
        )
        is BackupDialog.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(dialog.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(dialog.message)
                    Spacer(Modifier.height(8.dp))
                    Text("Your data is unchanged.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") } },
        )
    }
}

private val Gutter = 16.dp
private val LeadOptions = listOf(5, 10, 15, 30, 60)

@Composable
fun SettingsContent(
    settings: Settings,
    about: AboutInfo,
    contentPadding: PaddingValues,
    actions: SettingsActions = SettingsActions(),
) {
    var picking by remember { mutableStateOf<TimeTarget?>(null) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = Gutter),
        ) {
            Text(
                "Settings",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier
                    .padding(top = 20.dp, bottom = 4.dp)
                    .semantics { heading() },
            )

            Section("Planning") {
                Label("Week starts on")
                Choices(
                    options = listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY),
                    selected = settings.weekStart,
                    label = { dayName(it) },
                    onSelect = actions.onWeekStart,
                    tag = "week-start",
                )
                Spacer(Modifier.height(16.dp))
                Label("Time format")
                Choices(
                    options = listOf(false, true),
                    selected = settings.use24h,
                    label = { if (it) "24-hour" else "12-hour" },
                    onSelect = actions.onUse24h,
                    tag = "time-format",
                )
            }

            Section("Reminders") {
                Label("Default reminder lead, in minutes")
                Choices(
                    options = LeadOptions,
                    selected = settings.defaultLeadMinutes,
                    label = { "$it" },
                    onSelect = actions.onDefaultLead,
                    tag = "lead",
                )
                Spacer(Modifier.height(8.dp))
                ValueRow(
                    title = "Daily summary",
                    value = TimeFormat.format(settings.summaryMinute, settings.use24h),
                    onClick = { picking = TimeTarget.Summary },
                    tag = "summary-time",
                )
                ValueRow(
                    title = "Streak check",
                    value = TimeFormat.format(settings.streakCheckMinute, settings.use24h),
                    onClick = { picking = TimeTarget.StreakCheck },
                    tag = "streak-time",
                )
            }

            Section("Gamification") {
                Hint("Higher values make that category worth more XP.")
                Category.entries.forEach { c ->
                    MultiplierRow(c, settings.multipliers[c] ?: 1.0, onCommit = { actions.onMultiplier(c, it) })
                }
                Spacer(Modifier.height(8.dp))
                BonusRow(settings.weeklyBonusMax, actions.onWeeklyBonusMax)
            }

            Section("Feedback") {
                SwitchRow("Sound", "Play a click when you complete a block.", settings.sound, actions.onSound)
                SwitchRow("Haptics", "Vibrate briefly when you complete a block.", settings.haptics, actions.onHaptics)
            }

            Section("Data") {
                Hint("A backup holds your blocks, history, badges and settings in one file.")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = actions.onExport,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Export backup") }
                    OutlinedButton(
                        onClick = actions.onImport,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Import backup") }
                }
            }

            Section("About") {
                Text("Ironweb ${about.versionName} (${about.versionCode})", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(4.dp))
                Text("Data stays on your device", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (picking) {
        TimeTarget.Summary -> TimePickDialog(
            title = "Daily summary time",
            initialMinute = settings.summaryMinute,
            is24h = settings.use24h,
            onDismiss = { picking = null },
            onPick = { actions.onSummaryMinute(it); picking = null },
        )
        TimeTarget.StreakCheck -> TimePickDialog(
            title = "Streak check time",
            initialMinute = settings.streakCheckMinute,
            is24h = settings.use24h,
            onDismiss = { picking = null },
            onPick = { actions.onStreakCheckMinute(it); picking = null },
        )
        null -> Unit
    }
}

private enum class TimeTarget { Summary, StreakCheck }

internal fun dayName(d: DayOfWeek) = when (d) {
    DayOfWeek.MONDAY -> "Monday"
    DayOfWeek.SUNDAY -> "Sunday"
    DayOfWeek.SATURDAY -> "Saturday"
    else -> d.name.lowercase().replaceFirstChar { it.uppercase() }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 28.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        content()
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A strip of mutually exclusive cells; the chosen one is filled, in the plate's cut-corner shape. */
@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, tag: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Surface(
                shape = PlateShape,
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(
                    if (on) 1.5.dp else 1.dp,
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(option) }),
            ) {
                Box(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(label(option), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit, tag: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = false, role = Role.Button, onClick = onClick)
            .testTag(tag),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, style = NumeralStyle.copy(fontSize = 18.sp, lineHeight = 24.sp), color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(4.dp))
        Icon(IronIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MultiplierRow(category: Category, value: Double, onCommit: (Double) -> Unit) {
    // Drag locally; the setting (and the XP recompute behind it) only changes when the finger lifts.
    var drag by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val interaction = remember { MutableInteractionSource() }
    val shown = SettingsMath.multiplier(drag.toDouble())
    val label = SettingsMath.multiplierLabel(shown)
    val name = categoryName(category)
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).categoryDot(category))
            Spacer(Modifier.width(8.dp))
            Text("$name XP", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(label, style = NumeralStyle.copy(fontSize = 18.sp, lineHeight = 24.sp), modifier = Modifier.testTag("mult-value-${category.name}"))
        }
        Slider(
            value = drag,
            onValueChange = { drag = SettingsMath.multiplier(it.toDouble()).toFloat() },
            onValueChangeFinished = { onCommit(SettingsMath.multiplier(drag.toDouble())) }, // live state: semantic/keyboard changes finish before recomposition
            valueRange = SettingsMath.MULTIPLIER_MIN.toFloat()..SettingsMath.MULTIPLIER_MAX.toFloat(),
            steps = 14,
            interactionSource = interaction,
            thumb = { SliderDefaults.Thumb(interaction, thumbSize = DpSize(8.dp, 48.dp)) },
            modifier = Modifier
                .height(48.dp)
                .testTag("mult-${category.name}")
                .semantics { stateDescription = "$name XP multiplier $label" },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun BonusRow(value: Int, onCommit: (Int) -> Unit) {
    var drag by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val interaction = remember { MutableInteractionSource() }
    val shown = SettingsMath.weeklyBonus(drag)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Weekly bonus, up to", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text("$shown XP", style = NumeralStyle.copy(fontSize = 18.sp, lineHeight = 24.sp), modifier = Modifier.testTag("bonus-value"))
        }
        Slider(
            value = drag,
            onValueChange = { drag = it },
            onValueChangeFinished = { onCommit(SettingsMath.weeklyBonus(drag)) },
            valueRange = 0f..SettingsMath.BONUS_MAX.toFloat(),
            interactionSource = interaction,
            thumb = { SliderDefaults.Thumb(interaction, thumbSize = DpSize(8.dp, 48.dp)) },
            modifier = Modifier
                .height(48.dp)
                .testTag("bonus")
                .semantics { stateDescription = "Weekly bonus up to $shown XP" },
        )
    }
}

private fun Modifier.categoryDot(c: Category): Modifier = this.then(
    Modifier.background(c.color(), androidx.compose.foundation.shape.CutCornerShape(topEnd = 4.dp)),
)
