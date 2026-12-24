package app.loaders

import java.io.File
import java.util.Properties

/** Where the app keeps its own files. Nothing leaves this machine. */
object AppPaths {
    val isWindows: Boolean = System.getProperty("os.name").lowercase().contains("win")

    val baseDir: File by lazy {
        val root = if (isWindows) {
            System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home")
        } else {
            System.getenv("XDG_DATA_HOME") ?: (System.getProperty("user.home") + "/.local/share")
        }
        File(root, if (isWindows) "LOADERS" else "loaders").apply { mkdirs() }
    }

    val binDir: File by lazy { File(baseDir, "bin").apply { mkdirs() } }
    val configFile: File by lazy { File(baseDir, "config.properties") }
    val logFile: File by lazy { File(baseDir, "last-run.log") }

    val defaultDownloadDir: File by lazy {
        val downloads = File(System.getProperty("user.home"), "Downloads")
        if (downloads.isDirectory) downloads else File(System.getProperty("user.home"))
    }
}

object Config {
    private val props = Properties()

    init {
        runCatching {
            if (AppPaths.configFile.isFile) {
                AppPaths.configFile.inputStream().use { props.load(it) }
            }
        }
    }

    private fun save() {
        runCatching {
            AppPaths.configFile.outputStream().use { props.store(it, "LOADERS desktop") }
        }
    }

    fun downloadDir(): File {
        val raw = props.getProperty("downloadDir")
        val dir = if (raw.isNullOrBlank()) AppPaths.defaultDownloadDir else File(raw)
        if (!dir.isDirectory) dir.mkdirs()
        return if (dir.isDirectory) dir else AppPaths.defaultDownloadDir
    }

    fun saveDownloadDir(dir: File) {
        props.setProperty("downloadDir", dir.absolutePath)
        save()
    }

    fun lang(): Lang {
        val raw = props.getProperty("lang", "ar")
        return if (raw.equals("en", ignoreCase = true)) Lang.EN else Lang.AR
    }

    fun saveLang(lang: Lang) {
        props.setProperty("lang", if (lang == Lang.AR) "ar" else "en")
        save()
    }

    fun subtitles(): Boolean = props.getProperty("subtitles", "true").toBoolean()

    fun saveSubtitles(value: Boolean) {
        props.setProperty("subtitles", value.toString())
        save()
    }

    fun appearance(): String = props.getProperty("appearance", "dark")

    fun saveAppearance(value: String) {
        props.setProperty("appearance", value)
        save()
    }

    fun concurrency(): Int = (props.getProperty("concurrency", "2").toIntOrNull() ?: 2).coerceIn(1, 4)

    fun saveConcurrency(value: Int) {
        props.setProperty("concurrency", value.coerceIn(1, 4).toString())
        save()
    }

    fun qualityId(): String = props.getProperty("quality", "best")

    /** Container for merged video: "auto" (mp4 unless both streams are webm), "mp4" or "webm". */
    fun container(): String = props.getProperty("container", "auto")

    fun saveContainer(value: String) {
        props.setProperty("container", value)
        save()
    }

    fun saveQuality(id: String) {
        props.setProperty("quality", id)
        save()
    }
}
