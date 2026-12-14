package cn.ppps.forwarder.utils

import android.content.Context
import cn.ppps.forwarder.R

/** Human-readable description of when unsent calls leave the phone. */
object BatchSchedule {

    fun text(context: Context): String {
        if (SettingUtils.forwardTiming != FORWARD_TIMING_DAILY) {
            return context.getString(R.string.simple_batch_realtime)
        }
        return if (SettingUtils.batchIntervalMinutes >= BATCH_INTERVAL_DAILY) {
            context.getString(R.string.simple_batch_daily, DailyTime.formatSlot(SettingUtils.dailyForwardTime))
        } else {
            context.getString(R.string.simple_batch_interval, SettingUtils.batchIntervalMinutes)
        }
    }
}
