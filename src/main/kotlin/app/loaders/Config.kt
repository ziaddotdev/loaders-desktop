package app.loaders

import java.io.File
import java.util.Properties

/** Where the app keeps its own files. Nothing leaves this machine. */
object AppPaths {
    val isWindows: Boolean = System.getProperty("os.name").lowercase().contains("win")

    private val root: File
        get() = if (isWindows) {
            File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"))
        } else {
            File(System.getenv("XDG_DATA_HOME") ?: (System.getProperty("user.home") + "/.local/share"))
        }

    /**
     * Where the user's own files live: settings, the download list, the log and
     * the engines. On Windows this is deliberately NOT the install folder
     * (%LOCALAPPDATA%\LOADERS): the updater replaces that whole folder, and
     * anything inside it would go with it. This path survives an update.
     */
    val baseDir: File by lazy {
        val dir = File(root, if (isWindows) "LOADERS-data" else "loaders").apply { mkdirs() }
        if (isWindows) migrateFromImageFolder(File(root, "LOADERS"), dir)
        dir
    }

    /** One-time carry-over from the old layout, which kept user files in the image folder. */
    private fun migrateFromImageFolder(old: File, new: File) {
        if (old.absolutePath == new.absolutePath) return
        // The folder the app is installed in, plus any folder an update moved
        // aside (LOADERS.old-<version>). A build older than 0.7.4 kept the user's
        // own files inside the app folder, so after an update from one of those
        // they are in the folder the swap set aside, not in the new one.
        val sources = buildList {
            add(old)
            old.parentFile?.listFiles()
                ?.filter { it.isDirectory && it.name.startsWith(old.name + ".old-") }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { add(it) }
        }.filter { it.isDirectory }
        for (srcDir in sources) {
            for (name in listOf("config.properties", "library.tsv", "last-run.log")) {
                val src = File(srcDir, name)
                val dst = File(new, name)
                if (src.isFile && !dst.exists()) runCatching { src.copyTo(dst) }
            }
            val oldBin = File(srcDir, "bin")
            if (oldBin.isDirectory) {
                val newBin = File(new, "bin").apply { mkdirs() }
                oldBin.listFiles()?.forEach { file ->
                    val dst = File(newBin, file.name)
                    if (file.isFile && !dst.exists()) runCatching { file.copyTo(dst) }
                }
            }
        }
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

    fun windowX(): Int? = props.getProperty("window.x")?.toIntOrNull()
    fun windowY(): Int? = props.getProperty("window.y")?.toIntOrNull()
    fun windowWidth(): Int? = props.getProperty("window.width")?.toIntOrNull()
    fun windowHeight(): Int? = props.getProperty("window.height")?.toIntOrNull()

    fun saveWindowGeometry(x: Int, y: Int, width: Int, height: Int) {
        props.setProperty("window.x", x.toString())
        props.setProperty("window.y", y.toString())
        props.setProperty("window.width", width.toString())
        props.setProperty("window.height", height.toString())
        save()
    }

    fun saveQuality(id: String) {
        props.setProperty("quality", id)
        save()
    }
}
/** Last window size and position, restored on launch and kept on a visible screen. */
data class WindowGeometry(val x: Int, val y: Int, val width: Int, val height: Int)

object WindowPrefs {
    const val MIN_WIDTH = 880
    const val MIN_HEIGHT = 600
    const val DEFAULT_WIDTH = 1120
    const val DEFAULT_HEIGHT = 780

    private fun screens(): List<java.awt.Rectangle> = runCatching {
        java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
            .screenDevices.map { it.defaultConfiguration.bounds }
    }.getOrDefault(emptyList())

    /** Saved geometry, clamped so the title bar is reachable on a monitor that exists now. */
    fun load(): WindowGeometry {
        val w = Config.windowWidth()
        val h = Config.windowHeight()
        val x = Config.windowX()
        val y = Config.windowY()
        if (w == null || h == null || x == null || y == null) return centred(screens(), DEFAULT_WIDTH, DEFAULT_HEIGHT)

        val all = screens()
        if (all.isEmpty()) return WindowGeometry(x, y, w.coerceAtLeast(MIN_WIDTH), h.coerceAtLeast(MIN_HEIGHT))
        val maxW = all.maxOf { it.width }
        val maxH = all.maxOf { it.height }
        val width = w.coerceIn(MIN_WIDTH, maxOf(MIN_WIDTH, maxW))
        val height = h.coerceIn(MIN_HEIGHT, maxOf(MIN_HEIGHT, maxH))

        // the title bar has to sit on a screen we can actually see
        val bar = java.awt.Rectangle(x, y, width, 48)
        val reachable = all.any { screen ->
            val overlap = screen.intersection(bar)
            !overlap.isEmpty && overlap.width >= 120 && overlap.height >= 24
        }
        return if (reachable) WindowGeometry(x, y, width, height) else centred(all, width, height)
    }

    private fun centred(all: List<java.awt.Rectangle>, width: Int, height: Int): WindowGeometry {
        val screen = all.firstOrNull() ?: return WindowGeometry(0, 0, width, height)
        val w = width.coerceAtMost(screen.width)
        val h = height.coerceAtMost(screen.height)
        return WindowGeometry(
            screen.x + ((screen.width - w) / 2).coerceAtLeast(0),
            screen.y + ((screen.height - h) / 2).coerceAtLeast(0),
            w,
            h,
        )
    }

    fun save(x: Int, y: Int, width: Int, height: Int) = Config.saveWindowGeometry(x, y, width, height)
}
