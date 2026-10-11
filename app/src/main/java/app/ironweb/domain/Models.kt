package app.ironweb.domain
import java.time.LocalDate

enum class Category { STUDY, WORK, HEALTH, PERSONAL }
enum class RecurrenceType { NONE, DAILY, WEEKDAYS, WEEKLY }

/** WEEKLY repeats on startDate's day of week. NONE occurs only on startDate. */
data class Recurrence(val type: RecurrenceType, val startDate: LocalDate, val endDate: LocalDate? = null) {
    companion object { fun once(date: LocalDate) = Recurrence(RecurrenceType.NONE, date) }
}

data class Block(
    val id: Long, val title: String, val startMinute: Int, val endMinute: Int,
    val category: Category, val recurrence: Recurrence,
    val notes: String = "", val reminderLeadMinutes: Int? = null,
) {
    init { require(startMinute >= 0 && startMinute < endMinute && endMinute <= 1440) { "Block must satisfy 0 <= start < end <= 1440" } }
    val durationMinutes: Int get() = endMinute - startMinute
}

data class Occurrence(val block: Block, val date: LocalDate)
