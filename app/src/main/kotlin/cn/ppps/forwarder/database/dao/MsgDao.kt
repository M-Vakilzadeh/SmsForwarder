package cn.ppps.forwarder.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import cn.ppps.forwarder.database.entity.Msg
import cn.ppps.forwarder.database.entity.MsgAndLogs
import io.reactivex.Completable
import io.reactivex.Single

@Dao
interface MsgDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(msg: Msg): Long

    @Delete
    fun delete(msg: Msg): Completable

    @Query("DELETE FROM Msg where id=:id")
    fun delete(id: Long)

    @RawQuery
    fun deleteAll(sql: SupportSQLiteQuery): Int

    @Query("DELETE FROM Msg")
    fun deleteAll()

    @Query("DELETE FROM Msg where time<:time")
    fun deleteTimeAgo(time: Long)

    @Update
    fun update(msg: Msg): Completable

    @Query("SELECT * FROM Msg where id=:id")
    fun get(id: Long): Single<Msg>

    @Query("SELECT count(*) FROM Msg where type=:type")
    fun count(type: String): Single<Int>

    //Calls captured locally since the given call timestamp, with their delivery logs
    @Transaction
    @Query("SELECT * FROM Msg WHERE type='call' AND call_date_long >= :since ORDER BY call_date_long DESC")
    fun getCallMessagesSince(since: Long): List<MsgAndLogs>

    //Used to avoid queueing the same call twice (real-time, daily batch and manual sync can overlap)
    @Query("SELECT count(*) FROM Msg WHERE type='call' AND `from`=:from AND call_date_long=:date")
    fun countCall(from: String, date: Long): Int

    @Query("UPDATE Msg SET call_synced=1 WHERE type='call' AND `from`=:from AND call_date_long=:date")
    suspend fun markCallSynced(from: String, date: Long): Int

    //Atomic check+insert: two workers for the same call cannot both create a record
    @Transaction
    suspend fun insertCallOnce(msg: Msg): Long {
        if (msg.type == "call" && msg.callDateLong > 0L && countCall(msg.from, msg.callDateLong) > 0) return 0L
        return insert(msg)
    }

    @Transaction
    @Query("SELECT * FROM Msg WHERE type = :type ORDER BY id DESC")
    fun pagingSource(type: String): PagingSource<Int, MsgAndLogs>

    @Transaction
    @RawQuery(observedEntities = [MsgAndLogs::class])
    fun pagingSource(query: SupportSQLiteQuery): PagingSource<Int, MsgAndLogs>

}