package app.loaders

import androidx.compose.ui.graphics.toComposeImageBitmap

import java.io.File
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Runs yt-dlp as a separate process and turns its progress output into UI state.
 * No library API, no Python, no daemon: just the binary the user already has.
 */
class Engine(private val tools: Toolchain) {

    private val queue = ArrayDeque<DownloadTask>()
    private val lock = Any()
    private var running = 0
    var maxParallel = 2

    /** Called when a task reaches DONE or FAILED, so the library can record it. */
    var onFinished: ((DownloadTask) -> Unit)? = null

    /** Queues a download. At most [maxParallel] run at a time so the network stays usable. */
    fun enqueue(task: DownloadTask) {
        synchronized(lock) {
            task.cancelled = false
            task.error.value = null
            task.subtitleNote.value = ""
            task.status.value = TaskStatus.QUEUED
            queue.addLast(task)
            pump()
        }
    }

    private fun pump() {
        synchronized(lock) {
            while (running < maxParallel && queue.isNotEmpty()) {
                val next = queue.removeFirst()
                if (next.cancelled) continue
                running++
                thread(isDaemon = true, name = "loaders-dl-${next.id}") {
                    try {
                        run(next)
                    } finally {
                        synchronized(lock) {
                            running--
                            pump()
                        }
                    }
                }
            }
        }
    }

    fun cancel(task: DownloadTask) {
        task.cancelled = true
        synchronized(lock) { queue.remove(task) }
        val process = task.process
        if (process != null) {
            runCatching { process.toHandle().descendants().forEach { it.destroy() } }
            runCatching { process.destroy() }
        }
        task.status.value = TaskStatus.CANCELLED
    }

