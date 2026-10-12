package app.ironweb.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockDao {
    @Upsert suspend fun upsert(e: BlockEntity): Long
    @Query("SELECT * FROM blocks WHERE id = :id") suspend fun get(id: Long): BlockEntity?
    @Query("SELECT * FROM blocks WHERE archived = 0 ORDER BY startMinute, id")
    fun observeActive(): Flow<List<BlockEntity>>
    @Query("UPDATE blocks SET archived = 1 WHERE id = :id") suspend fun archive(id: Long)
    @Query("SELECT COUNT(*) FROM completions WHERE blockId = :blockId") suspend fun countCompletions(blockId: Long): Int
    @Query("DELETE FROM blocks WHERE id = :id") suspend fun deleteHard(id: Long)
    /** Includes archived blocks (needed to show completed history on past days). */
    @Query("SELECT * FROM blocks ORDER BY startMinute, id") fun observeAll(): Flow<List<BlockEntity>>
    @Query("SELECT * FROM blocks ORDER BY startMinute, id") suspend fun all(): List<BlockEntity>
}

@Dao
interface CompletionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(c: CompletionEntity)
    @Query("DELETE FROM completions WHERE blockId = :blockId AND date = :date") suspend fun delete(blockId: Long, date: String)
    @Query("DELETE FROM completions WHERE blockId = :blockId AND date >= :from")
    suspend fun deleteForBlockFrom(blockId: Long, from: String)
    @Query("SELECT * FROM completions WHERE date BETWEEN :from AND :to")
    fun observeBetween(from: String, to: String): Flow<List<CompletionEntity>>
    @Query("SELECT date FROM completions ORDER BY date") suspend fun allDates(): List<String>
    @Query("SELECT COUNT(*) FROM completions") suspend fun countAll(): Int
    @Query("SELECT COUNT(*) FROM completions WHERE date BETWEEN :from AND :to") suspend fun countBetween(from: String, to: String): Int
    @Query("SELECT date FROM completions") fun observeDates(): Flow<List<String>>
    @Query("SELECT * FROM completions WHERE date = :date") suspend fun forDate(date: String): List<CompletionEntity>
    @Query("SELECT * FROM completions WHERE blockId = :blockId AND date >= :from")
    suspend fun forBlockFrom(blockId: Long, from: String): List<CompletionEntity>
    @Query("SELECT DISTINCT date FROM completions WHERE date >= :from") suspend fun datesFrom(from: String): List<String>
}

@Dao
interface LinkDao {
    @Query("SELECT * FROM links WHERE blockId = :blockId ORDER BY id") fun forBlock(blockId: Long): Flow<List<LinkEntity>>
    @Upsert suspend fun upsert(l: LinkEntity): Long
    @Query("DELETE FROM links WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT COUNT(*) FROM links WHERE finishedDate IS NOT NULL") suspend fun countFinished(): Int
    @Query("SELECT COUNT(*) FROM links WHERE finishedDate = :date") suspend fun countFinishedOn(date: String): Int
    @Query("SELECT COUNT(*) FROM links WHERE blockId IN (:ids)") suspend fun countForBlocks(ids: List<Long>): Int
    @Query("SELECT * FROM links WHERE id = :id") suspend fun get(id: Long): LinkEntity?
    @Query("SELECT * FROM links WHERE id = :id") fun observe(id: Long): Flow<LinkEntity?>
    @Query("SELECT * FROM links ORDER BY blockId, id") fun observeAll(): Flow<List<LinkEntity>>
    @Query("SELECT * FROM links WHERE blockId = :blockId ORDER BY id") suspend fun forBlockOnce(blockId: Long): List<LinkEntity>
    @Query("SELECT * FROM links WHERE blockId IN (:ids) ORDER BY id") suspend fun forBlocks(ids: List<Long>): List<LinkEntity>
}

