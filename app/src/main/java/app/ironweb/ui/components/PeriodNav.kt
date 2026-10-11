package app.ironweb.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Title of the visible week or month with previous, next and jump-to-current controls. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodNav(
    label: String,
    previousLabel: String,
    nextLabel: String,
    jumpLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJump: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(end = 8.dp)
                .semantics { heading() },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onJump, modifier = Modifier.heightIn(min = 48.dp)) { Text(jumpLabel) }
            IconButton(onClick = onPrevious) { Icon(IronIcons.ChevronLeft, contentDescription = previousLabel) }
            IconButton(onClick = onNext) { Icon(IronIcons.ChevronRight, contentDescription = nextLabel) }
        }
    }
}