    /**
     * Reads the entries of a link without downloading anything. One entry means a
     * single video; more than one means a playlist the user can pick from.
     */
    fun probe(url: String, onResult: (Result<List<PlaylistItem>>) -> Unit) {
        thread(isDaemon = true, name = "loaders-probe") {
            val ytDlp = tools.ytDlp()
            if (ytDlp == null) {
                onResult(Result.failure(IllegalStateException("yt-dlp is missing")))
                return@thread
            }
            val separator = '\u001f'
            val command = listOf(
                ytDlp.absolutePath,
                "--flat-playlist",
                "--no-warnings",
                "--no-color",
                "--encoding", "utf-8",
                "--print", "%(id)s\u001f%(url)s\u001f%(title)s\u001f%(duration)s",
                url,
            )
            val result = runCatching {
                val process = ProcessBuilder(command).redirectErrorStream(true).start()
                val items = mutableListOf<PlaylistItem>()
                process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    var index = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (!line.contains(separator)) continue
                        val fields = line.split(separator)
                        if (fields.size < 4) continue
                        val id = fields[0].trim()
                        val rawUrl = fields[1].trim()
                        val title = fields[2].trim().ifBlank { id }
                        val duration = fields[3].trim()
                        val link = resolveEntryUrl(url, id, rawUrl) ?: continue
                        items += PlaylistItem(id, title, duration, link, index++)
                    }
                }
                process.waitFor()
                items
            }
            result.fold(
                onSuccess = { items ->
                    if (items.isEmpty()) {
                        onResult(Result.failure(IllegalStateException("no video found behind that link")))
                    } else {
                        onResult(Result.success(items))
                    }
                },
                onFailure = { onResult(Result.failure(it)) },
            )
        }
    }

    private fun resolveEntryUrl(sourceUrl: String, id: String, entryUrl: String): String? {
        if (entryUrl.startsWith("http://") || entryUrl.startsWith("https://")) return entryUrl
        val host = runCatching { java.net.URI(sourceUrl).host ?: "" }.getOrDefault("")
        val looksLikeYoutube = host.contains("youtube.com") || host.contains("youtu.be")
        if (looksLikeYoutube && id.isNotBlank()) return "https://www.youtube.com/watch?v=$id"
        if (entryUrl.isNotBlank() && !entryUrl.contains(" ")) return entryUrl
        return null
    }

    /** Reads the stream list for the picker. No download, no side effects. */
    fun probeFormats(url: String, onResult: (List<Fmt>) -> Unit) {
        thread(isDaemon = true, name = "loaders-formats") {
            val ytDlp = tools.ytDlp()
            if (ytDlp == null) {
                onResult(emptyList())
                return@thread
            }
            onResult(runCatching { Formats.probe(ytDlp, url) }.getOrDefault(emptyList()))
        }
    }

    private fun run(task: DownloadTask) {
        val ytDlp = tools.ytDlp()
        if (ytDlp == null) {
            fail(task, "yt-dlp is missing")
            return
        }
        val ffmpeg = tools.ffmpeg()
        task.status.value = TaskStatus.DOWNLOADING

        // Probe before anything else: the exact stream ids the phone would run, the
        // picture to show while it downloads, and the title the file is named after.
        // An empty probe (a direct media URL, an unsupported site) leaves the
        // quality's own expression and the default naming in place.
        val probed = runCatching { Formats.probeDetailed(ytDlp, task.url) }.getOrNull()
        val selector = task.formatId ?: probed?.let { Formats.selector(it.formats, task.quality.id) }
        probed?.thumbnail?.let { picture ->
            task.thumbUrl.value = picture
            loadRemoteThumb(task, picture)
        }
        probed?.title?.let { title -> task.outputBase.value = outputBase(task, title) }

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
            "--socket-timeout", "25",
            "--retries", "3",
            "--fragment-retries", "3",
            "--concurrent-fragments", "4",
            "--progress-template",
            "LOADERS|%(progress.status)s|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|" +
                "%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s|%(progress._percent_str)s",
            "--write-thumbnail",
            "--convert-thumbnails", "jpg",
            "--print", "before_dl:LOADERS_TITLE|%(title)s",
            "--print", "after_move:LOADERS_FILE|%(filepath)s",
            "-P", task.outDir.absolutePath,
            "-o", if (task.outputBase.value.isNotBlank()) task.outputBase.value + ".%(ext)s" else "%(title).150B.%(ext)s",
        )
        if (ffmpeg != null) {
            command += "--ffmpeg-location"
            command += ffmpeg.absolutePath
        }
        tools.deno()?.let { runtime ->
            command += "--js-runtimes"
            command += "deno:${runtime.absolutePath}"
        }
        if (AppPaths.isWindows) command += "--windows-filenames"
        if (!selector.isNullOrBlank()) {
            task.resolvedFormat.value = selector
            command += listOf("-f", selector)
        } else {
            command += listOf("-f", task.quality.args[1])
        }
        // Container from the preference. AUTO keeps the phone's rule: mp4 unless
        // both selected streams are webm.
        val preference = task.container
        val container = when (preference) {
            "mp4", "webm" -> preference
            else -> {
                val picked = probed?.formats?.filter { f -> selector?.split("+")?.contains(f.id) == true }.orEmpty()
                val allWebm = picked.isNotEmpty() && picked.all { it.ext == "webm" }
                if (allWebm) "webm" else "mp4"
            }
        }
        val extras = task.quality.extraArgs.toMutableList()
        val mergeAt = extras.indexOf("--merge-output-format")
        if (mergeAt >= 0 && mergeAt + 1 < extras.size) {
            extras[mergeAt + 1] = container
        } else if (!task.quality.audioOnly) {
            extras += listOf("--merge-output-format", container)
        }
        command += extras
        command += task.url

        try {
            val builder = ProcessBuilder(command).redirectErrorStream(true)
            builder.environment()["PYTHONIOENCODING"] = "utf-8"
            val process = builder.start()
            task.process = process

            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    handleLine(line, task)
                }
            }
            val finished = process.waitFor(30, TimeUnit.SECONDS)
            val code = if (finished) process.exitValue() else -1
            if (task.cancelled) {
                task.status.value = TaskStatus.CANCELLED
                return
            }
            if (code != 0) {
                fail(task, task.error.value ?: "yt-dlp exited with code $code")
                return
            }
            task.progress.value = 1f
            task.speed.value = ""
            task.eta.value = ""
            // The phone's universal-playability pass: anything that is not
            // H.264/AAC in an mp4 is re-encoded to that before the file is
            // handed to the user.
            if (!task.quality.audioOnly) {
                val produced = task.outputFile.value
                val ffprobe = tools.ffprobe()
                if (produced != null && ffmpeg != null && ffprobe != null) {
                    val info = Media.probe(ffprobe, produced)
                    if (info != null && info.needsNormalisation) {
                        task.phase.value = "convert"
                        val converted = Media.normaliseToMp4(ffmpeg, produced)
                        if (converted != null) task.outputFile.value = converted
                    }
                }
            }
            task.thumbPath.value = findThumbnail(task.outputFile.value)
            if (task.subtitles) {
                task.phase.value = "subtitles"
                fetchSubtitles(ytDlp, ffmpeg, task)
            }
            if (task.cancelled) {
                task.status.value = TaskStatus.CANCELLED
                return
            }
            task.status.value = TaskStatus.DONE
            runCatching { onFinished?.invoke(task) }
        } catch (t: Throwable) {
            if (task.cancelled) {
                task.status.value = TaskStatus.CANCELLED
                return
            }
            fail(task, t.message ?: t.javaClass.simpleName)
        } finally {
            task.process = null
        }
    }

    /**
     * Second pass, on purpose: a missing or failing subtitle never touches the
     * video that already downloaded. Its exit code is ignored.
     */
    /**
     * Subtitles, the way the phone fetches them: one pass for the manual track,
     * and the auto-generated track only when the manual pass produced nothing.
     * A missing subtitle never touches the video that already landed.
     */
    /**
     * Move a task into a post-processing stage. The clock starts when the stage
     * changes, so the row can say how long the merge or the conversion has been
     * running instead of showing a percentage that stopped moving.
     */
    private fun enterPhase(task: DownloadTask, status: TaskStatus, phase: String) {
        if (task.status.value != status || task.phase.value != phase) {
            task.phaseStartedAt.value = System.currentTimeMillis()
        }
        task.status.value = status
        task.phase.value = phase
    }

    private fun fetchSubtitles(ytDlp: File, ffmpeg: File?, task: DownloadTask) {
        enterPhase(task, TaskStatus.SUBTITLES, "subtitles")
        val found = runSubtitlePass(ytDlp, ffmpeg, task, autoGenerated = false) ||
            runSubtitlePass(ytDlp, ffmpeg, task, autoGenerated = true)
        task.subtitleNote.value = if (found) "subs" else "nosubs"
    }

    private fun runSubtitlePass(ytDlp: File, ffmpeg: File?, task: DownloadTask, autoGenerated: Boolean): Boolean {
        val command = mutableListOf<String>()
        command += ytDlp.absolutePath
        command += listOf(
            "--no-playlist",
            "--no-warnings",
            "--no-color",
            "--no-mtime",
            "--skip-download",
            "--socket-timeout", "25",
            "--retries", "3",
        )
        command += if (autoGenerated) "--write-auto-subs" else "--write-subs"
        command += listOf(
            "--sub-langs", "ar.*,ar,en.*,en",
            "--sub-format", "srt/vtt/best",
            "--convert-subs", "srt",
            "--sleep-subtitles", "2",
            "-P", task.outDir.absolutePath,
            "-o", if (task.outputBase.value.isNotBlank()) task.outputBase.value + ".%(ext)s" else "%(title).150B.%(ext)s",
        )
        if (ffmpeg != null) {
            command += "--ffmpeg-location"
            command += ffmpeg.absolutePath
        }
        if (AppPaths.isWindows) command += "--windows-filenames"
        command += task.url
        val before = task.outDir.listFiles { file -> file.extension.equals("srt", true) }?.map { it.name }?.toSet().orEmpty()
        runCatching {
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    if (reader.readLine() == null) break
                }
            }
            process.waitFor(180, TimeUnit.SECONDS)
        }
        val after = task.outDir.listFiles { file -> file.extension.equals("srt", true) }?.map { it.name }?.toSet().orEmpty()
        return (after - before).isNotEmpty()
    }

    /**
     * The phone's naming: <title>.<ext>, with " (1)", " (2)" when that name is
     * taken. The extension is the container this task forces, so it is known
     * before the download starts.
     */
    private fun outputBase(task: DownloadTask, title: String): String {
        val ext = when {
            task.quality.id == "audiomp3" -> "mp3"
            task.quality.audioOnly -> "m4a"
            else -> "mp4"
        }
        val safe = title
            .replace(Regex("[\\\\/:*?\"<>|]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(140)
            .ifBlank { "video" }
        if (!AppPaths.isWindows && !canEncodeFileName(safe)) {
            CrashGuard.log("filename degraded", IllegalStateException("the filesystem cannot encode: $safe"))
        }
        var name = safe
        var index = 1
        while (File(task.outDir, "$name.$ext").exists()) {
            name = "$safe ($index)"
            index++
        }
        return File(task.outDir, name).absolutePath
    }

    /** False when the platform's file-name charset would replace characters with '?'. */
    private fun canEncodeFileName(name: String): Boolean = runCatching {
        val charset = java.nio.charset.Charset.forName(System.getProperty("sun.jnu.encoding") ?: "UTF-8")
        charset.newEncoder().canEncode(name)
    }.getOrDefault(true)

    /** yt-dlp writes the thumbnail next to the video with the same base name. */
    /**
     * Fetches the advertised picture in the background so the row has a real
     * image while the file is still downloading. Never blocks the download, and
     * a failure just leaves the placeholder.
     */
    private fun loadRemoteThumb(task: DownloadTask, url: String) {
        thread(isDaemon = true, name = "loaders-thumb-${task.id}") {
            runCatching {
                val client = java.net.http.HttpClient.newBuilder()
                    .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
                    .build()
                val request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(url))
                    .header("User-Agent", "LOADERS-desktop")
                    .GET()
                    .build()
                val response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofByteArray())
                if (response.statusCode() in 200..299) {
                    val image = org.jetbrains.skia.Image.makeFromEncoded(response.body())
                    if (!task.cancelled) task.thumbImage.value = image.toComposeImageBitmap()
                }
            }
        }
    }

    private fun findThumbnail(video: File?): String {
        if (video == null) return ""
        val base = video.nameWithoutExtension
        val dir = video.parentFile ?: return ""
        val candidates = listOf("jpg", "jpeg", "png", "webp")
        for (ext in candidates) {
            val candidate = File(dir, "$base.$ext")
            if (candidate.isFile) return candidate.absolutePath
        }
        return ""
    }

    private fun fail(task: DownloadTask, message: String) {
        task.error.value = message
        task.status.value = TaskStatus.FAILED
        runCatching { onFinished?.invoke(task) }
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
                    val percent = fields[7].trim().removeSuffix("%").trim().toFloatOrNull()

                    if (total > 0.0) {
                        task.progress.value = (downloaded / total).toFloat().coerceIn(0f, 1f)
                        task.sizeText.value = humanBytes(total)
                    } else if (percent != null) {
                        task.progress.value = (percent / 100f).coerceIn(0f, 1f)
                    }
                    task.speed.value = formatSpeed(fields[5])
                    task.eta.value = formatEta(fields[6])
                    if (status == "finished" && total <= 0.0) task.progress.value = 1f
                }
            }
            line.contains("[Merger]") -> {
                enterPhase(task, TaskStatus.MERGING, "merge")
            }
            line.startsWith("[ExtractAudio]") -> {
                enterPhase(task, TaskStatus.MERGING, "audio")
            }
            line.startsWith("[VideoConvertor]") || line.startsWith("[VideoRemuxer]") -> {
                enterPhase(task, TaskStatus.MERGING, "convert")
            }
            line.startsWith("[Metadata]") -> {
                enterPhase(task, TaskStatus.MERGING, "metadata")
            }
            line.startsWith("[EmbedThumbnail]") || line.startsWith("[ThumbnailsConvertor]") -> {
                task.phase.value = "thumbnail"
            }
            line.startsWith("[FixupM3u8]") || line.startsWith("[MoveFiles]") -> {
                enterPhase(task, TaskStatus.MERGING, "finalize")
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
