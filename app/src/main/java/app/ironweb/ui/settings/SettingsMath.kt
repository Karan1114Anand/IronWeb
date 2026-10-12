package app.ironweb.ui.settings

import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

object BackupFileName {
    fun forDate(date: LocalDate): String =
        "ironweb-backup-%04d%02d%02d.json".format(Locale.ROOT, date.year, date.monthValue, date.dayOfMonth)
}

/** Pure value rules for the settings controls. */
object SettingsMath {
    const val MULTIPLIER_MIN = 0.5
    const val MULTIPLIER_MAX = 2.0
    const val BONUS_MAX = 200
    const val MAX_BACKUP_BYTES = 20L * 1024 * 1024

    /** Snaps to the nearest 0.1 inside 0.5..2.0 (and drops float noise such as 1.2999999). */
    fun multiplier(raw: Double): Double =
        ((raw.coerceIn(MULTIPLIER_MIN, MULTIPLIER_MAX) * 10).roundToInt() / 10.0)

    fun multiplierLabel(value: Double): String = String.format(Locale.US, "%.1fx", multiplier(value))

    fun weeklyBonus(raw: Float): Int = raw.roundToInt().coerceIn(0, BONUS_MAX)

    fun isTooLarge(bytes: Long): Boolean = bytes > MAX_BACKUP_BYTES
}

/** Reading and writing backup documents through the content resolver, off the main thread. */
object BackupIo {
    /** Reads at most [max] bytes as UTF-8; fails with a readable message beyond that. */
    fun readLimited(input: java.io.InputStream, max: Long = SettingsMath.MAX_BACKUP_BYTES): Result<String> {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > max) return Result.failure(IllegalArgumentException(TOO_LARGE))
            out.write(buf, 0, n)
        }
        return Result.success(out.toString(Charsets.UTF_8.name()))
    }

    const val TOO_LARGE = "That file is larger than 20 MB, so it can't be an Ironweb backup."
}
