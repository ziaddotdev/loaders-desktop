package app.loaders.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.loaders.AppState
import app.loaders.TaskStatus
import app.loaders.updates.APP_VERSION
import app.loaders.updates.Changelog
import app.loaders.updates.PackagedInstall
import app.loaders.updates.ReleaseInfo
import app.loaders.updates.Releases
import app.loaders.updates.Updater

private enum class CheckState { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED }

/**
 * Plain words for the user, the exact message for the log. A raw exception text
 * in a red line tells the user nothing, and he cannot send it back either.
 */
private fun failText(error: Throwable, s: UiStrings): String {
    app.loaders.Log.e("update", "the update did not apply", error)
    val text = error.message.orEmpty()
    return when {
        error is app.loaders.updates.InstallNotWritable -> s.updateNotWritable
        text.contains("no bundled runtime", ignoreCase = true) -> s.updateNeedsInstaller
        text.startsWith("the update has no") -> s.updateNeedsInstaller
        text.startsWith("could not move") -> s.updateNeedsInstaller
        text.contains("no installer attached", ignoreCase = true) -> s.updateNeedsInstaller
        // the red line stays in the interface language; the exact text went to
        // the log and goes into the report, where it is useful
        else -> s.updatesFailed
    }
}

/** A line of text with the real Material 3 loading indicator beside it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Working(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LoadingIndicator(
            modifier = Modifier.size(16.dp),
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.width(Space.sm))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The entry for one version, from the changelog written when that version
 * shipped. A version without an entry says so; it never gets a made-up summary.
 */
