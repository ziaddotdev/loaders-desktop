package app.loaders.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import app.loaders.updates.ReleaseInfo
import app.loaders.updates.Releases
import app.loaders.updates.Updater

private enum class CheckState { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED }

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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader(s.updatesApp)
        LoadersCard {
            Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
                Text(s.updatesCurrent, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text("v$APP_VERSION", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Divider()
            Column(Modifier.padding(Space.md)) {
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
                    CheckState.CHECKING -> Text(s.updatesChecking, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CheckState.DOWNLOADING -> Text(s.updatesDownloading, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CheckState.READY -> Text(s.updatesReady, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    CheckState.FAILED -> Text(message.ifBlank { s.updatesFailed }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    CheckState.IDLE -> Text(s.updatesHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (check != CheckState.AVAILABLE) {
                    WhatsNew(APP_VERSION, s, state.lang.value == app.loaders.Lang.AR)
                }
                Spacer(Modifier.height(Space.md))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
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
                                                message = if (error is app.loaders.updates.InstallNotWritable) {
                                                    s.updateNotWritable
                                                } else {
                                                    error.message ?: s.updatesFailed
                                                }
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
                                                message = if (error is app.loaders.updates.InstallNotWritable) {
                                                    s.updateNotWritable
                                                } else {
                                                    error.message ?: s.updatesFailed
                                                }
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

        Spacer(Modifier.height(Space.sm))
        Text(s.updatesPrivacy, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Space.sm))
    }
}
