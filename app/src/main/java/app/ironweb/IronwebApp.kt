package app.ironweb

import android.app.Application

class IronwebApp : Application() {
    /** Manual DI root; UI reaches it via `(context.applicationContext as IronwebApp).container`. */
    val container: AppContainer by lazy { AppContainer(this) }
}