@Composable
private fun WhatsNew(version: String, s: UiStrings, arabic: Boolean) {
    val lines = Changelog.lines(version, arabic)
    Spacer(Modifier.height(Space.md))
    Text(
        s.whatsNew.replace("{v}", version),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(Space.xs))
    if (lines.isEmpty()) {
        Text(
            s.whatsNewNone,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        lines.forEach { line ->
            Row(Modifier.padding(vertical = 2.dp)) {
                Text(
                    "\u2022",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.width(Space.xs))
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun UpdatesPage(state: AppState, s: UiStrings) {
    var check by remember { mutableStateOf(CheckState.IDLE) }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var message by remember { mutableStateOf("") }

    // the Microsoft Store build has no in-app updater: the Store replaces the
    // package itself. The MSI and the zip carry no marker, so they keep it.
    val storeBuild = PackagedInstall.isStore

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.updatesApp)
        LoadersCard {
            Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
                Text(s.updatesCurrent, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text("v$APP_VERSION", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Divider()
            Column(Modifier.padding(Space.md)) {
                if (storeBuild) {
                    // the Store owns updates for this copy: say so plainly and
                    // leave the GitHub check out of the page entirely
                    Text(
                        s.updatesStore,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.md))
                    WhatsNew(APP_VERSION, s, state.lang.value == app.loaders.Lang.AR)
                } else {
                    when (check) {
                        CheckState.AVAILABLE -> {
                            val info = release
                            if (info != null) {
                                Text(
                                    s.updatesAvailable.replace("{v}", info.version),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                WhatsNew(info.version, s, state.lang.value == app.loaders.Lang.AR)
                            }
                        }
                        CheckState.UP_TO_DATE -> Text(s.updatesUpToDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CheckState.CHECKING -> Working(s.updatesChecking)
                        CheckState.DOWNLOADING -> Working(s.updatesDownloading)
                        CheckState.READY -> Text(s.updatesReady, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                        CheckState.FAILED -> {
                            Text(message.ifBlank { s.updatesFailed }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            var reported by remember { mutableStateOf(false) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    val text = app.loaders.ErrorReport.open(message.ifBlank { s.updatesFailed }, "update install")
                                    val sel = java.awt.datatransfer.StringSelection(text)
                                    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
                                    reported = true
                                }) {
                                    Text(s.reportError, color = MaterialTheme.colorScheme.secondary)
                                }
                                TextButton(onClick = {
                                    val text = app.loaders.ErrorReport.body(message.ifBlank { s.updatesFailed }, "update install")
                                    val sel = java.awt.datatransfer.StringSelection(text)
                                    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
                                    reported = true
                                }) {
                                    Text(if (reported) s.reportCopied else s.reportCopy, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                        CheckState.IDLE -> Text(s.updatesHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (check != CheckState.AVAILABLE) {
                        WhatsNew(APP_VERSION, s, state.lang.value == app.loaders.Lang.AR)
                    }
                    Spacer(Modifier.height(Space.md))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        if (check == CheckState.FAILED && release?.msiUrl != null && app.loaders.AppPaths.isWindows) {
                            val info = release
                            OutlinedButton(
                                onClick = {
                                    if (info == null) return@OutlinedButton
                                    check = CheckState.DOWNLOADING
                                    Thread {
                                        runCatching { Updater.installWithInstaller(info) { } }
                                            .onSuccess {
                                                check = CheckState.READY
                                                message = ""
                                                Thread {
                                                    Thread.sleep(800)
                                                    kotlin.system.exitProcess(0)
                                                }.apply { isDaemon = true }.start()
                                            }
                                            .onFailure { error ->
                                                check = CheckState.FAILED
                                                message = failText(error, s)
                                            }
                                    }.apply { isDaemon = true }.start()
                                },
                                shape = PillShape,
                            ) {
                                Text(s.updatesUseInstaller)
                            }
                            Spacer(Modifier.width(Space.sm))
                        }
                        Button(
                            onClick = {
                                when (check) {
                                    CheckState.AVAILABLE -> {
                                        val info = release ?: return@Button
                                        // the app exits to let the folder swap happen, so a
                                        // running download would be killed halfway
                                        val active = state.tasks.any {
                                            it.status.value == TaskStatus.QUEUED ||
                                                it.status.value == TaskStatus.DOWNLOADING ||
                                                it.status.value == TaskStatus.MERGING ||
                                                it.status.value == TaskStatus.SUBTITLES
                                        }
                                        if (active) {
                                            check = CheckState.FAILED
                                            message = s.updatesWaitDownloads
                                            return@Button
                                        }
                                        if (!Updater.canWrite(Updater.installDir())) {
                                            check = CheckState.FAILED
                                            message = s.updateNotWritable
                                            return@Button
                                        }
                                        check = CheckState.DOWNLOADING
                                        Thread {
                                            runCatching { Updater.stageAndSwap(info) { } }
                                                .onSuccess {
                                                    check = CheckState.READY
                                                    message = ""
                                                    Thread {
                                                        Thread.sleep(800)
                                                        kotlin.system.exitProcess(0)
                                                    }.apply { isDaemon = true }.start()
                                                }
                                                .onFailure { error ->
                                                    check = CheckState.FAILED
                                                    message = failText(error, s)
                                                }
                                        }.apply { isDaemon = true }.start()
                                    }
                                    else -> {
                                        check = CheckState.CHECKING
                                        Thread {
                                            runCatching { Releases.latest() }
                                                .onSuccess { info ->
                                                    release = info
                                                    check = if (info != null && Releases.isNewer(info.version)) CheckState.AVAILABLE else CheckState.UP_TO_DATE
                                                }
                                                .onFailure { error ->
                                                    check = CheckState.FAILED
                                                    message = failText(error, s)
                                                }
                                        }.apply { isDaemon = true }.start()
                                    }
                                }
                            },
                            enabled = check != CheckState.CHECKING && check != CheckState.DOWNLOADING,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            shape = PillShape,
                        ) {
                            Text(if (check == CheckState.AVAILABLE) s.updatesInstall else s.updatesCheck)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(Space.sm))
        Text(s.updatesPrivacy, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Space.sm))
    }
}
