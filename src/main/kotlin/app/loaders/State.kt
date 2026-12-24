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
    val tasks = mutableStateListOf<DownloadTask>()

    val toolState = mutableStateOf(ToolState.CHECKING)
    val toolProgress = mutableStateOf(0f)
    val toolError = mutableStateOf<String?>(null)

    val notice = mutableStateOf<String?>(null)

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
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    tools.ensure { _, fraction -> toolProgress.value = fraction }
                }
            }
            if (ok.isSuccess) {
                toolState.value = ToolState.READY
                toolError.value = null
            } else {
                toolState.value = ToolState.FAILED
                toolError.value = ok.exceptionOrNull()?.message ?: "unknown error"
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

    fun setDownloadDir(dir: File) {
        downloadDir.value = dir
        Config.saveDownloadDir(dir)
    }

    fun startDownload() {
        val link = url.value.trim()
        if (!looksLikeUrl(link)) {
            notice.value = strings(lang.value).invalidUrl
            return
        }
        notice.value = null
        val task = DownloadTask(nextId++, link, quality.value, downloadDir.value)
        tasks.add(0, task)
        url.value = ""
        if (tools.ready()) {
            engine.start(task)
        } else {
            task.status.value = TaskStatus.QUEUED
            // Tools are still being fetched; start as soon as they are ready.
            scope.launch {
                while (toolState.value == ToolState.FETCHING || toolState.value == ToolState.CHECKING) {
                    kotlinx.coroutines.delay(400)
                }
                if (tools.ready()) {
                    engine.start(task)
                } else {
                    task.error.value = "download tools are not available"
                    task.status.value = TaskStatus.FAILED
                }
            }
        }
    }

    fun retry(task: DownloadTask) {
        if (tools.ready()) engine.start(task)
    }

    fun cancel(task: DownloadTask) {
        engine.cancel(task)
    }

    fun openFolder(dir: File = downloadDir.value) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().open(dir)
                    }
                }
            }
        }
    }

    fun openFile(file: File) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().open(file)
                    }
                }
            }
        }
    }

    fun pickFolder() {
        // Swing dialogs must not run on the Compose/AWT thread, so use a short-lived thread.
        val start = downloadDir.value
        Thread {
            runCatching {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
            }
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
