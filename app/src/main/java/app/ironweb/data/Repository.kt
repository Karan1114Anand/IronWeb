package app.ironweb.data

import androidx.room.withTransaction
import app.ironweb.data.db.BadgeEntity
import app.ironweb.data.db.BlockEntity
import app.ironweb.data.db.CompletionEntity
import app.ironweb.data.db.DayRecordEntity
import app.ironweb.data.db.IronwebDatabase
import app.ironweb.data.db.LinkEntity
import app.ironweb.data.db.QuestEntity
import app.ironweb.data.db.WeekRecordEntity
import app.ironweb.data.db.toDomain
import app.ironweb.data.db.toEntity
import app.ironweb.domain.BadgeKey
import app.ironweb.domain.BadgeStats
import app.ironweb.domain.Badges
import app.ironweb.domain.Block
import app.ironweb.domain.DayProgress
import app.ironweb.domain.DaySnapshot
import app.ironweb.domain.LevelInfo
import app.ironweb.domain.Levels
import app.ironweb.domain.Occurrences
import app.ironweb.domain.Overlap
import app.ironweb.domain.Quest
import app.ironweb.domain.QuestType
import app.ironweb.domain.Quests
import app.ironweb.domain.Streak
import app.ironweb.domain.VideoProgress
import app.ironweb.domain.Xp
import app.ironweb.domain.YouTubeUrl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** A link as edited in the block editor. id 0 = new link; otherwise an existing link of that block. */
data class LinkDraft(val id: Long = 0, val url: String, val title: String = "", val progressNote: String = "")

data class QuestState(val quest: Quest, val progress: Int, val done: Boolean)

data class BlockItem(val block: Block, val completed: Boolean, val overlapping: Boolean, val links: List<LinkEntity>)

/** [progress] and [xp] come from the frozen DayRecord for past days, otherwise they are computed live. */
data class DayState(
    val date: LocalDate,
    val items: List<BlockItem>,
    val progress: DayProgress,
    val xp: Int,
    val quests: List<QuestState>,
)

data class Totals(
    val totalXp: Int,
    val level: LevelInfo,
    val streak: Int,
    val weekAverage: Double,
    val badges: Set<BadgeKey>,
    /** Longest run of consecutive completed days ever. */
    val bestStreak: Int = 0,
    /** Date each earned badge unlocked. */
    val badgeDates: Map<BadgeKey, LocalDate> = emptyMap(),
)

/**
 * Single entry point for all data changes. Every mutating call ends with [onChanged].
 * Past days are frozen: block edits/deletes only recompute day records for dates >= today.
 */
