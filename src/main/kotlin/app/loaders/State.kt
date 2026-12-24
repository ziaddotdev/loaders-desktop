package app.loaders

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.loaders.library.LibraryEntry
import app.loaders.library.LibraryStore
import app.loaders.ui.Appearance
import app.loaders.ui.Destination
import app.loaders.ui.SettingsPage
import app.loaders.ui.uiStrings
import java.awt.Desktop
import java.io.File
import kotlin.concurrent.thread
import javax.swing.JFileChooser
import javax.swing.UIManager

enum class ToolState { CHECKING, FETCHING, READY, FAILED }

class AppState {

    val lang = mutableStateOf(Config.lang())
    val url = mutableStateOf("")
    val quality = mutableStateOf(QualityLevels.byId(Config.qualityId()))
    val downloadDir = mutableStateOf(Config.downloadDir())
    val subtitles = mutableStateOf(Config.subtitles())
    val tasks = mutableStateListOf<DownloadTask>()
    val libraryEntries = mutableStateListOf<LibraryEntry>()
    val destination = mutableStateOf(Destination.HOME)
    val settingsPage = mutableStateOf(SettingsPage.ROOT)
    val appearance = mutableStateOf(Appearance.valueOf(Config.appearance().uppercase()))
    val concurrency = mutableStateOf(Config.concurrency())
    val container = mutableStateOf(Config.container())

    val toolState = mutableStateOf(ToolState.CHECKING)
    val engineInstalled = mutableStateOf("")
    val engineLatest = mutableStateOf("")
    /** "", "uptodate" or "fetching" - what the last engine check decided. */
    val engineNote = mutableStateOf("")
    val toolProgress = mutableStateOf(0f)
    val toolError = mutableStateOf<String?>(null)

    val notice = mutableStateOf<String?>(null)
    /** What the previous update left behind: replaced, rolled-back, busy or failed:<why>. */
    val updateResult = mutableStateOf(app.loaders.updates.Updater.readResult())
    val probing = mutableStateOf(false)
    /** Streams from the last -J probe, shown as the format list under the link field. */
    val formats = mutableStateListOf<Fmt>()
    val formatsFor = mutableStateOf("")
    val formatsLoading = mutableStateOf(false)
    /** "video" or "audio", the phone's mode toggle. */
    val formatMode = mutableStateOf("video")
    /** A specific stream the user picked instead of a preset. */
    val manualFormat = mutableStateOf<Fmt?>(null)
    val playlist = mutableStateOf<PlaylistInfo?>(null)
    val selection = mutableStateListOf<Boolean>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tools = Toolchain(AppPaths.binDir)
    private val engine = Engine(tools)
    private val library = LibraryStore()
    private var nextId = 1
    private var bootstrapped = false

    init {
        engine.maxParallel = concurrency.value
        engine.onFinished = { task -> recordInLibrary(task) }
        libraryEntries.addAll(library.all())
    }

    private fun recordInLibrary(task: DownloadTask) {
        val path = task.outputFile.value?.absolutePath ?: ""
        val size = task.outputFile.value?.length() ?: 0L
        val entry = LibraryEntry(
            id = "task-${task.id}-${System.currentTimeMillis()}",
            title = task.title.value.ifBlank { task.url },
            path = path,
            sizeBytes = size,
            quality = task.quality.label(lang.value),
            kind = if (task.quality.audioOnly) "audio" else "video",
            timestamp = System.currentTimeMillis(),
            url = task.url,
            status = if (task.status.value == TaskStatus.DONE) "done" else "failed",
            error = task.error.value ?: "",
            thumbPath = task.thumbPath.value,
        )
        library.add(entry)
        libraryEntries.clear()
        libraryEntries.addAll(library.all())
    }

    fun dismissUpdateResult() {
        updateResult.value = null
    }

    fun openEntry(entry: LibraryEntry) {
        openFile(entry.file)
    }

    fun deleteEntry(entry: LibraryEntry) {
        runCatching { if (entry.file.isFile) entry.file.delete() }
        library.remove(entry.id)
        libraryEntries.clear()
        libraryEntries.addAll(library.all())
    }

    fun isDark(): Boolean = when (appearance.value) {
        Appearance.LIGHT -> false
        Appearance.DARK -> true
        Appearance.SYSTEM -> true
    }

