package app.ironweb.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.ironweb.domain.Block
import app.ironweb.domain.Category
import app.ironweb.domain.Recurrence
import app.ironweb.domain.RecurrenceType
import java.time.LocalDate

@Entity(tableName = "blocks")
data class BlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startMinute: Int,
    val endMinute: Int,
    val category: String,
    val notes: String = "",
    val reminderLeadMinutes: Int? = null,
    val recurrenceType: String,
    val startDate: String,
    val endDate: String? = null,
    val archived: Boolean = false,
)

/** Plain table: no FK, so history is never cascaded away. */
@Entity(tableName = "completions", primaryKeys = ["blockId", "date"], indices = [Index("date")])
data class CompletionEntity(val blockId: Long, val date: String, val completedAt: Long)

@Entity(
    tableName = "links",
    foreignKeys = [ForeignKey(BlockEntity::class, ["id"], ["blockId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("blockId")],
)
data class LinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockId: Long,
    val url: String,
    val type: String,
    val title: String,
    val progressNote: String = "",
    val lastPositionSec: Int = 0,
    val finishedDate: String? = null,
)

@Entity(tableName = "day_records")
data class DayRecordEntity(
    @PrimaryKey val date: String,
    val scheduled: Int,
    val completed: Int,
    val taskXp: Int,
    val questBonus: Int,
)

@Entity(tableName = "week_records")
data class WeekRecordEntity(@PrimaryKey val weekStart: String, val average: Double, val bonus: Int)

@Entity(tableName = "badges")
data class BadgeEntity(@PrimaryKey val key: String, val unlockedDate: String)

@Entity(tableName = "quests", primaryKeys = ["date", "idx"])
data class QuestEntity(val date: String, val idx: Int, val type: String, val target: Int)

fun BlockEntity.toDomain(): Block = Block(
    id = id, title = title, startMinute = startMinute, endMinute = endMinute,
    category = Category.valueOf(category),
    recurrence = Recurrence(
        RecurrenceType.valueOf(recurrenceType), LocalDate.parse(startDate), endDate?.let(LocalDate::parse),
    ),
    notes = notes, reminderLeadMinutes = reminderLeadMinutes,
)

fun Block.toEntity(): BlockEntity = BlockEntity(
    id = id, title = title, startMinute = startMinute, endMinute = endMinute,
    category = category.name, notes = notes, reminderLeadMinutes = reminderLeadMinutes,
    recurrenceType = recurrence.type.name, startDate = recurrence.startDate.toString(),
    endDate = recurrence.endDate?.toString(),
)
