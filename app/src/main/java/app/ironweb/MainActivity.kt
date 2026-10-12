package app.ironweb

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import app.ironweb.ui.nav.IronwebNav
import app.ironweb.ui.nav.Routes
import app.ironweb.ui.theme.IronwebTheme
import app.ironweb.work.PermissionGate

class MainActivity : ComponentActivity() {
    private var pendingDay by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        DebugHooks.onLaunch(this, intent)
        if (savedInstanceState == null) pendingDay = dayOf(intent)
        setContent {
            IronwebTheme {
                PermissionGate {
                    val nav = rememberNavController()
                    IronwebNav(nav)
                    LaunchedEffect(pendingDay) {
                        pendingDay?.let { nav.navigate(Routes.day(it)); pendingDay = null }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dayOf(intent)?.let { pendingDay = it }
    }

    private fun dayOf(i: Intent?): Long? = i?.takeIf { it.hasExtra(EXTRA_EPOCH_DAY) }?.getLongExtra(EXTRA_EPOCH_DAY, 0)

    companion object { const val EXTRA_EPOCH_DAY = "epochDay" }
}
