package app.ironweb.work

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * API 33+: explain why notifications are wanted before the system prompt; if denied, show a
 * dismissible, non-blocking banner linking to the app's notification settings.
 */
@Composable
fun PermissionGate(content: @Composable BoxScope.() -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("permission_gate", 0) }
    var granted by remember { mutableStateOf(Notify.canPost(ctx)) }
    var asked by remember { mutableStateOf(prefs.getBoolean("asked", false)) }
    var bannerHidden by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        asked = true
        prefs.edit().putBoolean("asked", true).apply()
    }
    Box {
        content()
        if (Build.VERSION.SDK_INT >= 33 && !granted && !asked) {
            AlertDialog(
                onDismissRequest = { asked = true; prefs.edit().putBoolean("asked", true).apply() },
                title = { Text("Allow notifications?") },
                text = { Text("Ironweb uses notifications to remind you before blocks start and to send your daily summary.") },
                confirmButton = {
                    TextButton(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Continue") }
                },
                dismissButton = {
                    TextButton(onClick = { asked = true; prefs.edit().putBoolean("asked", true).apply() }) { Text("Not now") }
                },
            )
        }
        if (Build.VERSION.SDK_INT >= 33 && !granted && asked && !bannerHidden) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = 32.dp).testTag("notif-banner"),
            ) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Reminders are off.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                        )
                    }) { Text("Settings") }
                    TextButton(onClick = { bannerHidden = true }) { Text("Dismiss") }
                }
            }
        }
    }
}
