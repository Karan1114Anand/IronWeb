package app.ironweb.ui.links

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri

/**
 * Hands links to the system browser (or the YouTube app). Never embeds a site in the app: the only
 * WebView in Ironweb is the one inside the YouTube library's player view.
 */
object LinkOpener {
    const val NO_BROWSER = "No browser found"
    const val CANT_OPEN = "This link can't be opened"

    /**
     * Re-validates [url] with [LinkResolver] (Invalid links are never opened) and starts an ACTION_VIEW
     * intent in the BROWSABLE category. Returns true when an activity was started; otherwise reports a
     * user-facing message through [onError].
     */
    fun openInBrowser(context: Context, url: String, onError: (String) -> Unit = {}): Boolean {
        val target = LinkResolver.openableUrl(url) ?: run { onError(CANT_OPEN); return false }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context.findActivity() == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            onError(NO_BROWSER); false
        } catch (e: SecurityException) {
            onError(NO_BROWSER); false
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
