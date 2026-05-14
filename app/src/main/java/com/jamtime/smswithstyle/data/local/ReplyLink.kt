package com.jamtime.smswithstyle.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

@Entity(tableName = "reply_links")
data class ReplyLink(
    @PrimaryKey val messageId: Long,
    val replyToMessageId: Long,
)

@Dao
interface ReplyLinkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(link: ReplyLink)

    suspend fun upsert(messageId: Long, replyToMessageId: Long) =
        insert(ReplyLink(messageId, replyToMessageId))

    @Query("SELECT replyToMessageId FROM reply_links WHERE messageId = :messageId")
    suspend fun replyTargetFor(messageId: Long): Long?
}

@Database(entities = [ReplyLink::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun replyLinks(): ReplyLinkDao
}
