package app.loaders

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Where a problem report goes. One switch, nothing else in the app decides it. */
enum class ReportTarget { WORKER, GITHUB_ISSUE, EMAIL, CLIPBOARD }

/**
 * Why a report did not reach the relay.
 *
 * [status] is the HTTP code the relay answered with, or null when the request
 * never got an answer at all (offline, DNS, timeout). [reason] is the relay's own
 * sentence from the JSON body, or the network error's message, so the screen can
 * say what actually went wrong instead of a generic line.
 */
class ReportFailure(val status: Int?, val reason: String) : Exception(reason) {
    /** The relay asks a reporter to wait when it has seen too many from one network. */
    val rateLimited: Boolean get() = status == 429
}

/** What one attempt produced: the text for the clipboard either way, and the failure when the relay did not take it. */
data class ReportAttempt(val text: String, val failure: ReportFailure?)

/**
 * One report, sent to the bug-report relay.
 *
 * The relay is a Cloudflare Worker that turns the JSON below into an issue in the
 * public repository, so nobody needs a GitHub account to report a problem and no
 * token ever ships inside the app. It reads exactly these fields (see
 * loaders-bug-report-worker/worker.js):
 *
 *   app_version   required, <= 64
 *   os            required, <= 160
 *   error_message required, <= 2000
 *   operation     optional, <= 120, "unknown" when empty
 *   timestamp     optional ISO-8601, filled by the relay when missing
 *   stack         optional, <= 8000
 *   log           optional, <= 12000
 *   report_id     optional; the relay derives one from the content, which is what
 *                 makes a double click file one issue instead of two
 *
 * There is no field for a name or an address, and none is sent: the issue is
 * public, so a reply address would be published. [description] is the person's own
 * words and travels inside error_message, above the technical part.
 */
object ErrorReport {

    const val WORKER_URL = "https://loaders-bug-report.ziadyahyazakaria.workers.dev"
    const val REPORT_PATH = "/report"

    const val REPO = "ziaddotdev/loaders-desktop"
    const val EMAIL = "ziadyahya@tutamail.com"

    /** The one place the destination is chosen. */
    val target: ReportTarget = ReportTarget.WORKER

    private const val TIMEOUT_SECONDS = 20L
    /** The relay cuts error_message at 2000; stay inside it. */
    private const val MAX_MESSAGE = 1900
    private const val MAX_LOG = 11000
    private const val LOG_LINES = 40

    /** What the report looks like when it is copied to the clipboard instead of sent. */
    fun body(
        errorText: String,
        operation: String,
        description: String = "",
        includeLog: Boolean = true,
    ): String {
        val whenText = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        val tail = if (includeLog) Log.text().lines().takeLast(LOG_LINES).joinToString("\n") else ""
        return buildString {
            if (description.isNotBlank()) {
                append(Log.scrub(description.trim())).append("\n\n---\n\n")
            }
            append("**What the app said**\n\n")
            append("```\n").append(Log.scrub(errorText.trim())).append("\n```\n\n")
            append("**When:** ").append(whenText).append('\n')
            append("**What it was doing:** ").append(Log.scrub(operation)).append('\n')
            append("**App:** ").append(app.loaders.updates.APP_VERSION)
            append(" on ").append(System.getProperty("os.name"))
            append(' ').append(System.getProperty("os.version"))
            append(" (").append(System.getProperty("os.arch")).append(")\n\n")
            if (includeLog) {
                append("**Last log lines**\n\n")
                append("```\n").append(tail).append("\n```\n")
            }
        }
    }

