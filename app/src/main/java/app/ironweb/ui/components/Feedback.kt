package app.ironweb.ui.components

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

object Feedback {
    /**
     * Feedback for checking a task (never for unchecking): a haptic tick when [haptics] is on and a
     * system click only when [sound] is on (default off).
     */
    fun complete(view: View, haptics: Boolean, sound: Boolean = false) {
        if (sound) {
            val audio = view.context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audio?.playSoundEffect(AudioManager.FX_KEY_CLICK)
        }
        if (!haptics) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }
}