    fun appearanceLabel(s: app.loaders.ui.UiStrings): String = when (appearance.value) {
        Appearance.DARK -> s.appearanceDark
        Appearance.LIGHT -> s.appearanceLight
        Appearance.SYSTEM -> s.appearanceSystem
    }

    fun setAppearance(value: Appearance) {
        appearance.value = value
        Config.saveAppearance(value.name.lowercase())
    }

    fun setLang(value: Lang) {
        lang.value = value
        Config.saveLang(value)
    }

    fun setConcurrency(value: Int) {
        val next = value.coerceIn(1, 4)
        concurrency.value = next
        engine.maxParallel = next
        Config.saveConcurrency(next)
    }

    fun updateEngines() {
        if (toolState.value == ToolState.FETCHING) return
        toolState.value = ToolState.FETCHING
        toolProgress.value = 0f
        engineNote.value = ""
        scope.launch {
            // Look before downloading: on a metered connection a needless 40 MB
            // engine download is real money.
            val plan = withContext(Dispatchers.IO) { tools.planUpdate() }
            engineInstalled.value = plan.installed
            engineLatest.value = plan.latest.orEmpty()
            if (plan.upToDate) {
                if (plan.needsDeno) withContext(Dispatchers.IO) { tools.ensureDeno() }
                toolState.value = ToolState.READY
                engineNote.value = "uptodate"
                return@launch
            }
            engineNote.value = "fetching"
            val attempt = runCatching {
                withContext(Dispatchers.IO) {
                    tools.refresh()
                    tools.ensure(force = true) { _, fraction -> toolProgress.value = fraction }
                }
            }
            if (attempt.isSuccess) {
                val now = withContext(Dispatchers.IO) { tools.installedVersion() }
                if (now.isNotBlank()) engineInstalled.value = now
                toolState.value = ToolState.READY
                engineNote.value = "updated"
                toolError.value = null
            } else {
                toolState.value = ToolState.FAILED
                toolError.value = attempt.exceptionOrNull()?.message
            }
        }
    }

    fun bootstrap() {
        if (bootstrapped) return
        bootstrapped = true
        if (tools.ready()) {
            thread(name = "deno-bootstrap", isDaemon = true) { tools.ensureDeno() }
            toolState.value = ToolState.READY
            return
        }
        toolState.value = ToolState.FETCHING
        scope.launch {
            val attempt = runCatching {
                withContext(Dispatchers.IO) {
                    tools.ensure { _, fraction -> toolProgress.value = fraction }
                }
            }
            if (attempt.isSuccess) {
                toolState.value = ToolState.READY
                toolError.value = null
            } else {
                toolState.value = ToolState.FAILED
                toolError.value = attempt.exceptionOrNull()?.message ?: "unknown error"
            }
        }
    }

    fun retryTools() {
        bootstrapped = false
        toolError.value = null
        bootstrap()
    }

    fun toggleLang() {
        val next = if (lang.value == Lang.AR) Lang.EN else Lang.AR
        lang.value = next
        Config.saveLang(next)
    }

    fun setContainer(value: String) {
        container.value = value
        Config.saveContainer(value)
    }

    fun setQuality(value: Quality) {
        quality.value = value
        Config.saveQuality(value.id)
    }

    fun setSubtitles(value: Boolean) {
        subtitles.value = value
        Config.saveSubtitles(value)
    }

    fun setDownloadDir(dir: File) {
        downloadDir.value = dir
        Config.saveDownloadDir(dir)
    }

    /** Reads the link first: one entry downloads right away, more opens the picker. */
    fun startDownload() {
        val link = url.value.trim()
        if (!looksLikeUrl(link)) {
            notice.value = strings(lang.value).invalidUrl
            return
        }
        if (!tools.ready()) {
            notice.value = strings(lang.value).toolsNotReady
            return
        }
        val folderProblem = DownloadProblems.preflight(downloadDir.value, strings(lang.value))
        if (folderProblem != null) {
            notice.value = folderProblem
            return
        }
        notice.value = null
        probing.value = true
        engine.probe(link) { result ->
            probing.value = false
            result.onSuccess { items ->
                if (items.size == 1) {
                    // Download the original link, not the resolved media URL: that keeps
                    // the page's title, formats and thumbnail.
                    enqueue(link, items.first().title)
                    // The phone clears the field and goes back to the list once a
                    // download starts, so the picker collapses with it and nothing
                    // stale is left for the next link.
                    url.value = ""
                    clearFormatPanel()
                } else {
                    playlist.value = PlaylistInfo(link, items)
                    selection.clear()
                    items.forEach { selection.add(true) }
                }
            }.onFailure { error ->
                val kind = DownloadProblems.classify(error.message)
                notice.value = DownloadProblems.human(kind, strings(lang.value), downloadDir.value)
            }
        }
    }

