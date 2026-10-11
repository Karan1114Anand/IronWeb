package app.ironweb.data

import app.ironweb.data.db.BadgeEntity
import app.ironweb.data.db.BlockEntity
import app.ironweb.data.db.CompletionEntity
import app.ironweb.data.db.DayRecordEntity
import app.ironweb.data.db.LinkEntity
import app.ironweb.data.db.QuestEntity
import app.ironweb.data.db.WeekRecordEntity
import app.ironweb.data.db.toDomain
import app.ironweb.domain.BadgeKey
import app.ironweb.domain.Category
import app.ironweb.domain.QuestType
import app.ironweb.domain.RecurrenceType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate

// Plain, serializable mirrors of the Room entities (every column) so import reproduces the db exactly.

@Serializable
data class BlockDto(
    val id: Long, val title: String, val startMinute: Int, val endMinute: Int, val category: String,
    val notes: String = "", val reminderLeadMinutes: Int? = null, val recurrenceType: String,
    val startDate: String, val endDate: String? = null, val archived: Boolean = false,
)

@Serializable data class CompletionDto(val blockId: Long, val date: String, val completedAt: Long)

@Serializable
data class LinkDto(
    val id: Long, val blockId: Long, val url: String, val type: String, val title: String,
    val progressNote: String = "", val lastPositionSec: Int = 0, val finishedDate: String? = null,
)

@Serializable
data class DayRecordDto(val date: String, val scheduled: Int, val completed: Int, val taskXp: Int, val questBonus: Int)

@Serializable data class WeekRecordDto(val weekStart: String, val average: Double, val bonus: Int)

@Serializable data class BadgeDto(val key: String, val unlockedDate: String)

@Serializable data class QuestDto(val date: String, val idx: Int, val type: String, val target: Int)

/** Settings as plain strings/numbers/booleans. Missing optional fields fall back to the defaults. */
@Serializable
data class SettingsDto(
    val weekStart: String = DayOfWeek.MONDAY.name,
    val use24h: Boolean = true,
    val multipliers: Map<String, Double> = emptyMap(),
    val defaultLeadMinutes: Int = 10,
    val summaryMinute: Int = 480,
    val streakCheckMinute: Int = 1200,
    val weeklyBonusMax: Int = 70,
    val sound: Boolean = false,
    val haptics: Boolean = true,
)

@Serializable
data class BackupFile(
    val version: Int = Backup.VERSION,
    val blocks: List<BlockDto>,
    val completions: List<CompletionDto>,
    val links: List<LinkDto>,
    val dayRecords: List<DayRecordDto>,
    val weekRecords: List<WeekRecordDto>,
    val badges: List<BadgeDto>,
    val quests: List<QuestDto>,
    val settings: SettingsDto = SettingsDto(),
)

fun Settings.toDto() = SettingsDto(
    weekStart.name, use24h, multipliers.mapKeys { it.key.name }, defaultLeadMinutes, summaryMinute,
    streakCheckMinute, weeklyBonusMax, sound, haptics,
)

/** Throws IllegalArgumentException with a readable message on unknown names. Multipliers are clamped. */
fun SettingsDto.toSettings(): Settings {
    val day = DayOfWeek.entries.firstOrNull { it.name == weekStart }
        ?: throw IllegalArgumentException("Unknown week start \"$weekStart\"")
    val byName = multipliers.mapKeys { (k, _) ->
        Category.entries.firstOrNull { it.name == k } ?: throw IllegalArgumentException("Unknown category \"$k\" in multipliers")
    }
    val m = Category.entries.associateWith { (byName[it] ?: 1.0).coerceIn(Backup.MIN_MULTIPLIER, Backup.MAX_MULTIPLIER) }
    require(defaultLeadMinutes >= 0) { "defaultLeadMinutes must be >= 0" }
    require(summaryMinute in 0..1439) { "summaryMinute must be within 0..1439" }
    require(streakCheckMinute in 0..1439) { "streakCheckMinute must be within 0..1439" }
    require(weeklyBonusMax >= 0) { "weeklyBonusMax must be >= 0" }
    return Settings(day, use24h, m, defaultLeadMinutes, summaryMinute, streakCheckMinute, weeklyBonusMax, sound, haptics)
}

fun BlockDto.toEntity() = BlockEntity(
    id, title, startMinute, endMinute, category, notes, reminderLeadMinutes, recurrenceType, startDate, endDate, archived,
)
fun CompletionDto.toEntity() = CompletionEntity(blockId, date, completedAt)
fun LinkDto.toEntity() = LinkEntity(id, blockId, url, type, title, progressNote, lastPositionSec, finishedDate)
fun DayRecordDto.toEntity() = DayRecordEntity(date, scheduled, completed, taskXp, questBonus)
fun WeekRecordDto.toEntity() = WeekRecordEntity(weekStart, average, bonus)
fun BadgeDto.toEntity() = BadgeEntity(key, unlockedDate)
fun QuestDto.toEntity() = QuestEntity(date, idx, type, target)

