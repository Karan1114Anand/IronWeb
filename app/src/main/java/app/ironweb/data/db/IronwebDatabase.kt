package app.ironweb.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BlockEntity::class, CompletionEntity::class, LinkEntity::class, DayRecordEntity::class,
        WeekRecordEntity::class, BadgeEntity::class, QuestEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class IronwebDatabase : RoomDatabase() {
    abstract fun blockDao(): BlockDao
    abstract fun completionDao(): CompletionDao
    abstract fun linkDao(): LinkDao
    abstract fun recordDao(): RecordDao
    abstract fun badgeDao(): BadgeDao
    abstract fun questDao(): QuestDao
    abstract fun backupDao(): BackupDao

    companion object {
        fun build(context: Context): IronwebDatabase =
            Room.databaseBuilder(context.applicationContext, IronwebDatabase::class.java, "ironweb.db").build()

        fun inMemory(context: Context): IronwebDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, IronwebDatabase::class.java).build()
    }
}
