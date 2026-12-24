package app.loaders.library

import app.loaders.AppPaths
import java.io.File
import java.util.Locale

/** One row of the library: a file that finished (or failed) downloading. */
class LibraryEntry(
    val id: String,
    val title: String,
    val path: String,
    val sizeBytes: Long,
    val quality: String,
    val kind: String,
    val timestamp: Long,
    val url: String,
    val status: String,
    val error: String,
    val thumbPath: String = "",
) {
    val file: File get() = File(path)

    val kindLabel: String get() = kind

    fun sizeText(): String = when {
        sizeBytes <= 0 -> ""
        sizeBytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", sizeBytes / 1073741824.0)
        sizeBytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", sizeBytes / 1048576.0)
        sizeBytes >= 1024L -> String.format(Locale.US, "%.0f KB", sizeBytes / 1024.0)
        else -> "$sizeBytes B"
    }
}

/**
 * Local-only history of downloads. One line per entry in a plain text file, so
 * the app can be inspected with a text editor and nothing leaves the machine.
 */
class LibraryStore(private val file: File = File(AppPaths.baseDir, "library.tsv")) {

    private val entries = mutableListOf<LibraryEntry>()

    init {
        load()
    }

    fun all(): List<LibraryEntry> = entries.toList()

    fun add(entry: LibraryEntry) {
        entries.removeAll { it.id == entry.id }
        entries.add(0, entry)
        save()
    }

    fun remove(id: String) {
        entries.removeAll { it.id == id }
        save()
    }

    fun clear() {
        entries.clear()
        save()
    }

    fun find(id: String): LibraryEntry? = entries.firstOrNull { it.id == id }

    private fun load() {
        if (!file.isFile) return
        runCatching {
            file.forEachLine { line ->
                if (line.isBlank()) return@forEachLine
                val parts = line.split('\t')
                if (parts.size < 10) return@forEachLine
                entries.add(
                    LibraryEntry(
                        id = parts[0],
                        title = unescape(parts[1]),
                        path = unescape(parts[2]),
                        sizeBytes = parts[3].toLongOrNull() ?: 0L,
                        quality = parts[4],
                        kind = parts[5],
                        timestamp = parts[6].toLongOrNull() ?: 0L,
                        url = unescape(parts[7]),
                        status = parts[8],
                        error = unescape(parts[9]),
                        thumbPath = if (parts.size > 10) unescape(parts[10]) else "",
                    ),
                )
            }
        }
    }

    private fun save() {
        runCatching {
            file.parentFile?.mkdirs()
            val text = entries.joinToString("\n") { entry ->
                listOf(
                    entry.id,
                    escape(entry.title),
                    escape(entry.path),
                    entry.sizeBytes.toString(),
                    entry.quality,
                    entry.kind,
                    entry.timestamp.toString(),
                    escape(entry.url),
                    entry.status,
                    escape(entry.error),
                    escape(entry.thumbPath),
                ).joinToString("\t")
            }
            file.writeText(text)
        }
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "")

    private fun unescape(value: String): String {
        val out = StringBuilder()
        var index = 0
        while (index < value.length) {
            val c = value[index]
            if (c == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    't' -> out.append('\t')
                    'n' -> out.append('\n')
                    '\\' -> out.append('\\')
                    else -> out.append(value[index + 1])
                }
                index += 2
            } else {
                out.append(c)
                index++
            }
        }
        return out.toString()
    }
}
