package cn.ppps.forwarder.database.repository

import androidx.annotation.WorkerThread
import cn.ppps.forwarder.database.dao.MsgDao
import cn.ppps.forwarder.database.entity.Msg

class MsgRepository(private val msgDao: MsgDao) {

    @WorkerThread
    suspend fun insert(msg: Msg): Long = msgDao.insert(msg)

    @WorkerThread
    suspend fun insertCallOnce(msg: Msg): Long = msgDao.insertCallOnce(msg)

    @WorkerThread
    fun delete(id: Long) = msgDao.delete(id)

    fun deleteAll() = msgDao.deleteAll()

    @WorkerThread
    fun deleteTimeAgo(time: Long) = msgDao.deleteTimeAgo(time)

    fun getCallMessagesSince(since: Long) = msgDao.getCallMessagesSince(since)

    fun hasCall(from: String, date: Long): Boolean = msgDao.countCall(from, date) > 0

    @WorkerThread
    suspend fun markCallSynced(from: String, date: Long): Int = msgDao.markCallSynced(from, date)

}