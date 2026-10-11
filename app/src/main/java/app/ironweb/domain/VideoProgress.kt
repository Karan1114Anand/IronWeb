package app.ironweb.domain

object VideoProgress {
    /** A video counts as finished once [position] reaches 80% of a known (positive) [duration]. */
    fun isFinished(position: Int, duration: Int): Boolean =
        duration > 0 && position.toLong() * 5 >= duration.toLong() * 4
}
