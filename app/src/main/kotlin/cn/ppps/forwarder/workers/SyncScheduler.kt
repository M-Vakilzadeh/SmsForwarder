package cn.ppps.forwarder.workers

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.SyncThrottle

/** Requests one full sync; used when the app opens and by the manual sync button. */
object SyncScheduler {

    private const val UNIQUE = "full_sync"

    /**
     * Enqueues a sync unless one is already pending/running or the last request was too recent.
     * Returns true only when a new request was actually submitted, so repeated button taps never
     * cancel/restart the worker or multiply server requests.
     */
    @Synchronized
    fun request(context: Context): Boolean {
        val now = System.currentTimeMillis()
        if (!SyncThrottle.shouldRequest(SettingUtils.lastSyncRequestTime, now)) return false
        SettingUtils.lastSyncRequestTime = now
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        //KEEP: a queued/running sync is left alone instead of being cancelled and restarted
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE, ExistingWorkPolicy.KEEP, request)
        return true
    }

    fun observe(context: Context): LiveData<List<WorkInfo>> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(UNIQUE)

    fun isActive(infos: List<WorkInfo>?): Boolean =
        infos.orEmpty().any {
            it.state == WorkInfo.State.ENQUEUED ||
                it.state == WorkInfo.State.RUNNING ||
                it.state == WorkInfo.State.BLOCKED
        }
}