    /** Reads the stream list for the current link so the picker can show real choices. */
    fun analyseFormats(link: String = url.value.trim()) {
        if (!looksLikeUrl(link) || formatsFor.value == link) return
        if (!tools.ready()) return
        formatsFor.value = link
        formatsLoading.value = true
        manualFormat.value = null
        engine.probeFormats(link) { list ->
            formatsLoading.value = false
            if (formatsFor.value == link) {
                formats.clear()
                formats.addAll(list)
            }
        }
    }

    /** Drops the probed list and any exact-stream pick, back to the default state. */
    fun clearFormatPanel() {
        formats.clear()
        formatsFor.value = ""
        formatsLoading.value = false
        manualFormat.value = null
    }

    fun setFormatMode(mode: String) {
        formatMode.value = mode
        manualFormat.value = null
        quality.value = if (mode == "audio") QualityLevels.byId("audio") else QualityLevels.byId("best")
        Config.saveQuality(quality.value.id)
    }

    fun pickPreset(item: Quality) {
        manualFormat.value = null
        quality.value = item
        Config.saveQuality(item.id)
    }

    fun pickFormat(item: Fmt) {
        manualFormat.value = item
    }

    fun toggleSelection(index: Int) {
        if (index in selection.indices) selection[index] = !selection[index]
    }

    fun setAllSelected(value: Boolean) {
        for (index in selection.indices) selection[index] = value
    }

    fun confirmPlaylist() {
        val info = playlist.value ?: return
        val picked = info.items.filterIndexed { index, _ -> selection.getOrNull(index) == true }
        if (picked.isEmpty()) {
            notice.value = strings(lang.value).noSelection
            return
        }
        picked.forEach { item -> enqueue(item.url, item.title) }
        playlist.value = null
        selection.clear()
        notice.value = null
        url.value = ""
        clearFormatPanel()
    }

    fun closePlaylist() {
        playlist.value = null
        selection.clear()
    }

    private fun enqueue(link: String, presetTitle: String) {
        val task = DownloadTask(
            id = nextId++,
            url = link,
            quality = quality.value,
            outDir = downloadDir.value,
            subtitles = subtitles.value,
            formatId = manualFormat.value?.takeIf { formatsFor.value == link }?.id,
            container = container.value,
        )
        if (presetTitle.isNotBlank()) task.title.value = presetTitle
        tasks.add(0, task)
        engine.enqueue(task)
    }

    fun retry(task: DownloadTask) {
        val folderProblem = DownloadProblems.preflight(task.outDir, strings(lang.value))
        if (folderProblem != null) {
            notice.value = folderProblem
            return
        }
        if (tools.ready()) engine.enqueue(task)
    }

    fun cancel(task: DownloadTask) {
        engine.cancel(task)
    }

    fun openFolder(dir: File = downloadDir.value) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir)
                }
            }
        }
    }

    fun openFile(file: File) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(file)
                }
            }
        }
    }

    fun pickFolder() {
        // Swing dialogs must not run on the Compose/AWT thread, so use a short-lived thread.
        val start = downloadDir.value
        Thread {
            runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
            val chooser = JFileChooser(start).apply {
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                dialogTitle = strings(lang.value).pickFolder
                isAcceptAllFileFilterUsed = false
            }
            if (chooser.showDialog(null, null) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFile?.let { setDownloadDir(it) }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Downloads that would be cut off by quitting right now. */
    fun runningCount(): Int = tasks.count {
        it.status.value == TaskStatus.QUEUED ||
            it.status.value == TaskStatus.DOWNLOADING ||
            it.status.value == TaskStatus.MERGING ||
            it.status.value == TaskStatus.SUBTITLES
    }

    fun shutdown() {
        tasks.forEach { task ->
            runCatching { task.process?.destroy() }
        }
    }

    private fun looksLikeUrl(value: String): Boolean =
        value.startsWith("http://") || value.startsWith("https://")
}