@Dao
interface RecordDao {
    @Query("SELECT * FROM day_records WHERE date = :date") suspend fun dayRecord(date: String): DayRecordEntity?
    @Upsert suspend fun upsertDay(r: DayRecordEntity)
    @Query("SELECT * FROM day_records WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeDays(from: String, to: String): Flow<List<DayRecordEntity>>
    @Query("SELECT * FROM week_records WHERE weekStart = :weekStart") suspend fun weekRecord(weekStart: String): WeekRecordEntity?
    @Upsert suspend fun upsertWeek(r: WeekRecordEntity)
    @Query(
        "SELECT COALESCE((SELECT SUM(taskXp + questBonus) FROM day_records), 0) + " +
            "COALESCE((SELECT SUM(bonus) FROM week_records), 0)"
    )
    suspend fun sumAllXp(): Int
    @Query(
        "SELECT COALESCE((SELECT SUM(taskXp + questBonus) FROM day_records), 0) + " +
            "COALESCE((SELECT SUM(bonus) FROM week_records), 0)"
    )
    fun observeTotalXp(): Flow<Int>
    @Query("SELECT * FROM day_records WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun daysBetween(from: String, to: String): List<DayRecordEntity>
    @Query("SELECT date FROM day_records ORDER BY date") suspend fun allDayDates(): List<String>
    @Query("SELECT date FROM day_records WHERE date >= :from") suspend fun dayDatesFrom(from: String): List<String>
    @Query("DELETE FROM day_records WHERE date = :date") suspend fun deleteDay(date: String)
    @Query("SELECT * FROM week_records ORDER BY weekStart") suspend fun allWeeks(): List<WeekRecordEntity>
}

@Dao
interface BadgeDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(b: BadgeEntity)
    @Query("SELECT * FROM badges") fun observeAll(): Flow<List<BadgeEntity>>
    @Query("SELECT * FROM badges") suspend fun all(): List<BadgeEntity>
}

@Dao
interface QuestDao {
    @Query("SELECT * FROM quests WHERE date = :date ORDER BY idx") suspend fun forDate(date: String): List<QuestEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(quests: List<QuestEntity>)
    @Query("SELECT * FROM quests WHERE date BETWEEN :from AND :to ORDER BY date, idx")
    fun observeBetween(from: String, to: String): Flow<List<QuestEntity>>
}

/** Whole-table access for JSON backup export/import. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM blocks ORDER BY id") suspend fun blocks(): List<BlockEntity>
    @Query("SELECT * FROM completions ORDER BY blockId, date") suspend fun completions(): List<CompletionEntity>
    @Query("SELECT * FROM links ORDER BY id") suspend fun links(): List<LinkEntity>
    @Query("SELECT * FROM day_records ORDER BY date") suspend fun dayRecords(): List<DayRecordEntity>
    @Query("SELECT * FROM week_records ORDER BY weekStart") suspend fun weekRecords(): List<WeekRecordEntity>
    @Query("SELECT * FROM badges ORDER BY `key`") suspend fun badges(): List<BadgeEntity>
    @Query("SELECT * FROM quests ORDER BY date, idx") suspend fun quests(): List<QuestEntity>

    @Query("DELETE FROM links") suspend fun clearLinks()
    @Query("DELETE FROM completions") suspend fun clearCompletions()
    @Query("DELETE FROM blocks") suspend fun clearBlocks()
    @Query("DELETE FROM day_records") suspend fun clearDayRecords()
    @Query("DELETE FROM week_records") suspend fun clearWeekRecords()
    @Query("DELETE FROM badges") suspend fun clearBadges()
    @Query("DELETE FROM quests") suspend fun clearQuests()

    @Insert suspend fun insertBlocks(e: List<BlockEntity>)
    @Insert suspend fun insertCompletions(e: List<CompletionEntity>)
    @Insert suspend fun insertLinks(e: List<LinkEntity>)
    @Insert suspend fun insertDayRecords(e: List<DayRecordEntity>)
    @Insert suspend fun insertWeekRecords(e: List<WeekRecordEntity>)
    @Insert suspend fun insertBadges(e: List<BadgeEntity>)
    @Insert suspend fun insertQuests(e: List<QuestEntity>)
}
