package app.ironweb

import android.app.Application
import app.ironweb.widget.WidgetUpdater
import app.ironweb.work.Channels
import app.ironweb.work.Workers

class IronwebApp : Application() {
    /** Manual DI root; UI reaches it via `(context.applicationContext as IronwebApp).container`. */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
        container.installBackgroundWork()
        Workers.enqueueAll(this, container)
        container.reminderRescheduler.rescheduleAll()
        WidgetUpdater.schedulePeriodic(this)
    }
}
