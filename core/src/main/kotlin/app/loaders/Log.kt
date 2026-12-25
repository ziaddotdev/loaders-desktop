package app.loaders

import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The app's own log: a real file on disk, levelled, rotated, and kept in the
 * data folder outside the app image, so an update cannot take it away.
 *
 * Every line is scrubbed before it is written: the user's home folder and user
 * name become ~ and user, and anything shaped like a token or a signed query
 * string is dropped. Nothing here leaves the machine on its own.
 */
object Log {

    private const val MAX_BYTES = 2L * 1024 * 1024
    private const val KEEP = 5
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    private val lock = Any()

    private val file: File get() = AppPaths.logFile

    fun d(tag: String, message: String) = write("DEBUG", tag, message)
    fun i(tag: String, message: String) = write("INFO", tag, message)
    fun w(tag: String, message: String) = write("WARN", tag, message)

    fun e(tag: String, message: String, error: Throwable? = null) = write("ERROR", tag, message, error)

    private fun write(level: String, tag: String, message: String, error: Throwable? = null) {
        val line = buildString {
            append(LocalDateTime.now().format(stamp))
            append(' ')
            append(level.padEnd(5))
            append(' ')
            append(tag)
            append(" | ")
            append(scrub(message))
            if (error != null) {
                append(" | ")
                append(error::class.java.simpleName)
                append(": ")
                append(scrub(error.message.orEmpty()))
                error.stackTrace.take(8).forEach { frame ->
                    append("\n    at ")
                    append(scrub(frame.toString()))
                }
            }
        }
        synchronized(lock) {
            runCatching {
                file.parentFile?.mkdirs()
                rotateIfNeeded()
                file.appendText(line + "\n")
            }
        }
    }

    /** Five files of at most 2 MB each; the oldest is dropped. */
    private fun rotateIfNeeded() {
        if (!file.isFile || file.length() < MAX_BYTES) return
        val dir = file.parentFile ?: return
        File(dir, "${file.name}.$KEEP").delete()
        for (n in KEEP - 1 downTo 1) {
            val from = File(dir, "${file.name}.$n")
            if (from.isFile) from.renameTo(File(dir, "${file.name}.${n + 1}"))
        }
        file.renameTo(File(dir, "${file.name}.1"))
    }

    /** The log and its rotated parts, oldest first, ready to read or send. */
    fun text(): String = runCatching {
        val parts = ArrayList<File>()
        for (n in KEEP downTo 1) {
            val rotated = File(file.parentFile, "${file.name}.$n")
            if (rotated.isFile) parts.add(rotated)
        }
        if (file.isFile) parts.add(file)
        parts.joinToString("") { it.readText() }
    }.getOrDefault("")

    /** Writes the whole log somewhere the user chose and returns that file. */
    fun saveTo(dir: File): File? = runCatching {
        dir.mkdirs()
        val out = File(dir, "LOADERS-log-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt")
        out.writeText(text())
        out.takeIf { it.isFile }
    }.getOrNull()

    /** Nothing that identifies the person or the machine goes into the file. */
    fun scrub(input: String): String {
        var out = input
        runCatching {
            val home = System.getProperty("user.home")
            if (!home.isNullOrBlank()) out = out.replace(home, "~")
            val user = System.getProperty("user.name")
            if (!user.isNullOrBlank()) out = out.replace(user, "user")
        }
        out = out.replace(Regex("(?i)(token|key|secret|password|signature)=([^&\\s]+)"), "\$1=<removed>")
        out = out.replace(Regex("(?i)Bearer\\s+[A-Za-z0-9._-]+"), "Bearer <removed>")
        return out
    }
}
