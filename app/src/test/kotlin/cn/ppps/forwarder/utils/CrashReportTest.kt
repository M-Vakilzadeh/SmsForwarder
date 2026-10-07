package cn.ppps.forwarder.utils

import org.junit.Assert.assertTrue
import org.junit.Test

//Crash logs must carry the full stack trace and cause chain, not just the exception message
class CrashReportTest {

    @Test
    fun format_includesStackFramesAndCause() {
        val cause = IllegalStateException("root cause")
        val crash = RuntimeException("top level", cause)

        val report = CrashReport.format(crash, "main", "3.5.5(55)", "Xiaomi 23028RN4DG", 33)

        assertTrue(report, report.contains("RuntimeException: top level"))
        assertTrue(report, report.contains("at cn.ppps.forwarder.utils.CrashReportTest"))
        assertTrue(report, report.contains("Caused by: java.lang.IllegalStateException: root cause"))
        assertTrue(report, report.contains("Thread: main"))
        assertTrue(report, report.contains("App: 3.5.5(55)"))
        assertTrue(report, report.contains("Device: Xiaomi 23028RN4DG"))
        assertTrue(report, report.contains("Android SDK: 33"))
    }
}
