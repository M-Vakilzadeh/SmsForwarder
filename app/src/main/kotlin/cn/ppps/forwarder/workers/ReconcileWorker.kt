package cn.ppps.forwarder.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cn.ppps.forwarder.utils.JalaliDate
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.SaleCallLogsApi
import cn.ppps.forwarder.utils.SaleCallSync
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.sender.WebhookSyncUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Periodic read-only check of the last 72 hours against the sale_call_logs query API.
 *
 * It does not send duplicate batches; it only logs how many local calls are present on the server
 * and how many are still missing. The simple screen performs the user-triggered check for the
 * selected date range and shows each call's verified state.
 */
class ReconcileWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val setting = WebhookSyncUtils.resolveWebhookSetting() ?: return@withContext Result.success()
            val user = SettingUtils.extraDeviceMark.trim()
            if (user.isEmpty()) return@withContext Result.success()

            val now = System.currentTimeMillis()
            val windowStart = now - WINDOW_MILLIS
            val fromPdate = JalaliDate.key(windowStart)
            val toPdate = JalaliDate.key(now)
            when (val result = SaleCallLogsApi.fetchRange(
                setting,
                SettingUtils.saleCallLogsApiKey.trim(),
                user,
                fromPdate,
                toPdate,
            )) {
                is SaleCallLogsApi.FetchResult.Failure -> {
                    Log.w(TAG, "Server check failed: ${result.reason}")
                    if (result.retryable) Result.retry() else Result.success()
                }
                is SaleCallLogsApi.FetchResult.Success -> {
                    val calls = PhoneUtils.getCallInfoList(0, MAX_ROWS, 0, null)
                        .filter { it.dateLong >= windowStart && it.type in 1..3 }
                    val verification = SaleCallSync.reconcile(calls, result.rows)
                    Log.i(
                        TAG,
                        "Server check $fromPdate-$toPdate: ${verification.values.count { it }} synced, " +
                            "${verification.values.count { !it }} missing",
                    )
                    Result.success()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Server check error: ${e.message}", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "ReconcileWorker"
        private const val UNIQUE = "reconcile_calllog"
        private const val WINDOW_MILLIS = 72L * 60 * 60 * 1000
        private const val MAX_ROWS = 2000
        private const val PERIOD_HOURS = 6L

        fun enqueuePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(false)
                .build()
            val request = PeriodicWorkRequestBuilder<ReconcileWorker>(PERIOD_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}
