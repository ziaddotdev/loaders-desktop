package app.loaders

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference

/**
 * The three ways one report can end: the relay takes it, the relay refuses it
 * with a reason, or the request never gets an answer at all.
 *
 * The relay here is a small HTTP server on the loopback address, so these tests
 * need no network and never file a real issue. The log is left out of the
 * payload (includeLog = false) so the tests do not read or write the app's own
 * log file.
 */
class ErrorReportTest {

    private var server: HttpServer? = null

    /** Starts a relay that answers every request with [status] and [body]. */
    private fun serve(status: Int, body: String, seen: AtomicReference<String>? = null): String {
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/report") { exchange: HttpExchange ->
            seen?.set(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        http.start()
        server = http
        return "http://127.0.0.1:" + http.address.port + "/report"
    }

    @AfterEach
    fun stopServer() {
        server?.stop(0)
        server = null
    }

    @Test
    fun `a report the relay takes comes back with the issue address`() {
        val seen = AtomicReference("")
        val url = serve(
            201,
            """{"ok":true,"issue":12,"url":"https://github.com/ziaddotdev/loaders-desktop/issues/12"}""",
            seen,
        )
        val result = ErrorReport.submit(
            errorText = "the installer exited with code 1603",
            operation = "update install",
            includeLog = false,
            url = url,
        )
        assertTrue(result.isSuccess, "expected the relay to accept the report, got ${result.exceptionOrNull()}")
        assertEquals(
            "https://github.com/ziaddotdev/loaders-desktop/issues/12",
            result.getOrNull(),
        )
        val body = seen.get()
        assertTrue(body.contains("\"app_version\":\"" + app.loaders.updates.APP_VERSION + "\""), "payload: $body")
        assertTrue(body.contains("the installer exited with code 1603"), "payload: $body")
        assertTrue(body.contains("\"operation\":\"update install\""), "payload: $body")
    }

    @Test
    fun `a refused report carries the relay reason and the wait flag`() {
        val url = serve(
            429,
            """{"ok":false,"error":"rate_limited","message":"Too many reports from this network. Please try again later."}""",
        )
        val result = ErrorReport.submit("boom", "support", includeLog = false, url = url)
        val failure = result.exceptionOrNull()
        assertTrue(failure is ReportFailure, "expected a ReportFailure, got $failure")
        val report = failure as ReportFailure
        assertEquals(429, report.status)
        assertTrue(report.rateLimited, "429 must set the wait flag")
        assertTrue(
            report.reason.contains("Too many reports from this network"),
            "the relay's own sentence must survive, reason was: ${report.reason}",
        )
    }

    @Test
    fun `a report that never gets an answer fails with no status`() {
        val url = serve(201, """{"ok":true,"url":"x"}""")
        server?.stop(0)
        server = null
        val result = ErrorReport.submit("boom", "support", includeLog = false, url = url)
        val failure = result.exceptionOrNull()
        assertTrue(failure is ReportFailure, "expected a ReportFailure, got $failure")
        val report = failure as ReportFailure
        assertNull(report.status, "no answer means no status")
        assertFalse(report.rateLimited)
        assertTrue(report.reason.isNotBlank(), "a network failure still needs a reason to show")
    }

    @Test
    fun `the banner keeps the report text when the relay refuses it`() {
        val url = serve(502, """{"ok":false,"error":"github_rejected","message":"GitHub rejected the issue (HTTP 500)."}""")
        val attempt = ErrorReport.open("update to v0.7.7 could not be installed", "update install", url)
        val failure = attempt.failure
        assertTrue(failure != null, "the banner must be told the report failed")
        assertEquals(502, failure?.status ?: 0)
        assertTrue(
            failure?.reason?.contains("GitHub rejected the issue") == true,
            "reason was: ${failure?.reason}",
        )
        assertTrue(
            attempt.text.contains("update to v0.7.7 could not be installed"),
            "the clipboard text must carry the error",
        )
        assertTrue(attempt.text.contains("**What it was doing:** update install"), "text was: ${attempt.text}")
    }
}