    fun title(errorText: String): String {
        val first = errorText.lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "problem" }
        val short = if (first.length > 90) first.take(87) + "..." else first
        return "LOADERS " + app.loaders.updates.APP_VERSION + ": " + short
    }

    /** The string the relay shows as "OS": one line, no surprises. */
    fun device(): String = listOf(
        System.getProperty("os.name").orEmpty(),
        System.getProperty("os.version").orEmpty(),
        "(" + System.getProperty("os.arch").orEmpty() + ")",
    ).joinToString(" ").replace(Regex("\\s+"), " ").trim()

    /**
     * Posts one report. Blocking: call it off the UI thread.
     * Returns the issue address the relay filed, or a [ReportFailure] saying why not.
     *
     * [url] is the relay's endpoint; the tests point it at a server of their own.
     */
    fun submit(
        errorText: String,
        operation: String,
        description: String = "",
        includeLog: Boolean = true,
        url: String = WORKER_URL + REPORT_PATH,
    ): Result<String> = try {
        Result.success(post(errorText, operation, description, includeLog, url))
    } catch (failure: ReportFailure) {
        Result.failure(failure)
    } catch (problem: Throwable) {
        // No answer at all: offline, DNS, a refused connection, the timeout above.
        Result.failure(ReportFailure(null, problem.message ?: problem.javaClass.simpleName))
    }

    private fun post(
        errorText: String,
        operation: String,
        description: String,
        includeLog: Boolean,
        url: String,
    ): String {
        // The person's words first, then a separator, then the technical part:
        // the relay puts error_message into a public issue, so it is the only
        // place their text can live.
        val message = listOf(description.trim(), errorText.trim())
            .filter { it.isNotEmpty() }
            .joinToString("\n\n---\n\n")
            .ifBlank { "manual report" }
            .let { if (it.length > MAX_MESSAGE) it.take(MAX_MESSAGE) else it }

        val fields = linkedMapOf(
            "app_version" to app.loaders.updates.APP_VERSION,
            "os" to device(),
            "operation" to operation,
            "timestamp" to LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            "error_message" to message,
        )
        if (includeLog) {
            val log = Log.text().lines().takeLast(LOG_LINES).joinToString("\n")
            if (log.isNotBlank()) fields["log"] = if (log.length > MAX_LOG) log.take(MAX_LOG) else log
        }

        val payload = fields.entries.joinToString(",", "{", "}") { (key, value) ->
            "\"" + key + "\":\"" + jsonEscape(value) + "\""
        }

        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(java.time.Duration.ofSeconds(10))
            .build()
        val request = HttpRequest.newBuilder(URI.create(url))
            .timeout(java.time.Duration.ofSeconds(TIMEOUT_SECONDS))
            .header("Content-Type", "application/json; charset=utf-8")
            .header("User-Agent", "LOADERS-desktop")
            .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        val text = response.body().orEmpty()
        if (response.statusCode() !in 200..299) {
            // The relay answers every failure with {"ok":false,"error":...,"message":...}.
            // Its own sentence is the one the person can act on, so it is what the
            // screen shows; the code alone is the fallback.
            val why = Regex("\"message\"\\s*:\\s*\"([^\"]*)\"").find(text)?.groupValues?.get(1)
            throw ReportFailure(response.statusCode(), why?.takeIf { it.isNotBlank() } ?: ("HTTP " + response.statusCode()))
        }
        Log.i("report", "report accepted by the relay: HTTP " + response.statusCode())
        return Regex("\"url\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1).orEmpty()
    }

    /** The update banner's button: send it, and hand back the text for the clipboard and how it went. */
    fun open(errorText: String, operation: String, url: String = WORKER_URL + REPORT_PATH): ReportAttempt {
        val text = body(errorText, operation)
        val failure = submit(errorText, operation, includeLog = true, url = url).exceptionOrNull()
        val report = failure as? ReportFailure
            ?: failure?.let { ReportFailure(null, it.message ?: it.javaClass.simpleName) }
        if (report != null) Log.w("report", "could not send: " + report.reason)
        return ReportAttempt(text, report)
    }

    private fun jsonEscape(value: String): String {
        val out = StringBuilder(value.length + 16)
        for (character in value) {
            when (character) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (character < ' ') {
                    out.append(String.format("\\u%04x", character.code))
                } else {
                    out.append(character)
                }
            }
        }
        return out.toString()
    }
}
