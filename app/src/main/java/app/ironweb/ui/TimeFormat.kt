package app.ironweb.ui

/** Minute-of-day formatting shared by every screen and widget. 1440 is the end of the day. */
object TimeFormat {
    private const val EN_DASH = "–"

    fun format(minute: Int, is24h: Boolean): String {
        val m = minute.coerceIn(0, 1440)
        val h = m / 60
        val mm = (m % 60).toString().padStart(2, '0')
        if (is24h) return "${h.toString().padStart(2, '0')}:$mm"
        val h24 = h % 24
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return "$h12:$mm ${if (h24 < 12) "AM" else "PM"}"
    }

    fun range(start: Int, end: Int, is24h: Boolean) = format(start, is24h) + EN_DASH + format(end, is24h)

    /** Range phrased for screen readers. */
    fun spokenRange(start: Int, end: Int, is24h: Boolean) = "${format(start, is24h)} to ${format(end, is24h)}"

    /** "45 min", "2 h", "1 h 30 min". */
    fun duration(minutes: Int): String {
        val m = maxOf(0, minutes)
        val h = m / 60
        val r = m % 60
        return when {
            h == 0 -> "$r min"
            r == 0 -> "$h h"
            else -> "$h h $r min"
        }
    }
}
