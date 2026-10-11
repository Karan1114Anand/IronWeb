package app.ironweb.ui.components

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** The completion beat from the spec: the edge fills and the check draws in 160ms. */
const val COMPLETE_MS = 160

/** True when the user turned animations off (animator duration scale 0). */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            .getOrDefault(false)
    }
}

/** 160ms tween, or an instant snap under reduced motion. */
@Composable
fun <T> completionSpec(): AnimationSpec<T> =
    if (rememberReducedMotion()) snap() else tween(COMPLETE_MS, easing = FastOutSlowInEasing)
