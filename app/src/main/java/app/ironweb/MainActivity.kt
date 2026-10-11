package app.ironweb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.ironweb.ui.nav.IronwebNav
import app.ironweb.ui.theme.IronwebTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        DebugHooks.onLaunch(this, intent)
        setContent { IronwebTheme { IronwebNav() } }
    }
}
