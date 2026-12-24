package app.loaders

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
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

    val toolState = mutableStateOf(ToolState.CHECKING)
    val toolProgress = mutableStateOf(0f)
    val toolError = mutableStateOf<String?>(null)

    val notice = mutableStateOf<String?>(null)
    val probing = mutableStateOf(false)
    val playlist = mutableStateOf<PlaylistInfo?>(null)
    val selection = mutableStateListOf<Boolean>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tools = Toolchain(AppPaths.binDir)
    private val engine = Engine(tools)
    private var nextId = 1
    private var bootstrapped = false

    fun bootstrap() {
        if (bootstrapped) return
        bootstrapped = true
        if (tools.ready()) {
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
        notice.value = null
        probing.value = true
        engine.probe(link) { result ->
            probing.value = false
            result.onSuccess { items ->
                if (items.size == 1) {
                    enqueue(items.first().url, items.first().title)
                    url.value = ""
                } else {
                    playlist.value = PlaylistInfo(link, items)
                    selection.clear()
                    items.forEach { selection.add(true) }
                }
            }.onFailure { error ->
                notice.value = error.message
            }
        }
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
        )
        if (presetTitle.isNotBlank()) task.title.value = presetTitle
        tasks.add(0, task)
        engine.enqueue(task)
    }

    fun retry(task: DownloadTask) {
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

    fun shutdown() {
        tasks.forEach { task ->
            runCatching { task.process?.destroy() }
        }
    }

    private fun looksLikeUrl(value: String): Boolean =
        value.startsWith("http://") || value.startsWith("https://")
}
