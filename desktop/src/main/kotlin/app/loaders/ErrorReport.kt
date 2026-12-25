package app.loaders

import java.awt.Desktop
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Where a problem report goes. One switch, nothing else in the app decides it. */
enum class ReportTarget { GITHUB_ISSUE, EMAIL, CLIPBOARD }

/**
 * One error, on its own: what the app said, when, what it was doing, and the
 * last lines of the log at that moment. Never the whole log.
 *
 * The destination is a single value below. Today it is the issue form on the
 * public repo, opened in the browser: the app carries no token and no mail
 * account. If a small Worker ever takes the token instead, only [target] and
 * [open] change.
 */
object ErrorReport {

    const val REPO = "ziaddotdev/loaders-desktop"
    const val EMAIL = "ziadyahya@tutamail.com"

    /** The one place the destination is chosen. */
    val target: ReportTarget = ReportTarget.GITHUB_ISSUE

    /** GitHub cuts a prefilled issue off well before this; stay under it. */
    private const val MAX_BODY = 4000
    private const val LOG_LINES = 20

    fun title(errorText: String): String {
        val first = errorText.lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "problem" }
        val short = if (first.length > 90) first.take(87) + "..." else first
        return "LOADERS ${app.loaders.updates.APP_VERSION}: $short"
    }

    fun body(errorText: String, operation: String): String {
        val whenText = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        val tail = Log.text().lines().takeLast(LOG_LINES).joinToString("\n")
        val text = buildString {
            append("**What the app said**\n\n")
            append("```\n").append(Log.scrub(errorText.trim())).append("\n```\n\n")
            append("**When:** ").append(whenText).append('\n')
            append("**What it was doing:** ").append(Log.scrub(operation)).append('\n')
            append("**App:** ").append(app.loaders.updates.APP_VERSION)
            append(" on ").append(System.getProperty("os.name"))
            append(' ').append(System.getProperty("os.version"))
            append(" (").append(System.getProperty("os.arch")).append(")\n\n")
            append("**Last log lines**\n\n")
            append("```\n").append(tail).append("\n```\n")
        }
        return if (text.length > MAX_BODY) text.take(MAX_BODY) + "\n... (cut)" else text
    }

    fun issueUrl(errorText: String, operation: String): String {
        val title = enc(title(errorText))
        val body = enc(body(errorText, operation))
        return "https://github.com/$REPO/issues/new?title=$title&body=$body"
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    /** Opens the report where [target] says, and returns the text for the clipboard. */
    fun open(errorText: String, operation: String): String {
        val text = body(errorText, operation)
        runCatching {
            when (target) {
                ReportTarget.GITHUB_ISSUE -> Desktop.getDesktop().browse(URI.create(issueUrl(errorText, operation)))
                ReportTarget.EMAIL -> {
                    val subject = enc(title(errorText))
                    val mail = enc(text)
                    Desktop.getDesktop().browse(URI.create("mailto:$EMAIL?subject=$subject&body=$mail"))
                }
                ReportTarget.CLIPBOARD -> Unit
            }
        }
        Log.i("report", "report opened for: " + title(errorText))
        return text
    }
}
