package cn.ppps.forwarder.utils

/**
 * Rate limit for full sync requests (app open and the manual sync button), so repeated taps never flood the server.
 */
object SyncThrottle {

    const val MIN_INTERVAL_MS = 30_000L

    fun shouldRequest(lastRequestAt: Long, now: Long, minIntervalMs: Long = MIN_INTERVAL_MS): Boolean {
        if (lastRequestAt <= 0L) return true
        //Clock moved backwards: allow instead of blocking sync until the old timestamp passes
        if (now < lastRequestAt) return true
        return now - lastRequestAt >= minIntervalMs
    }

    /** Whole seconds left before another request is allowed; 0 when a request can be sent now. */
    fun remainingSeconds(lastRequestAt: Long, now: Long, minIntervalMs: Long = MIN_INTERVAL_MS): Long {
        if (shouldRequest(lastRequestAt, now, minIntervalMs)) return 0L
        val remainingMs = minIntervalMs - (now - lastRequestAt)
        return (remainingMs + 999L) / 1000L
    }
}
