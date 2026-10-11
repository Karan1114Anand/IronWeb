package app.ironweb

import android.content.Intent
import androidx.activity.ComponentActivity

/** Release build: no debug hooks. The debug source set seeds sample data instead. */
object DebugHooks {
    @Suppress("UNUSED_PARAMETER")
    fun onLaunch(activity: ComponentActivity, intent: Intent?) = Unit
}
