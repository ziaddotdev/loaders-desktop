package app.loaders.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.loaders.AppPaths
import app.loaders.AppState
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets

/**
 * The same Google Form the Android app posts to. The only things sent are what
 * the person types plus a sanitised summary: error type and stage, never video
 * names, links, paths or any other personal data.
 */
object SupportForm {
    const val FORM_URL =
        "https://docs.google.com/forms/d/e/1FAIpQLScm97Pgg9Uax5vN6RYhN-8_1snu0HFxP1FECcV20Wjee5GQcg/formResponse"
    const val FIELD_DESCRIPTION = "entry.1252026526"
    const val FIELD_VERSION = "entry.1575879192"
    const val FIELD_DEVICE = "entry.1822313894"
    const val FIELD_SUMMARY = "entry.1867772857"
    const val FIELD_EMAIL = "entry.784860377"

    fun deviceSummary(): String {
        val os = System.getProperty("os.name") ?: "unknown"
        val version = System.getProperty("os.version") ?: ""
        val arch = System.getProperty("os.arch") ?: ""
        return "$os $version ($arch)".trim()
    }

    fun submit(description: String, email: String, summary: String, version: String): Result<Unit> = runCatching {
        val fields = linkedMapOf(
            FIELD_DESCRIPTION to description,
            FIELD_VERSION to version,
            FIELD_DEVICE to deviceSummary(),
            FIELD_SUMMARY to summary,
        )
        if (email.isNotBlank()) fields[FIELD_EMAIL] = email
        val body = fields.entries.joinToString("&") { (key, value) ->
            URLEncoder.encode(key, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8)
        }
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
        val request = HttpRequest.newBuilder(URI.create(FORM_URL))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("User-Agent", "LOADERS-desktop")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..399) error("HTTP ${response.statusCode()}")
    }
}

/** Strips links, paths, titles and anything personal; keeps the error kind and stage. */
object Redactor {
    private val url = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
    private val winPath = Regex("[A-Za-z]:\\\\[^\\s\"']+")
    private val unixPath = Regex("/(?:[^\\s/]+/)+[^\\s/]*")
    private val email = Regex("[\\w.+-]+@[\\w-]+\\.[\\w.]+")
    private val quoted = Regex("[\"'][^\"']{3,}[\"']")
    private val brackets = Regex("\\[[^\\]]{3,}\\]")

    fun sanitize(message: String?, stage: String): String {
        if (message.isNullOrBlank()) return stage
        var text = message
        text = url.replace(text, "<link>")
        text = winPath.replace(text, "<path>")
        text = unixPath.replace(text, "<path>")
        text = email.replace(text, "<email>")
        text = quoted.replace(text, "<name>")
        text = brackets.replace(text, "<name>")
        text = text.replace(Regex("\\s+"), " ").trim()
        if (text.length > 240) text = text.take(240)
        return "$stage: $text"
    }
}

@Composable
fun SupportScreen(state: AppState, s: UiStrings) {
    var description by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    val version = app.loaders.updates.APP_VERSION
    val lastError = state.tasks.firstOrNull { it.status.value == app.loaders.TaskStatus.FAILED }
    val summary = Redactor.sanitize(lastError?.error?.value, if (lastError != null) "download" else "manual")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(s.supportTitle, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(Space.xxs))
        Text(s.supportIntro, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Space.md))

        LoadersCard {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it; status = "" },
                label = { Text(s.supportDescription) },
                modifier = Modifier.fillMaxWidth().height(140.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
            Spacer(Modifier.height(Space.sm))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; status = "" },
                label = { Text(s.supportEmail) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
            Spacer(Modifier.height(Space.sm))
            SwitchRow(
                icon = Icons.Outlined.Info,
                title = s.supportDiagnostics,
                subtitle = s.supportDiagnosticsDesc,
                checked = includeDiagnostics,
                onChange = { includeDiagnostics = it },
            )
            if (includeDiagnostics) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    "$version · ${SupportForm.deviceSummary()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    ltr(summary),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(Space.md))
            Row {
                Spacer(Modifier.weight(1f))
                if (status.isNotBlank()) {
                    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Space.md))
                }
                Button(
                    onClick = {
                        if (description.isBlank()) {
                            status = s.supportNeedDescription
                            return@Button
                        }
                        sending = true
                        status = ""
                        Thread {
                            val result = SupportForm.submit(
                                description = description,
                                email = email,
                                summary = if (includeDiagnostics) summary else "",
                                version = version,
                            )
                            status = if (result.isSuccess) s.supportSent else s.supportFailed
                            sending = false
                        }.apply { isDaemon = true }.start()
                    },
                    enabled = !sending,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    shape = PillShape,
                ) {
                    Text(s.supportSend)
                }
            }
        }
        Spacer(Modifier.height(Space.sm))
        Text(s.supportPrivacy, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(Space.md))
        var showLog by remember { mutableStateOf(false) }
        var copied by remember { mutableStateOf(false) }
        var savedTo by remember { mutableStateOf("") }
        val logText = remember(showLog, savedTo) { readLogTail() }
        LoadersCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.supportLogTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(s.supportLogDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { showLog = !showLog; copied = false }) {
                    Text(if (showLog) s.supportHide else s.supportShow, color = MaterialTheme.colorScheme.secondary)
                }
                TextButton(onClick = {
                    val text = readLogTail()
                    if (text.isNotBlank()) {
                        val sel = java.awt.datatransfer.StringSelection(text)
                        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
                        copied = true
                    }
                }) {
                    Text(if (copied) s.supportCopied else s.supportCopy, color = MaterialTheme.colorScheme.secondary)
                }
                TextButton(onClick = {
                    val out = app.loaders.Log.saveTo(AppPaths.defaultDownloadDir)
                    savedTo = out?.absolutePath.orEmpty()
                    if (savedTo.isNotBlank()) {
                        app.loaders.Log.i("support", "log saved to " + savedTo)
                    }
                }) {
                    Text(s.supportSave, color = MaterialTheme.colorScheme.secondary)
                }
            }
            if (savedTo.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    s.supportSaved.replace("{path}", savedTo),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showLog) {
                Spacer(Modifier.height(Space.sm))
                if (logText.isBlank()) {
                    Text(s.supportNoLog, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        ltr(logText),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}

/** The last part of the run log, for the person to read or copy. */
private fun readLogTail(): String = runCatching {
    app.loaders.Log.text().takeLast(6000)
}.getOrDefault("")
