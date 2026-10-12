package app.ironweb.ui.links

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ironweb.data.db.LinkEntity
import app.ironweb.domain.YouTubeRef
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.theme.NumeralStyle
import app.ironweb.ui.theme.Temper
import kotlinx.coroutines.delay

object LinkTags {
    const val NOTE = "link-note"
    const val FINISHED = "link-finished"
}

/** How long typing in "Where I stopped" waits before the note is saved. */
const val NOTE_DEBOUNCE_MS = 800L

/**
 * One link of a block. Web links offer only "Open in browser" (never an in-app WebView); YouTube links
 * offer "Play" (embedded player) plus "Open in YouTube". A stored link that fails [LinkResolver] shows
 * "This link can't be opened" with Remove and is never opened.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkCard(
    link: LinkEntity,
    onOpen: (url: String) -> Unit,
    onPlay: (YouTubeRef) -> Unit,
    onNoteChange: (String) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolved = remember(link.url) { LinkResolver.resolve(link.url) }
    val colors = MaterialTheme.colorScheme
    val invalid = resolved is ResolvedLink.Invalid
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        border = BorderStroke(1.dp, if (invalid) colors.error.copy(alpha = 0.6f) else colors.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                KindTile(resolved)
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) { },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            LinkLabels.title(link.title, resolved),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .semantics { heading() },
                        )
                        if (link.finishedDate != null) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                IronIcons.Check,
                                contentDescription = "Finished",
                                tint = Temper.Blue,
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag(LinkTags.FINISHED),
                            )
                        }
                    }
                    val title = LinkLabels.title(link.title, resolved)
                    val source = LinkLabels.source(link.url, resolved)
                    // A web link without its own title already shows the domain as the title.
                    if (source != title) Text(
                        source,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (resolved is ResolvedLink.YouTube) {
                        LinkLabels.resumeHint(link.lastPositionSec)?.let {
                            Text(
                                it,
                                style = NumeralStyle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                color = colors.primary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            when (resolved) {
                is ResolvedLink.Invalid -> {
                    Text(LinkLabels.UNUSABLE, style = MaterialTheme.typography.bodyMedium, color = colors.error)
                    Text(LinkLabels.invalidDetail(resolved), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(IronIcons.Trash, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Remove")
                    }
                }
                else -> {
                    ProgressNoteField(link.id, link.progressNote, onNoteChange)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (resolved is ResolvedLink.YouTube) {
                            Button(
                                onClick = { onPlay(resolved.ref) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(IronIcons.Play, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Play")
                            }
                            TextButton(onClick = { onOpen(resolved.canonicalUrl) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Open in YouTube")
                            }
                        } else if (resolved is ResolvedLink.Web) {
                            OutlinedButton(
                                onClick = { onOpen(resolved.url) },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(IronIcons.External, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Open in browser")
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A small chamfered tile: solid play for YouTube, link for web, warning for unusable links. */
@Composable
private fun KindTile(resolved: ResolvedLink) {
    val colors = MaterialTheme.colorScheme
    val (icon: ImageVector, tint, bg) = when (resolved) {
        is ResolvedLink.YouTube -> Triple(IronIcons.Play, colors.primary, colors.primary.copy(alpha = 0.14f))
        is ResolvedLink.Web -> Triple(IronIcons.Link, colors.onSurface, colors.surfaceVariant)
        is ResolvedLink.Invalid -> Triple(IronIcons.Warning, colors.error, colors.errorContainer.copy(alpha = 0.5f))
    }
    val label = when (resolved) {
        is ResolvedLink.YouTube -> "YouTube video"
        is ResolvedLink.Web -> "Web link"
        is ResolvedLink.Invalid -> "Unusable link"
    }
    Surface(
        shape = CutCornerShape(topEnd = 8.dp),
        color = bg,
        modifier = Modifier
            .size(40.dp)
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * "Where I stopped": local text state, saved [NOTE_DEBOUNCE_MS] after typing stops, on focus loss and
 * when the field leaves composition. Only changed text is saved.
 */
@Composable
fun ProgressNoteField(linkId: Long, stored: String, onNoteChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(linkId) { mutableStateOf(stored) }
    var saved by remember(linkId) { mutableStateOf(stored) }
    val save by rememberUpdatedState(onNoteChange)
    fun commit() {
        if (text != saved) { saved = text; save(text) }
    }
    LaunchedEffect(linkId, text) {
        if (text == saved) return@LaunchedEffect
        delay(NOTE_DEBOUNCE_MS)
        commit()
    }
    val latestText by rememberUpdatedState(text)
    val latestSaved by rememberUpdatedState(saved)
    DisposableEffect(linkId) {
        onDispose { if (latestText != latestSaved) save(latestText) }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Where I stopped") },
        placeholder = { Text("Slide 12, or the next exercise") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = MaterialTheme.shapes.small,
        maxLines = 4,
        modifier = modifier
            .fillMaxWidth()
            .testTag(LinkTags.NOTE)
            .onFocusChanged { if (!it.isFocused) commit() },
    )
}
