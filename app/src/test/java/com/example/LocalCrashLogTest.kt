package com.example

import com.example.data.security.LocalCrashLog
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCrashLogTest {

    @Test
    fun `formatReport redacts filesDir paths and SQL INSERT or SELECT literals`() {
        val fakeTitle = "Secret anniversary surprise gift"
        val fakePath = "/data/user/0/com.aistudio.chronicle.kqvzmt/files/attachments/abc123.enc"
        val exception = RuntimeException(
            "Failed reading $fakePath during INSERT INTO entries(title, body) VALUES ('$fakeTitle', 'private') " +
                "and SELECT title FROM entries WHERE body LIKE '%$fakeTitle%'"
        )

        val report = LocalCrashLog.formatReport(
            threadName = "main",
            throwable = exception,
            nowMillis = 1_700_000_000_000L,
            filesDirPath = "/data/user/0/com.aistudio.chronicle.kqvzmt/files"
        )

        assertFalse("Fake note title leaked into crash report: $report", report.contains(fakeTitle))
        assertFalse("Raw filesDir path leaked into crash report: $report", report.contains("abc123.enc"))
        assertTrue(report.contains("<filesDir>"))
        assertTrue(report.contains("<redacted>"))
    }
}
