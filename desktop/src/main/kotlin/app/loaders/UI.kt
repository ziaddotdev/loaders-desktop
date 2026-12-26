package app.loaders

import androidx.compose.foundation.background
import app.loaders.ui.LoadersScrollbar
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.loaders.ui.Bg
import app.loaders.ui.Card
import app.loaders.ui.CardHi
import app.loaders.ui.Danger
import app.loaders.ui.Gold
import app.loaders.ui.GoldDeep
import app.loaders.ui.Good
import app.loaders.ui.Ink
import app.loaders.ui.Line
import app.loaders.ui.PillShape
import app.loaders.ui.TextDim
import app.loaders.ui.TextMain
import app.loaders.ui.Thumb
import java.io.File


@Composable
fun LoadersApp(state: AppState, showInput: Boolean = true) {
    val lang by state.lang
    val s = strings(lang)

    LaunchedEffect(Unit) { state.bootstrap() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 28.dp, vertical = 22.dp),
    ) {
        val updateResult = state.updateResult.value
        if (updateResult != null && showInput) {
            UpdateResultBanner(updateResult, s) { state.dismissUpdateResult() }
            Spacer(Modifier.height(14.dp))
        }
        if (showInput) {
            Header(state, s)
            Spacer(Modifier.height(20.dp))
            InputCard(state, s)
        }
        if (state.toolState.value != ToolState.READY) {
            Spacer(Modifier.height(14.dp))
            ToolsBanner(state, s)
        }
        Spacer(Modifier.height(18.dp))
        val playlist = state.playlist.value
        if (playlist != null) {
            PlaylistPanel(state, s, playlist, Modifier.weight(1f))
        } else {
            DownloadList(state, s, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        FolderBar(state, s)
    }
}

@Composable
private fun UpdateResultBanner(result: String, s: Strings, onDismiss: () -> Unit) {
    // The swap script records the path it took: replaced, rolled-back, busy or
    // failed:<why>. "ok" is what 0.5.1 wrote, kept so an old result still reads.
    val failed = result.startsWith("failed")
    val busy = result == "busy"
    val rolledBack = result == "rolled-back"
    val text = when {
        busy -> s.updateBusy
        rolledBack -> s.updateRolledBack
        failed -> s.updateFailed
        else -> s.updateOk
    }
    val bad = failed || busy || rolledBack
    Surface(
        color = if (bad) Danger.copy(alpha = 0.12f) else Good.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    text,
                    color = if (bad) Danger else Good,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (bad) {
                    Spacer(Modifier.height(4.dp))
                    Text(s.updateAdvice, color = TextDim, fontSize = 11.sp)
                }
            }
            TextButton(onClick = onDismiss) { Text(s.dismiss, color = TextDim, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun Header(state: AppState, s: Strings) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column {
            Text(s.tagline, color = TextDim, fontSize = 13.sp)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { state.toggleLang() }) {
            Text(s.langButton, color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun InputCard(state: AppState, s: Strings) {
    // Read the stream list once the link settles, so the picker shows real choices.
    LaunchedEffect(state.url.value) {
        val link = state.url.value.trim()
        if (link.isNotBlank()) {
            kotlinx.coroutines.delay(700)
            state.analyseFormats(link)
        }
    }
    Surface(
        color = Card,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(16.dp)),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.url.value,
                    onValueChange = {
                        state.url.value = it
                        state.notice.value = null
                    },
                    label = { Text(s.urlLabel) },
                    placeholder = { Text(s.urlHint, color = TextDim, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold,
                        unfocusedBorderColor = Line,
                        focusedLabelColor = Gold,
                        unfocusedLabelColor = TextDim,
                        focusedTextColor = TextMain,
                        unfocusedTextColor = TextMain,
                        cursorColor = Gold,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = { state.startDownload() },
                    enabled = state.url.value.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Gold,
                        contentColor = Ink,
                        disabledContainerColor = GoldDeep.copy(alpha = 0.4f),
                        disabledContentColor = TextDim.copy(alpha = 0.9f),
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Text(s.download, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (state.url.value.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                FormatPanel(state, s)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = state.subtitles.value,
                    onCheckedChange = { state.setSubtitles(it) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Gold,
                        uncheckedColor = Line,
                        checkmarkColor = Ink,
                    ),
                )
                Spacer(Modifier.width(4.dp))
                Text(s.subtitlesLabel, color = TextDim, fontSize = 12.sp)
                if (state.probing.value) {
                    Spacer(Modifier.width(16.dp))
                    Text(s.probing, color = Gold, fontSize = 12.sp)
                }
            }
            val notice = state.notice.value
            if (notice != null) {
                Spacer(Modifier.height(8.dp))
                Text(notice, color = Danger, fontSize = 12.sp)
            }
        }
    }
}

/**
 * The phone's format picker, laid out under the link field instead of a dropdown:
 * a video/audio mode toggle, the presets as chips, and the streams the probe
 * returned as a list you can pick from directly.
 */
@Composable
private fun FormatPanel(state: AppState, s: Strings) {
    val lang = state.lang.value
    val audioMode = state.formatMode.value == "audio"
    val manual = state.manualFormat.value
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ModeChip(s.formatVideo, !audioMode) { state.setFormatMode("video") }
            Spacer(Modifier.width(8.dp))
            ModeChip(s.formatAudio, audioMode) { state.setFormatMode("audio") }
            Spacer(Modifier.weight(1f))
            if (state.formatsLoading.value) {
                Text(s.formatsLoading, color = Gold, fontSize = 11.sp)
            } else if (state.formats.isNotEmpty()) {
                Text(formatCount(state.formats.size, state.lang.value), color = TextDim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val presets = if (audioMode) {
                QualityLevels.all.filter { it.audioOnly }
            } else {
                QualityLevels.all.filter { !it.audioOnly }
            }
            presets.forEach { item ->
                val selected = manual == null && state.quality.value.id == item.id
                PresetChip(item.label(lang), selected) { state.pickPreset(item) }
            }
        }
        val formats = state.formats.filter { if (audioMode) it.audioOnly else it.hasVideo }
        if (formats.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            // Every stream has to be reachable: the list grows with the window up to
            // a point, then scrolls on its own themed scrollbar.
            val formatState = rememberLazyListState()
            Box(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                LazyColumn(
                    state = formatState,
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(formats, key = { it.id }) { item ->
                        FormatRow(
                            title = item.height?.let { "${it}p" } ?: (item.note ?: item.ext),
                            detail = formatDetail(item),
                            selected = manual?.id == item.id,
                        ) { state.pickFormat(item) }
                    }
                }
                LoadersScrollbar(
                    adapter = androidx.compose.foundation.rememberScrollbarAdapter(formatState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                )
            }
        }
    }
}

private fun formatDetail(item: Fmt): String {
    val codec = item.vcodec?.substringBefore('.')?.takeIf { it != "none" } ?: ""
    val audio = item.acodec?.substringBefore('.')?.takeIf { it != "none" } ?: ""
    val kbps = item.tbr?.let { "${it.toInt()}k" } ?: ""
    return listOf(item.ext, codec, audio, kbps).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Gold else Color.Transparent,
        shape = PillShape,
        modifier = Modifier
            .clip(PillShape)
            .border(1.dp, if (selected) Gold else Line, PillShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            label,
            color = if (selected) Ink else TextMain,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Gold.copy(alpha = 0.16f) else CardHi,
        shape = RoundedCornerShape(9.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, if (selected) Gold else Line, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            label,
            color = if (selected) Gold else TextMain,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun FormatRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Gold.copy(alpha = 0.18f) else CardHi)
            .border(1.dp, if (selected) Gold else Line, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(title, color = if (selected) Gold else TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(10.dp))
        Text(detail, color = TextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(16.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .border(2.dp, if (selected) Gold else Line, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Gold),
                )
            }
        }
    }
}

@Composable
private fun ToolsBanner(state: AppState, s: Strings) {
    val failed = state.toolState.value == ToolState.FAILED
    Surface(
        color = if (failed) Danger.copy(alpha = 0.12f) else Gold.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = if (failed) s.toolsFailed else s.toolsFetching,
                color = if (failed) Danger else Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!failed) {
                Spacer(Modifier.height(8.dp))
                GoldBar(state.toolProgress.value)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${(state.toolProgress.value * 100).toInt()}% · ${s.offlineNote}",
                    color = TextDim,
                    fontSize = 11.sp,
                )
            } else {
                Spacer(Modifier.height(6.dp))
                Text(state.toolError.value ?: "", color = TextDim, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { state.retryTools() }) {
                    Text(s.retry, color = Gold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun DownloadList(state: AppState, s: Strings, modifier: Modifier = Modifier) {
    val active = state.tasks.filter {
        it.status.value == TaskStatus.QUEUED ||
            it.status.value == TaskStatus.DOWNLOADING ||
            it.status.value == TaskStatus.MERGING ||
            it.status.value == TaskStatus.SUBTITLES
    }
    val finished = state.tasks.filter {
        it.status.value == TaskStatus.DONE ||
            it.status.value == TaskStatus.FAILED ||
            it.status.value == TaskStatus.CANCELLED
    }

    val listState = rememberLazyListState()
    Box(modifier.fillMaxWidth()) {
    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle(s.activeTitle, active.size)
        }
        if (active.isEmpty()) {
            item { EmptyRow(s.noActive) }
        } else {
            items(active, key = { it.id }) { task -> ActiveRow(task, state, s) }
        }
        item {
            Spacer(Modifier.height(6.dp))
            SectionTitle(s.doneTitle, finished.size)
        }
        if (finished.isEmpty()) {
            item { EmptyRow(s.noDone) }
        } else {
            items(finished, key = { it.id }) { task -> FinishedRow(task, state, s) }
        }
    }
    LoadersScrollbar(
        adapter = androidx.compose.foundation.rememberScrollbarAdapter(listState),
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
    )
    }
}

@Composable
private fun PlaylistPanel(state: AppState, s: Strings, info: PlaylistInfo, modifier: Modifier = Modifier) {
    Surface(
        color = Card,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(16.dp)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.playlistTitle, color = Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text(videoCount(info.items.size, state.lang.value), color = TextDim, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { state.setAllSelected(true) }) {
                    Text(s.selectAll, color = Gold, fontSize = 12.sp)
                }
                TextButton(onClick = { state.setAllSelected(false) }) {
                    Text(s.clearAll, color = TextDim, fontSize = 12.sp)
                }
            }
            Text(s.playlistHint, color = TextDim, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(info.items) { index, item ->
                    val checked = state.selection.getOrNull(index) == true
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { state.toggleSelection(index) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Gold,
                                uncheckedColor = Line,
                                checkmarkColor = Ink,
                            ),
                        )
                        Text(
                            item.title,
                            color = if (checked) TextMain else TextDim,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (item.duration.isNotBlank() && item.duration != "NA") {
                            Spacer(Modifier.width(10.dp))
                            Text(ltr(formatDuration(item.duration)), color = TextDim, fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { state.closePlaylist() }) {
                    Text(s.close, color = TextDim, fontSize = 13.sp)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { state.confirmPlaylist() },
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(s.downloadSelected, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatDuration(raw: String): String {
    val total = raw.toDoubleOrNull()?.toLong() ?: return raw
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, seconds)
    else String.format("%d:%02d", minutes, seconds)
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text("$count", color = TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun EmptyRow(text: String) {
    Surface(color = Card.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            color = TextDim,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun ActiveRow(task: DownloadTask, state: AppState, s: Strings) {
    Surface(
        color = Card,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(14.dp)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(task.thumbPath.value, Modifier.width(88.dp).height(50.dp), remote = app.loaders.ui.rememberRemoteThumb(task))
                Spacer(Modifier.width(12.dp))
                Text(
                    task.displayName,
                    color = TextMain,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(phaseText(task, s) ?: statusLabel(task.status.value, s), color = Gold, fontSize = 11.sp)
            }
            Spacer(Modifier.height(10.dp))
            val busy = task.status.value == TaskStatus.MERGING || task.status.value == TaskStatus.SUBTITLES
            if (busy) BusyBar() else GoldBar(task.progress.value)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (busy) {
                    var now by remember { mutableStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(Unit) {
                        while (true) {
                            kotlinx.coroutines.delay(1000)
                            now = System.currentTimeMillis()
                        }
                    }
                    val start = task.phaseStartedAt.value
                    val seconds = if (start > 0) ((now - start) / 1000).coerceAtLeast(0) else 0
                    Text(ltr("${seconds}s"), color = TextMain, fontSize = 11.sp)
                    Text("  ·  ${s.phaseWorking}", color = TextDim, fontSize = 11.sp)
                } else {
                    Text(ltr("${(task.progress.value * 100).toInt()}%"), color = TextMain, fontSize = 11.sp)
                }
                if (task.sizeText.value.isNotEmpty()) {
                    Text("  ·  ${ltr(task.sizeText.value)}", color = TextDim, fontSize = 11.sp)
                }
                if (task.speed.value.isNotEmpty()) {
                    Text("  ·  ${s.speedLabel} ${ltr(task.speed.value)}", color = TextDim, fontSize = 11.sp)
                }
                if (task.eta.value.isNotEmpty()) {
                    Text("  ·  ${s.etaLabel} ${ltr(task.eta.value)}", color = TextDim, fontSize = 11.sp)
                }
                Spacer(Modifier.weight(1f))
                var confirmingCancel by remember { mutableStateOf(false) }
                TextButton(onClick = { confirmingCancel = true }) {
                    Text(s.cancel, color = Danger, fontSize = 12.sp)
                }
                if (confirmingCancel) {
                    app.loaders.ui.LoadersConfirmDialog(
                        title = s.confirmCancelTitle,
                        body = s.confirmCancelBody,
                        confirmLabel = s.confirmCancel,
                        cancelLabel = s.keepIt,
                        onConfirm = {
                            confirmingCancel = false
                            state.cancel(task)
                        },
                        onDismiss = { confirmingCancel = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun FinishedRow(task: DownloadTask, state: AppState, s: Strings) {
    Surface(
        color = Card.copy(alpha = 0.85f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(task.thumbPath.value, Modifier.width(88.dp).height(50.dp), remote = app.loaders.ui.rememberRemoteThumb(task))
                Spacer(Modifier.width(12.dp))
                Text(
                    task.displayName,
                    color = TextMain,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                val color = when (task.status.value) {
                    TaskStatus.DONE -> Good
                    TaskStatus.CANCELLED -> TextDim
                    else -> Danger
                }
                Text(statusLabel(task.status.value, s), color = color, fontSize = 11.sp)
            }
            val file = task.outputFile.value
            if (file != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    ltr(file.absolutePath),
                    color = TextDim,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (task.status.value == TaskStatus.DONE && task.subtitleNote.value.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    if (task.subtitleNote.value == "subs") s.subsDone else s.subsNone,
                    color = TextDim,
                    fontSize = 10.sp,
                )
            }
            val error = task.error.value
            if (error != null && task.status.value == TaskStatus.FAILED) {
                val kind = DownloadProblems.classify(error)
                Spacer(Modifier.height(4.dp))
                Text(
                    DownloadProblems.human(kind, s, task.outDir),
                    color = Danger,
                    fontSize = 11.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (DownloadProblems.folderProblem(kind)) {
                    TextButton(onClick = { state.pickFolder() }) {
                        Text(s.changeFolder, color = Gold, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (file != null && file.isFile) {
                    TextButton(onClick = { state.openFile(file) }) {
                        Text(s.openFile, color = Gold, fontSize = 12.sp)
                    }
                    TextButton(onClick = { state.openFolder(file.parentFile ?: state.downloadDir.value) }) {
                        Text(s.openFolder, color = TextDim, fontSize = 12.sp)
                    }
                }
                if (task.status.value == TaskStatus.FAILED || task.status.value == TaskStatus.CANCELLED) {
                    TextButton(onClick = { state.retry(task) }) {
                        Text(s.retry, color = Gold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderBar(state: AppState, s: Strings) {
    Surface(color = Card, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text("${s.folderLabel}: ", color = TextDim, fontSize = 12.sp)
            Text(
                ltr(state.downloadDir.value.absolutePath),
                color = TextMain,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { state.openFolder() }) {
                Text(s.openFolder, color = Gold, fontSize = 12.sp)
            }
            TextButton(onClick = { state.pickFolder() }) {
                Text(s.changeFolder, color = TextDim, fontSize = 12.sp)
            }
        }
    }
}

/**
 * The bar for work that has no percentage: merging, converting, fetching
 * subtitles. yt-dlp reports those as stage lines, not as progress, so a moving
 * segment says "still working" instead of a number that stopped.
 */
@Composable
private fun BusyBar() {
    val transition = rememberInfiniteTransition(label = "busy")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1100, easing = LinearEasing)),
        label = "busyShift",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Line),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val segment = maxWidth * 0.34f
            Box(
                modifier = Modifier
                    .offset(x = (maxWidth - segment) * shift)
                    .width(segment)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Gold),
            )
        }
    }
}

@Composable
private fun GoldBar(progress: Float) {
    val value = progress.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Line),
    ) {
        if (value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Gold),
            )
        }
    }
}

private fun ltr(value: String): String = "\u2066" + value + "\u2069"

private fun phaseText(task: DownloadTask, s: Strings): String? = when (task.phase.value) {
    "merge" -> s.phaseMerge
    "convert" -> s.phaseConvert
    "audio" -> s.phaseAudio
    "metadata" -> s.phaseMetadata
    "thumbnail" -> s.phaseThumbnail
    "finalize" -> s.phaseFinalize
    "subtitles" -> s.statusSubtitles
    else -> null
}

private fun statusLabel(status: TaskStatus, s: Strings): String = when (status) {
    TaskStatus.QUEUED -> s.statusQueued
    TaskStatus.DOWNLOADING -> s.statusDownloading
    TaskStatus.MERGING -> s.statusMerging
    TaskStatus.SUBTITLES -> s.statusSubtitles
    TaskStatus.DONE -> s.statusFinished
    TaskStatus.FAILED -> s.statusFailed
    TaskStatus.CANCELLED -> s.statusCancelled
}