fun BlockEntity.toDto() = BlockDto(
    id, title, startMinute, endMinute, category, notes, reminderLeadMinutes, recurrenceType, startDate, endDate, archived,
)
fun CompletionEntity.toDto() = CompletionDto(blockId, date, completedAt)
fun LinkEntity.toDto() = LinkDto(id, blockId, url, type, title, progressNote, lastPositionSec, finishedDate)
fun DayRecordEntity.toDto() = DayRecordDto(date, scheduled, completed, taskXp, questBonus)
fun WeekRecordEntity.toDto() = WeekRecordDto(weekStart, average, bonus)
fun BadgeEntity.toDto() = BadgeDto(key, unlockedDate)
fun QuestEntity.toDto() = QuestDto(date, idx, type, target)

object Backup {
    const val VERSION = 1
    const val MIN_MULTIPLIER = 0.5
    const val MAX_MULTIPLIER = 2.0

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(file: BackupFile): String = json.encodeToString(BackupFile.serializer(), file)

    /** Never throws: any parse or validation problem becomes a failure with a readable message. */
    fun decode(json: String): Result<BackupFile> {
        if (json.isBlank()) return Result.failure(IllegalArgumentException("The backup file is empty"))
        val file = try {
            this.json.decodeFromString(BackupFile.serializer(), json)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Not a valid Ironweb backup: ${e.message ?: "malformed JSON"}"))
        }
        return try {
            validate(file)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.message ?: "Invalid backup"))
        }
    }

    private fun date(what: String, s: String): LocalDate = try {
        LocalDate.parse(s)
    } catch (_: Exception) {
        throw IllegalArgumentException("Invalid date \"$s\" in $what")
    }

    private fun <T, K> unique(what: String, items: List<T>, key: (T) -> K) {
        val seen = HashSet<K>()
        items.forEach { require(seen.add(key(it))) { "Duplicate $what: ${key(it)}" } }
    }

    private fun validate(f: BackupFile) {
        require(f.version == VERSION) {
            if (f.version > VERSION) "Backup version ${f.version} is newer than this app supports (version $VERSION)"
            else "Unsupported backup version ${f.version}"
        }
        unique("block id", f.blocks) { it.id }
        unique("link id", f.links) { it.id }
        unique("completion", f.completions) { it.blockId to it.date }
        unique("day record", f.dayRecords) { it.date }
        unique("week record", f.weekRecords) { it.weekStart }
        unique("badge", f.badges) { it.key }
        unique("quest", f.quests) { it.date to it.idx }

        f.blocks.forEach { b ->
            require(b.id > 0) { "Block id must be positive (got ${b.id})" }
            require(Category.entries.any { it.name == b.category }) { "Unknown category \"${b.category}\" in block \"${b.title}\"" }
            require(RecurrenceType.entries.any { it.name == b.recurrenceType }) {
                "Unknown recurrence type \"${b.recurrenceType}\" in block \"${b.title}\""
            }
            date("block \"${b.title}\"", b.startDate)
            b.endDate?.let { date("block \"${b.title}\"", it) }
            try {
                b.toEntity().toDomain()
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("Block \"${b.title}\" is invalid: ${e.message}")
            }
        }
        val blockIds = f.blocks.map { it.id }.toSet()
        f.completions.forEach {
            require(it.blockId in blockIds) { "Completion references unknown block ${it.blockId}" }
            date("completion", it.date)
        }
        f.links.forEach {
            require(it.id > 0) { "Link id must be positive (got ${it.id})" }
            require(it.blockId in blockIds) { "Link ${it.id} references unknown block ${it.blockId}" }
            require(it.type == Repository.LINK_YOUTUBE || it.type == Repository.LINK_WEB) { "Unknown link type \"${it.type}\"" }
            require(it.lastPositionSec >= 0) { "Link ${it.id} has a negative position" }
            it.finishedDate?.let { d -> date("link ${it.id}", d) }
        }
        f.dayRecords.forEach { date("day record", it.date) }
        f.weekRecords.forEach { date("week record", it.weekStart) }
        f.badges.forEach {
            require(BadgeKey.entries.any { k -> k.name == it.key }) { "Unknown badge \"${it.key}\"" }
            date("badge ${it.key}", it.unlockedDate)
        }
        f.quests.forEach {
            require(QuestType.entries.any { t -> t.name == it.type }) { "Unknown quest type \"${it.type}\"" }
            date("quest", it.date)
        }
        f.settings.toSettings()
    }
}
