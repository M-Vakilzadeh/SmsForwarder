package cn.ppps.forwarder.utils

import java.io.PrintWriter
import java.io.StringWriter

//Builds the text written to crash_*.txt: device info plus the full stack trace with its cause chain
object CrashReport {

    fun format(throwable: Throwable, threadName: String, appVersion: String, device: String, sdkInt: Int): String {
        val trace = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
        return buildString {
            append("Thread: ").append(threadName).append('\n')
            append("App: ").append(appVersion).append('\n')
            append("Device: ").append(device).append('\n')
            append("Android SDK: ").append(sdkInt).append('\n')
            append(trace).append('\n')
        }
    }
}
