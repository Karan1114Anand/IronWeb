package app.ironweb.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

object Feedback {
    /** Haptic tick for checking a task (never for unchecking). No-op when the haptics setting is off. */
    fun complete(view: View, haptics: Boolean) {
        if (!haptics) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }
}
