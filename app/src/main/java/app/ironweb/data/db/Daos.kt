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
}

@Dao
interface CompletionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(c: CompletionEntity)
    @Query("DELETE FROM completions WHERE blockId = :blockId AND date = :date") suspend fun delete(blockId: Long, date: String)
    @Query("SELECT * FROM completions WHERE date BETWEEN :from AND :to")
    fun observeBetween(from: String, to: String): Flow<List<CompletionEntity>>
    @Query("SELECT date FROM completions ORDER BY date") suspend fun allDates(): List<String>
    @Query("SELECT COUNT(*) FROM completions") suspend fun countAll(): Int
    @Query("SELECT COUNT(*) FROM completions WHERE date BETWEEN :from AND :to") suspend fun countBetween(from: String, to: String): Int
}

@Dao
interface LinkDao {
    @Query("SELECT * FROM links WHERE blockId = :blockId ORDER BY id") fun forBlock(blockId: Long): Flow<List<LinkEntity>>
    @Upsert suspend fun upsert(l: LinkEntity): Long
    @Query("DELETE FROM links WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT COUNT(*) FROM links WHERE finishedDate IS NOT NULL") suspend fun countFinished(): Int
    @Query("SELECT COUNT(*) FROM links WHERE finishedDate = :date") suspend fun countFinishedOn(date: String): Int
    @Query("SELECT COUNT(*) FROM links WHERE blockId IN (:ids)") suspend fun countForBlocks(ids: List<Long>): Int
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
}
