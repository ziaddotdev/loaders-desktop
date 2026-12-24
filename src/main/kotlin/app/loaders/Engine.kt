package app.loaders

import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Runs yt-dlp as a separate process and turns its progress output into UI state.
 * No library API, no Python, no daemon: just the binary the user already has.
 */
class Engine(private val tools: Toolchain) {

    fun start(task: DownloadTask) {
        task.error.value = null
        task.progress.value = 0f
        task.speed.value = ""
        task.eta.value = ""
        task.status.value = TaskStatus.DOWNLOADING
        thread(isDaemon = true, name = "loaders-dl-${task.id}") { run(task) }
    }

    fun cancel(task: DownloadTask) {
        val process = task.process
        if (process != null) {
            runCatching { process.toHandle().descendants().forEach { it.destroy() } }
            runCatching { process.destroy() }
        }
        task.status.value = TaskStatus.CANCELLED
    }

    private fun run(task: DownloadTask) {
        val ytDlp = tools.ytDlp()
        if (ytDlp == null) {
            fail(task, "yt-dlp is missing")
            return
        }
        val ffmpeg = tools.ffmpeg()
        val command = mutableListOf<String>()
        command += ytDlp.absolutePath
        command += listOf(
            "--no-playlist",
            "--newline",
            "--no-color",
            "--no-mtime",
            "--progress",
            "--no-simulate",
            "--encoding", "utf-8",
            "--retries", "5",
            "--progress-template",
            "LOADERS|%(progress.status)s|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|" +
                "%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s|%(progress._percent_str)s",
            "--print", "before_dl:LOADERS_TITLE|%(title)s",
            "--print", "after_move:LOADERS_FILE|%(filepath)s",
            "-P", task.outDir.absolutePath,
            "-o", "%(title).150B [%(id)s].%(ext)s",
        )
        if (ffmpeg != null) {
            command += "--ffmpeg-location"
            command += ffmpeg.absolutePath
        }
        if (AppPaths.isWindows) command += "--windows-filenames"
        command += task.quality.args
        command += task.url

        try {
            val builder = ProcessBuilder(command)
                .redirectErrorStream(true)
            builder.environment()["PYTHONIOENCODING"] = "utf-8"
            val process = builder.start()
            task.process = process

            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    handleLine(line, task)
                }
            }
            val code = process.waitFor(30, TimeUnit.SECONDS).let { if (it) process.exitValue() else -1 }
            if (task.status.value == TaskStatus.CANCELLED) return
            if (code == 0) {
                task.progress.value = 1f
                task.speed.value = ""
                task.eta.value = ""
                task.status.value = TaskStatus.DONE
            } else {
                fail(task, task.error.value ?: "yt-dlp exited with code $code")
            }
        } catch (t: Throwable) {
            if (task.status.value == TaskStatus.CANCELLED) return
            fail(task, t.message ?: t.javaClass.simpleName)
        } finally {
            task.process = null
        }
    }

    private fun fail(task: DownloadTask, message: String) {
        task.error.value = message
        task.status.value = TaskStatus.FAILED
    }

    private fun handleLine(line: String, task: DownloadTask) {
        when {
            line.startsWith("LOADERS_TITLE|") -> {
                val title = line.removePrefix("LOADERS_TITLE|").trim()
                if (title.isNotEmpty() && title != "NA") task.title.value = title
            }
            line.startsWith("LOADERS_FILE|") -> {
                val path = line.removePrefix("LOADERS_FILE|").trim()
                if (path.isNotEmpty() && path != "NA") task.outputFile.value = File(path)
            }
            line.startsWith("LOADERS|") -> {
                val fields = line.split("|")
                if (fields.size >= 8) {
                    val status = fields[1]
                    val downloaded = fields[2].toDoubleOrNull() ?: 0.0
                    val total = fields[3].toDoubleOrNull() ?: fields[4].toDoubleOrNull() ?: 0.0
                    val speed = fields[5]
                    val eta = fields[6]
                    val percent = fields[7].trim().removeSuffix("%").trim().toFloatOrNull()

                    if (total > 0.0) {
                        task.progress.value = (downloaded / total).toFloat().coerceIn(0f, 1f)
                        task.sizeText.value = humanBytes(total)
                    } else if (percent != null) {
                        task.progress.value = (percent / 100f).coerceIn(0f, 1f)
                    }
                    task.speed.value = formatSpeed(speed)
                    task.eta.value = formatEta(eta)
                    if (status == "finished" && total <= 0.0) {
                        task.progress.value = 1f
                    }
                }
            }
            line.contains("[Merger]") || line.startsWith("[ExtractAudio]") -> {
                task.status.value = TaskStatus.MERGING
            }
            line.startsWith("ERROR:") -> {
                task.error.value = line.removePrefix("ERROR:").trim()
            }
        }
    }

    companion object {
        fun formatSpeed(raw: String): String {
            val bytes = raw.toDoubleOrNull() ?: return ""
            if (bytes <= 0.0) return ""
            return humanBytes(bytes) + "/s"
        }

        fun formatEta(raw: String): String {
            val total = raw.toDoubleOrNull()?.toLong() ?: return ""
            if (total <= 0L) return ""
            val hours = total / 3600
            val minutes = (total % 3600) / 60
            val seconds = total % 60
            return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, seconds)
            else String.format("%02d:%02d", minutes, seconds)
        }

        fun humanBytes(bytes: Double): String {
            val units = listOf("B", "KB", "MB", "GB", "TB")
            var value = bytes
            var index = 0
            while (value >= 1024 && index < units.lastIndex) {
                value /= 1024
                index++
            }
            return if (index == 0) "${value.toInt()} ${units[index]}" else String.format("%.1f %s", value, units[index])
        }
    }
}
