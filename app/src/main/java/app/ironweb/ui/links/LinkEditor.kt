package app.ironweb.ui.links

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ironweb.ui.components.IronIcons

const val LINK_PREVIEW_TAG = "link-preview"

/**
 * Live line under a link field in the block editor: the domain, "YouTube video", or why the link
 * can't be opened. A warning only; saving is never blocked (unusable links are skipped when opening).
 */
@Composable
fun LinkPreviewLine(raw: String, modifier: Modifier = Modifier) {
    if (raw.isBlank()) return
    val resolved = remember(raw) { LinkResolver.resolve(raw) }
    val text = remember(raw) { LinkLabels.preview(raw) } ?: return
    val invalid = resolved is ResolvedLink.Invalid
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(start = 4.dp)
            .testTag(LINK_PREVIEW_TAG)
            .semantics(mergeDescendants = true) { if (invalid) liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            when (resolved) {
                is ResolvedLink.YouTube -> IronIcons.Play
                is ResolvedLink.Web -> IronIcons.Link
                is ResolvedLink.Invalid -> IronIcons.Warning
            },
            contentDescription = null,
            tint = if (invalid) colors.error else colors.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (invalid) colors.error else colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
