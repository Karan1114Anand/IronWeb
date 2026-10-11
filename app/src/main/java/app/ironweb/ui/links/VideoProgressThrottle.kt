package app.ironweb.ui.links

/**
 * Rate-limits playback progress writes: the first report is emitted at once, later ones at most every
 * [intervalMs] of [clock] time. A held-back value is kept and emitted by [flush] (on pause, back, dispose).
 * Not thread-safe; call from the main thread.
 */
class VideoProgressThrottle(
    private val intervalMs: Long = 5_000,
    private val clock: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    private val emit: (positionSec: Int, durationSec: Int) -> Unit,
) {
    var lastDuration: Int = 0
        private set
    var lastPosition: Int = 0
        private set

    private var lastEmitAt: Long? = null
    private var lastEmitted: Pair<Int, Int>? = null
    private var pending: Pair<Int, Int>? = null

    fun updateDuration(durationSec: Int) {
        if (durationSec > 0) lastDuration = durationSec
    }

    fun report(positionSec: Int, durationSec: Int = lastDuration) {
        updateDuration(durationSec)
        lastPosition = positionSec
        val value = positionSec to lastDuration
        if (value == lastEmitted) { pending = null; return }
        val now = clock()
        val last = lastEmitAt
        if (last == null || now - last >= intervalMs) send(value, now) else pending = value
    }

    fun flush() {
        pending?.let { send(it, clock()) }
    }

    private fun send(value: Pair<Int, Int>, now: Long) {
        pending = null
        lastEmitted = value
        lastEmitAt = now
        emit(value.first, value.second)
    }
}