class Repository(
    private val db: IronwebDatabase,
    private val settings: Flow<Settings>,
    private val clock: () -> LocalDate,
    private val onChanged: () -> Unit,
    private val applySettings: suspend (Settings) -> Unit = {},
) {
    private val blockDao = db.blockDao()
    private val completionDao = db.completionDao()
    private val linkDao = db.linkDao()
    private val recordDao = db.recordDao()
    private val badgeDao = db.badgeDao()
    private val questDao = db.questDao()
    private val backupDao = db.backupDao()

    private val _newBadges = MutableSharedFlow<BadgeKey>(extraBufferCapacity = 16)

    /** Badges unlocked by a mutation of this repository instance (for a one-off snackbar). */
    val newBadges: SharedFlow<BadgeKey> = _newBadges.asSharedFlow()

    // ---------------------------------------------------------------- observe

    fun observeDay(date: LocalDate): Flow<DayState> = observeRange(date, date).map { it.single() }

    fun observeRange(from: LocalDate, toInclusive: LocalDate): Flow<List<DayState>> {
        if (from.isAfter(toInclusive)) return flowOf(emptyList())
        val f = from.toString()
        val t = toInclusive.toString()
        val core = combine(blockDao.observeAll(), completionDao.observeBetween(f, t), linkDao.observeAll()) { b, c, l ->
            Triple(b, c, l)
        }
        val extra = combine(questDao.observeBetween(f, t), recordDao.observeDays(f, t), settings) { q, r, s ->
            Triple(q, r, s)
        }
        return combine(core, extra) { (blocks, completions, links), (quests, records, s) ->
            val today = clock()
            val doneByDate = completions.groupBy({ it.date }, { it.blockId }).mapValues { it.value.toSet() }
            val linksByBlock = links.groupBy { it.blockId }
            val finishedByDate = links.mapNotNull { it.finishedDate }.groupingBy { it }.eachCount()
            val questsByDate = quests.groupBy { it.date }
            val recordByDate = records.associateBy { it.date }
            generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(toInclusive) }.map { date ->
                val key = date.toString()
                buildDay(
                    date, today, blocks, doneByDate[key].orEmpty(), linksByBlock, finishedByDate[key] ?: 0,
                    questsByDate[key].orEmpty(), recordByDate[key], s,
                )
            }.toList()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTotals(): Flow<Totals> = settings.map { it.weekStart }.distinctUntilChanged().flatMapLatest { ws ->
        val today = clock()
        val weekStart = RecordMath.weekStartOf(today, ws)
        combine(
            recordDao.observeTotalXp(),
            completionDao.observeDates(),
            badgeDao.observeAll(),
            observeRange(weekStart, today),
        ) { xp, dates, badges, week ->
            val done = dates.map(LocalDate::parse).toSet()
            Totals(
                totalXp = xp,
                level = Levels.info(xp),
                streak = Streak.current(done, clock()),
                bestStreak = Streak.longest(done),
                badgeDates = badges.mapNotNull { b -> badgeKey(b.key)?.let { it to LocalDate.parse(b.unlockedDate) } }.toMap(),
                weekAverage = Xp.weeklyAverage(week.map { it.progress }),
                badges = badges.mapNotNull { b -> badgeKey(b.key) }.toSet(),
            )
        }
    }

    // ---------------------------------------------------------------- blocks

    /** Inserts (block.id == 0) or updates an active block, syncs its links; returns the block id. */
    suspend fun saveBlock(block: Block, links: List<LinkDraft>): Long {
        val s = settings.first()
        val id = db.withTransaction {
            val id = writeBlock(block)
            syncLinks(id, links)
            afterBlockChange(id, s)
            id
        }
        onChanged()
        return id
    }

    suspend fun duplicateBlock(id: Long): Long {
        val s = settings.first()
        val newId = db.withTransaction {
            val source = activeBlock(id)
            val copyId = writeBlock(source.toDomain().copy(id = 0))
            syncLinks(copyId, linkDao.forBlockOnce(id).map { LinkDraft(url = it.url, title = it.title) })
            afterBlockChange(copyId, s)
            copyId
        }
        onChanged()
        return newId
    }

    /**
     * Removes a block from today onward (its completions on dates >= today are dropped). A block that
     * still has past completions is archived to keep history; otherwise it is hard-deleted.
     * Deleting an already archived block is a no-op.
     */
    suspend fun deleteBlock(id: Long) {
        val s = settings.first()
        db.withTransaction {
            val e = blockDao.get(id) ?: throw IllegalArgumentException("No block $id")
            if (e.archived) return@withTransaction
            val today = clock()
            completionDao.deleteForBlockFrom(id, today.toString())
            if (blockDao.countCompletions(id) > 0) blockDao.archive(id) else blockDao.deleteHard(id)
            recomputeFrom(today, s)
        }
        onChanged()
    }

    suspend fun moveBlock(id: Long, newStart: Int, newEnd: Int) {
        val s = settings.first()
        db.withTransaction {
            val moved = activeBlock(id).toDomain().copy(startMinute = newStart, endMinute = newEnd)
            writeBlock(moved)
            afterBlockChange(id, s)
        }
        onChanged()
    }

    // ---------------------------------------------------------------- completions

    /**
     * Idempotent. Throws IllegalArgumentException when the block does not occur on [date], when [date]
     * is after today, or when the block is archived (deleted blocks are read-only history).
     */
    suspend fun setCompleted(blockId: Long, date: LocalDate, done: Boolean) {
        val s = settings.first()
        val unlocked = db.withTransaction {
            val e = blockDao.get(blockId) ?: throw IllegalArgumentException("No block $blockId")
            require(Occurrences.occursOn(e.toDomain(), date)) { "Block $blockId does not occur on $date" }
            require(!e.archived) { "Block $blockId is deleted; its history is read-only" }
            require(!date.isAfter(clock())) { "Cannot complete $date before it happens" }
            val key = date.toString()
            if (done) completionDao.insert(CompletionEntity(blockId, key, System.currentTimeMillis()))
            else completionDao.delete(blockId, key)
            recomputeDay(date, s)
            checkBadges(s)
        }
        unlocked.forEach { _newBadges.tryEmit(it) }
        onChanged()
    }

    /** Recomputes today's DayRecord with the current settings (e.g. after a multiplier change). */
    suspend fun recomputeToday() {
        val s = settings.first()
        db.withTransaction { recomputeDay(clock(), s) }
        onChanged()
    }

    // ---------------------------------------------------------------- links / video

    /** Stores the resume position; marks the link finished (once, never undone) at >= 80%. No XP. */
    suspend fun recordVideoProgress(linkId: Long, positionSec: Int, durationSec: Int, today: LocalDate) {
        val s = settings.first()
        val unlocked = db.withTransaction {
            val link = linkDao.get(linkId) ?: throw IllegalArgumentException("No link $linkId")
            val finished = link.finishedDate
                ?: if (VideoProgress.isFinished(positionSec, durationSec)) today.toString() else null
            linkDao.upsert(link.copy(lastPositionSec = maxOf(0, positionSec), finishedDate = finished))
            // A newly finished video can complete today's FINISH_VIDEO quest (quest bonus only).
            if (link.finishedDate == null && finished != null) recomputeDay(today, s)
            checkBadges(s)
        }
        unlocked.forEach { _newBadges.tryEmit(it) }
        onChanged()
    }

    fun observeLinks(blockId: Long): Flow<List<LinkEntity>> = linkDao.forBlock(blockId)

    fun observeLink(linkId: Long): Flow<LinkEntity?> = linkDao.observe(linkId)

    /** The block's title, also for archived blocks; null when it does not exist. */
    suspend fun blockTitle(blockId: Long): String? = blockDao.get(blockId)?.title

    /** Removes one link. A finished link no longer counts for today's "Finish one video" quest. No-op if missing. */
    suspend fun deleteLink(linkId: Long) {
        val s = settings.first()
        db.withTransaction {
            val link = linkDao.get(linkId) ?: return@withTransaction
            linkDao.delete(linkId)
            if (link.finishedDate != null) recomputeFrom(clock(), s)
        }
        onChanged()
    }

    suspend fun saveProgressNote(linkId: Long, note: String) {
        db.withTransaction {
            val link = linkDao.get(linkId) ?: throw IllegalArgumentException("No link $linkId")
            linkDao.upsert(link.copy(progressNote = note))
        }
        onChanged()
    }

    // ---------------------------------------------------------------- quests / weeks

    /**
     * Generates the day's quests once: only for today or later, only when the day has at least one
     * block and no quests are stored yet.
     */
    suspend fun ensureQuests(date: LocalDate) {
        val s = settings.first()
        db.withTransaction {
            val today = clock()
            if (!RecordMath.shouldRecompute(date, today)) return@withTransaction
            val key = date.toString()
            if (questDao.forDate(key).isNotEmpty()) return@withTransaction
            val done = completionDao.forDate(key).map { it.blockId }.toSet()
            val scheduled = RecordMath.scheduledOn(date, today, blockDao.all(), done)
            if (scheduled.isEmpty()) return@withTransaction
            val videoLinks = linkDao.forBlocks(scheduled.map { it.block.id }.distinct())
                .count { YouTubeUrl.parse(it.url) != null }
            val quests = Quests.generate(scheduled, videoLinks)
            questDao.insertAll(quests.mapIndexed { i, q -> QuestEntity(key, i, q.type.name, q.target) })
            recomputeDay(date, s)
        }
        onChanged()
    }

    /**
     * Awards the weekly bonus for every ended week (by the week-start setting) that has at least one
     * day record and no week record yet. Missing day records of such a week are materialized first so
     * days with scheduled but untouched blocks count as 0%. Awarded weeks are frozen.
     */
    suspend fun awardPendingWeeks(today: LocalDate) {
        val s = settings.first()
        db.withTransaction {
            val pending = RecordMath.pendingWeeks(
                recordDao.allDayDates().map(LocalDate::parse),
                recordDao.allWeeks().map { LocalDate.parse(it.weekStart) },
                today,
                s.weekStart,
            )
            for (weekStart in pending) {
                val end = weekStart.plusDays(6)
                val have = recordDao.daysBetween(weekStart.toString(), end.toString()).map { it.date }.toSet()
                generateSequence(weekStart) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
                    .filter { it.toString() !in have && it.isBefore(today) }
                    .forEach { recomputeDay(it, s) }
                val days = recordDao.daysBetween(weekStart.toString(), end.toString())
                    .map { DayProgress(it.scheduled, it.completed) }
                val average = Xp.weeklyAverage(days)
                recordDao.upsertWeek(
                    WeekRecordEntity(weekStart.toString(), average, Xp.weeklyBonus(average, s.weeklyBonusMax)),
                )
            }
        }
        onChanged()
    }

    // ---------------------------------------------------------------- backup

    /** Serializes every table plus the settings into one versioned JSON document. */
    suspend fun exportJson(): String {
        val s = settings.first()
        val file = db.withTransaction {
            BackupFile(
                blocks = backupDao.blocks().map { it.toDto() },
                completions = backupDao.completions().map { it.toDto() },
                links = backupDao.links().map { it.toDto() },
                dayRecords = backupDao.dayRecords().map { it.toDto() },
                weekRecords = backupDao.weekRecords().map { it.toDto() },
                badges = backupDao.badges().map { it.toDto() },
                quests = backupDao.quests().map { it.toDto() },
                settings = s.toDto(),
            )
        }
        return Backup.encode(file)
    }

    /**
     * Validates the whole file first, then replaces ALL data (and settings) in one transaction.
     * On any failure the existing data is untouched and [onChanged] is not called.
     */
    suspend fun importJson(json: String): Result<Unit> {
        val file = Backup.decode(json).getOrElse { return Result.failure(it) }
        return try {
            val newSettings = file.settings.toSettings()
            db.withTransaction {
                backupDao.clearLinks()
                backupDao.clearCompletions()
                backupDao.clearBlocks()
                backupDao.clearDayRecords()
                backupDao.clearWeekRecords()
                backupDao.clearBadges()
                backupDao.clearQuests()
                backupDao.insertBlocks(file.blocks.map { it.toEntity() })
                backupDao.insertLinks(file.links.map { it.toEntity() })
                backupDao.insertCompletions(file.completions.map { it.toEntity() })
                backupDao.insertDayRecords(file.dayRecords.map { it.toEntity() })
                backupDao.insertWeekRecords(file.weekRecords.map { it.toEntity() })
                backupDao.insertBadges(file.badges.map { it.toEntity() })
                backupDao.insertQuests(file.quests.map { it.toEntity() })
                applySettings(newSettings)
            }
            onChanged()
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Import failed, existing data was kept: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    // ---------------------------------------------------------------- internals

    private fun buildDay(
        date: LocalDate,
        today: LocalDate,
        blocks: List<BlockEntity>,
        doneIds: Set<Long>,
        linksByBlock: Map<Long, List<LinkEntity>>,
        videosFinished: Int,
        questEntities: List<QuestEntity>,
        record: DayRecordEntity?,
        s: Settings,
    ): DayState {
        val scheduled = RecordMath.scheduledOn(date, today, blocks, doneIds)
        val overlapping = Overlap.overlappingIds(scheduled.map { it.block })
        val items = scheduled.map {
            BlockItem(it.block, it.block.id in doneIds, it.block.id in overlapping, linksByBlock[it.block.id].orEmpty())
        }
        val snapshot = DaySnapshot(scheduled, doneIds, videosFinished)
        val quests = questEntities.mapNotNull { toQuest(it) }
        val questStates = quests.map { QuestState(it, Quests.progress(it, snapshot), Quests.isDone(it, snapshot)) }
        val frozen = record?.takeIf { !RecordMath.shouldRecompute(date, today) }
        val live = RecordMath.recordFor(date, scheduled, doneIds, s.multipliers, Quests.allDone(quests, snapshot))
        val shown = frozen ?: live
        return DayState(
            date = date,
            items = items,
            progress = shown?.let { DayProgress(it.scheduled, it.completed) } ?: DayProgress(0, 0),
            xp = shown?.let { it.taskXp + it.questBonus } ?: 0,
            quests = questStates,
        )
    }

    private suspend fun activeBlock(id: Long): BlockEntity {
        val e = blockDao.get(id) ?: throw IllegalArgumentException("No block $id")
        require(!e.archived) { "Block $id is deleted" }
        return e
    }

    /** id 0 inserts; otherwise updates an existing active block by its own id (never unarchives). */
    private suspend fun writeBlock(block: Block): Long {
        if (block.id == 0L) return blockDao.upsert(block.toEntity())
        activeBlock(block.id)
        blockDao.upsert(block.toEntity())
        return block.id
    }

    private suspend fun syncLinks(blockId: Long, drafts: List<LinkDraft>) {
        val existing = linkDao.forBlockOnce(blockId).associateBy { it.id }
        drafts.forEach {
            require(it.id == 0L || it.id in existing) { "Link ${it.id} does not belong to block $blockId" }
            require(it.url.isNotBlank()) { "Link url must not be blank" }
        }
        val keep = drafts.map { it.id }.toSet()
        existing.keys.filter { it !in keep }.forEach { linkDao.delete(it) }
        drafts.forEach { d ->
            val url = d.url.trim()
            val type = if (YouTubeUrl.parse(url) != null) LINK_YOUTUBE else LINK_WEB
            val old = existing[d.id]
            linkDao.upsert(
                when {
                    old == null -> LinkEntity(blockId = blockId, url = url, type = type, title = d.title, progressNote = d.progressNote)
                    old.url == url -> old.copy(type = type, title = d.title, progressNote = d.progressNote)
                    // A different video: its playback state starts over.
                    else -> old.copy(url = url, type = type, title = d.title, progressNote = d.progressNote, lastPositionSec = 0, finishedDate = null)
                },
            )
        }
    }

    /** After an edit: drop the block's completions on dates >= today it no longer occurs on, then recompute. */
    private suspend fun afterBlockChange(blockId: Long, s: Settings) {
        val today = clock()
        val block = blockDao.get(blockId)!!.toDomain()
        completionDao.forBlockFrom(blockId, today.toString())
            .filter { !Occurrences.occursOn(block, LocalDate.parse(it.date)) }
            .forEach { completionDao.delete(blockId, it.date) }
        recomputeFrom(today, s)
    }

    /** Recomputes today and every date >= today that has a record or a completion. Past days stay frozen. */
    private suspend fun recomputeFrom(today: LocalDate, s: Settings) {
        val from = today.toString()
        (setOf(from) + recordDao.dayDatesFrom(from) + completionDao.datesFrom(from))
            .map(LocalDate::parse).sorted()
            .forEach { recomputeDay(it, s) }
    }

    private suspend fun recomputeDay(date: LocalDate, s: Settings) {
        val today = clock()
        val key = date.toString()
        val done = completionDao.forDate(key).map { it.blockId }.toSet()
        val scheduled = RecordMath.scheduledOn(date, today, blockDao.all(), done)
        val quests = questDao.forDate(key).mapNotNull { toQuest(it) }
        val snapshot = DaySnapshot(scheduled, done, linkDao.countFinishedOn(key))
        val record = RecordMath.recordFor(date, scheduled, done, s.multipliers, Quests.allDone(quests, snapshot))
        when {
            record != null -> recordDao.upsertDay(record)
            RecordMath.shouldRecompute(date, today) -> recordDao.deleteDay(key)
        }
    }

    private suspend fun checkBadges(s: Settings): List<BadgeKey> {
        val dates = completionDao.allDates().map(LocalDate::parse)
        val stats = BadgeStats(
            totalCompleted = completionDao.countAll(),
            bestStreak = Streak.longest(dates.toSet()),
            maxCompletedInOneWeek = RecordMath.maxPerWeek(dates, s.weekStart),
            videosFinished = linkDao.countFinished(),
        )
        val have = badgeDao.all().mapNotNull { badgeKey(it.key) }.toSet()
        val unlocked = Badges.newlyUnlocked(stats, have).sortedBy { it.ordinal }
        val today = clock().toString()
        unlocked.forEach { badgeDao.insert(BadgeEntity(it.name, today)) }
        return unlocked
    }

    private fun toQuest(e: QuestEntity): Quest? =
        QuestType.entries.firstOrNull { it.name == e.type }?.let { Quest(it, e.target) }

    private fun badgeKey(name: String): BadgeKey? = BadgeKey.entries.firstOrNull { it.name == name }

    companion object {
        const val LINK_YOUTUBE = "YOUTUBE"
        const val LINK_WEB = "WEB"
    }
}
