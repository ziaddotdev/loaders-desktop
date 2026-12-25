/*
 * LOADERS CLI - a terminal front end for the same download engine the desktop
 * app uses.
 *
 * Copyright (C) 2026 Ziad Yahya
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
 * PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package app.loaders.cli

import app.loaders.AppPaths
import app.loaders.Config
import app.loaders.DownloadProblems
import app.loaders.DownloadTask
import app.loaders.Engine
import app.loaders.Formats
import app.loaders.Fmt
import app.loaders.PlaylistItem
import app.loaders.ProblemKind
import app.loaders.QualityLevels
import app.loaders.TaskStatus
import app.loaders.Toolchain
import app.loaders.updates.APP_VERSION
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

// Exit codes. A script can tell a bad link from a full disk without reading text.
private const val EXIT_OK = 0
private const val EXIT_FAILED = 1
private const val EXIT_USAGE = 2
private const val EXIT_TOOLS = 3
private const val EXIT_FOLDER = 4
private const val EXIT_NOTHING = 5
private const val EXIT_INTERRUPTED = 130

private class UsageError(message: String) : Exception(message)

/** The task running right now, so an interrupt can stop it. */
@Volatile
private var current: DownloadTask? = null

fun main(args: Array<String>) {
    val options = Options()
    try {
        options.parse(args)
    } catch (error: UsageError) {
        System.err.println("loaders: " + error.message)
        System.err.println("run \"loaders --help\" for the list of options")
        exitProcess(EXIT_USAGE)
    }
    when {
        options.help -> { printHelp(); exitProcess(EXIT_OK) }
        options.version -> { println("loaders " + APP_VERSION); exitProcess(EXIT_OK) }
        options.paths -> { printPaths(); exitProcess(EXIT_OK) }
        options.urls.isEmpty() -> {
            System.err.println("loaders: no link given")
            System.err.println("run \"loaders --help\" for the list of options")
            exitProcess(EXIT_USAGE)
        }
    }
    // Ctrl-C: stop the download, keep the .part file, and let the shell see 130.
    Runtime.getRuntime().addShutdownHook(Thread {
        current?.let { task -> task.cancelled = true; runCatching { task.process?.destroy() } }
    })
    exitProcess(Session(options).run())
}

private class Options {
    var help = false
    var version = false
    var paths = false
    var listOnly = false
    var formatsOnly = false
    var playlist = false
    var picks: List<Int> = emptyList()
    var out: File? = null
    var qualityId = "best"
    var formatId: String? = null
    var container = "auto"
    var subtitles = true
    var json = false
    var quiet = false
    var refreshTools = false
    var ignoreSpace = false
    val urls = mutableListOf<String>()

    fun parse(args: Array<String>) {
        var index = 0
        while (index < args.size) {
            val arg = args[index]
            fun value(): String {
                index++
                if (index >= args.size) throw UsageError("$arg needs a value")
                return args[index]
            }
            when {
                arg == "-h" || arg == "--help" -> help = true
                arg == "-V" || arg == "--version" -> version = true
                arg == "--paths" -> paths = true
                arg == "--list" -> listOnly = true
                arg == "--formats" -> formatsOnly = true
                arg == "--playlist" -> playlist = true
                arg == "--json" -> json = true
                arg == "-q" || arg == "--quiet" -> quiet = true
                arg == "--refresh-tools" -> refreshTools = true
                arg == "--ignore-space" -> ignoreSpace = true
                arg == "--subtitles" -> subtitles = true
                arg == "--no-subtitles" -> subtitles = false
                arg == "-o" || arg == "--out" -> out = File(value()).absoluteFile
                arg == "-f" || arg == "--format" -> formatId = value()
                arg == "--container" -> container = value()
                arg == "-Q" || arg == "--quality" -> qualityId = value()
                arg == "--pick" -> picks = value().split(',').map { it.trim() }.filter { it.isNotEmpty() }.map {
                    it.toIntOrNull() ?: throw UsageError("--pick wants numbers, got \"$it\"")
                }
                arg == "--" -> { index++; while (index < args.size) { urls += args[index]; index++ }; continue }
                arg.startsWith("-") && arg != "-" -> throw UsageError("unknown option $arg")
                else -> urls += arg
            }
            index++
        }
        if (QualityLevels.all.none { it.id == qualityId }) {
            throw UsageError("no quality called \"$qualityId\"; the choices are " + QualityLevels.all.joinToString(", ") { it.id })
        }
        if (container !in listOf("auto", "mp4", "webm")) {
            throw UsageError("--container takes auto, mp4 or webm")
        }
        if (playlist && picks.isNotEmpty()) throw UsageError("--playlist and --pick do the same job; use one")
        for (url in urls) {
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                throw UsageError("\"$url\" is not a link")
            }
        }
    }
}

private fun printHelp() {
    println(
        """
        loaders $APP_VERSION - download a video or a playlist from the terminal

        usage:
          loaders <link> [options]
          loaders <link> [<link> ...] [options]

        where it saves:
          -o, --out DIR          folder for the files (default: ${'$'}LOADERS_DOWNLOAD_DIR,
                                 else the folder the app uses, else ~/Downloads)

        what it saves:
          -Q, --quality ID       best, bestmp4, 1080, 720, 480, audio, audiomp3
                                 (default: best)
          -f, --format ID        one exact stream from --formats, e.g. 137+140
              --container C      auto, mp4 or webm (default: auto)
              --subtitles        fetch subtitles when the site has them (default)
              --no-subtitles     do not

        playlists:
              --list             print what is behind the link, download nothing
              --playlist         download every entry
              --pick 1,3,5       download only these entries

        streams:
              --formats          print the streams behind the link and what each
                                 quality would pick, download nothing

        behaviour:
          -q, --quiet            no progress, only the result
              --json             one JSON object per line, for a script
              --refresh-tools    fetch yt-dlp and ffmpeg again
              --ignore-space     download even when the folder is nearly full
              --paths            print where settings, logs and tools live
          -V, --version          print the version
          -h, --help             this text

        exit codes:
          0  downloaded            1  the download failed
          2  bad arguments         3  yt-dlp or ffmpeg could not be found or fetched
          4  the folder is not writable or is nearly full
          5  nothing was downloaded (empty link, or a playlist without --playlist)
          130 stopped with Ctrl-C

        Progress goes to stdout: one rewritten line on a terminal, one
        "event=..." line at a time when the output is piped.

        Nothing about you is sent anywhere. The only network traffic is the video
        itself, plus yt-dlp and ffmpeg the first time they are missing.
        """.trimIndent()
    )
}

private fun printPaths() {
    println("data=" + AppPaths.baseDir.absolutePath)
    println("config=" + AppPaths.configFile.absolutePath)
    println("log=" + AppPaths.logFile.absolutePath)
    println("tools=" + AppPaths.binDir.absolutePath)
    println("downloads=" + Config.downloadDir().absolutePath)
    println("version=" + APP_VERSION)
    println("os=" + System.getProperty("os.name") + " " + System.getProperty("os.arch"))
}

private class Session(private val options: Options) {

    private val tools = Toolchain(AppPaths.binDir)
    private val engine = Engine(tools).also { it.maxParallel = 1 }
    private val out = Out(options)
    private var engineExit = EXIT_OK

    fun run(): Int {
        val folder = options.out ?: Config.downloadDir()
        if (!folder.isDirectory && !folder.mkdirs()) {
            System.err.println("loaders: cannot create " + folder.absolutePath)
            return EXIT_FOLDER
        }
        if (!folder.canWrite()) {
            System.err.println("loaders: no permission to write in " + folder.absolutePath)
            return EXIT_FOLDER
        }
        val free = folder.usableSpace
        if (!options.ignoreSpace && free in 1 until DownloadProblems.LOW_SPACE_BYTES) {
            System.err.println(
                "loaders: only " + (free / (1024 * 1024)) + " MB free in " + folder.absolutePath +
                    "; a video will not fit (use --ignore-space to try anyway)"
            )
            return EXIT_FOLDER
        }
        out.folder(folder)

        if (options.refreshTools) {
            out.stage("fetching yt-dlp and ffmpeg again")
            tools.refresh()
        }
        if (!tools.ready()) {
            out.stage("fetching yt-dlp and ffmpeg")
            val attempt = runCatching {
                tools.ensure { stage, fraction -> out.toolStage(stage.toString(), fraction) }
            }
            if (attempt.isFailure) {
                System.err.println(
                    "loaders: could not get yt-dlp and ffmpeg: " +
                        (attempt.exceptionOrNull()?.message ?: "unknown error")
                )
                return EXIT_TOOLS
            }
        }
        out.tools(tools.ytDlp(), tools.ffmpeg())

        var worst = EXIT_OK
        for (link in options.urls) {
            val code = one(link, folder)
            if (code != EXIT_OK && worst == EXIT_OK) worst = code
            if (code == EXIT_INTERRUPTED) return EXIT_INTERRUPTED
        }
        return worst
    }

    private fun one(link: String, folder: File): Int {
        if (options.formatsOnly) return listStreams(link)

        val entries = probe(link)
        if (entries == null) {
            System.err.println("loaders: could not read the link, trying to download it anyway")
        }
        if (options.listOnly) {
            printEntries(entries.orEmpty())
            return if (entries.isNullOrEmpty()) EXIT_NOTHING else EXIT_OK
        }

        if (entries != null && entries.size > 1) {
            val picked = when {
                options.playlist -> entries
                options.picks.isNotEmpty() -> options.picks.mapNotNull { number ->
                    entries.getOrNull(number - 1) ?: run {
                        System.err.println("loaders: there is no entry $number")
                        null
                    }
                }
                else -> {
                    printEntries(entries)
                    System.err.println(
                        "loaders: that link is a playlist with " + entries.size +
                            " entries and nothing was downloaded; add --playlist to take them all, or --pick 1,2"
                    )
                    return EXIT_NOTHING
                }
            }
            if (picked.isEmpty()) return EXIT_NOTHING
            var worst = EXIT_OK
            picked.forEachIndexed { position, entry ->
                out.item(position + 1, picked.size, entry.title)
                val code = download(entry.url, entry.title, folder)
                if (code != EXIT_OK && worst == EXIT_OK) worst = code
                if (code == EXIT_INTERRUPTED) return EXIT_INTERRUPTED
            }
            return worst
        }

        return download(link, entries?.firstOrNull()?.title.orEmpty(), folder)
    }

    private fun probe(link: String): List<PlaylistItem>? {
        out.stage("reading the link")
        var result: List<PlaylistItem>? = null
        val latch = CountDownLatch(1)
        engine.probe(link) { outcome ->
            result = outcome.getOrNull()
            latch.countDown()
        }
        latch.await(180, TimeUnit.SECONDS)
        return result
    }

    private fun printEntries(entries: List<PlaylistItem>) {
        if (options.json) {
            entries.forEach { entry ->
                println(jsonObject(mapOf(
                    "event" to "item",
                    "index" to (entry.index + 1).toString(),
                    "title" to entry.title,
                    "duration" to entry.duration,
                    "url" to entry.url,
                ), raw = setOf("index")))
            }
            return
        }
        entries.forEach { entry ->
            val length = if (entry.duration.isBlank() || entry.duration == "NA") "-" else entry.duration
            println((entry.index + 1).toString().padStart(3) + "  " + length.padStart(8) + "  " + entry.title)
        }
    }

    private fun listStreams(link: String): Int {
        val ytDlp = tools.ytDlp()
        if (ytDlp == null) {
            System.err.println("loaders: yt-dlp is missing")
            return EXIT_TOOLS
        }
        out.stage("reading the streams")
        val streams: List<Fmt> = runCatching { Formats.probe(ytDlp, link) }.getOrDefault(emptyList())
        if (streams.isEmpty()) {
            System.err.println("loaders: no streams came back for that link")
            return EXIT_NOTHING
        }
        if (options.json) {
            streams.forEach { stream ->
                println(jsonObject(mapOf(
                    "event" to "stream",
                    "id" to stream.id,
                    "ext" to stream.ext,
                    "height" to (stream.height?.toString() ?: ""),
                    "vcodec" to (stream.vcodec ?: ""),
                    "acodec" to (stream.acodec ?: ""),
                    "abr" to (stream.abr?.toString() ?: ""),
                    "note" to (stream.note ?: ""),
                ), raw = setOf("height", "abr")))
            }
            return EXIT_OK
        }
        println("   id          ext    size     video      audio      note")
        streams.forEach { stream ->
            println(
                "  " + stream.id.padEnd(11) +
                    " " + stream.ext.padEnd(6) +
                    " " + (stream.height?.let { "${it}p" } ?: "-").padEnd(8) +
                    " " + (stream.vcodec ?: "-").take(10).padEnd(10) +
                    " " + (stream.acodec ?: "-").take(10).padEnd(10) +
                    " " + (stream.note ?: "")
            )
        }
        println()
        println("what each quality would pick here:")
        QualityLevels.all.forEach { quality ->
            val selector = Formats.selector(streams, quality.id) ?: "(the quality's own expression)"
            println("  " + quality.id.padEnd(10) + " " + selector + "   " + quality.en)
        }
        return EXIT_OK
    }

    private fun download(link: String, knownTitle: String, folder: File): Int {
        val quality = QualityLevels.byId(options.qualityId)
        val task = DownloadTask(
            id = 1,
            url = link,
            quality = quality,
            outDir = folder,
            subtitles = options.subtitles,
            formatId = options.formatId,
            container = options.container,
        )
        if (knownTitle.isNotBlank()) task.title.value = knownTitle
        current = task
        engine.enqueue(task)

        while (true) {
            val status = task.status.value
            out.progress(task)
            if (status == TaskStatus.DONE || status == TaskStatus.FAILED || status == TaskStatus.CANCELLED) break
            Thread.sleep(150)
        }
        current = null
        val status = task.status.value
        return when (status) {
            TaskStatus.DONE -> {
                val file = task.outputFile.value
                out.done(file, task)
                EXIT_OK
            }
            TaskStatus.CANCELLED -> {
                out.stopped()
                EXIT_INTERRUPTED
            }
            else -> {
                val reason = task.error.value ?: "yt-dlp stopped without saying why"
                out.failed(reason)
                when (DownloadProblems.classify(reason)) {
                    ProblemKind.NO_SPACE, ProblemKind.NOT_WRITABLE -> EXIT_FOLDER
                    else -> EXIT_FAILED
                }
            }
        }
    }
}

/**
 * Everything the program prints. One rewritten line on a terminal, one record at
 * a time when the output is piped, or JSON when --json is set.
 */
private class Out(private val options: Options) {

    private val tty = System.console() != null
    private var lastPercent = -1
    private var lastStatus: TaskStatus? = null
    private var lastPrintAt = 0L
    private var lineOpen = false

    fun folder(dir: File) {
        if (options.json) println(jsonObject(mapOf("event" to "folder", "path" to dir.absolutePath)))
        else if (!options.quiet) println("saving to " + dir.absolutePath)
    }

    fun stage(text: String) {
        if (options.json) { println(jsonObject(mapOf("event" to "stage", "what" to text))); return }
        if (options.quiet) return
        clearLine()
        println(text)
    }

    fun toolStage(stage: String, fraction: Float) {
        if (options.json) {
            println(jsonObject(mapOf("event" to "tools", "stage" to stage, "percent" to (fraction * 100).toInt().toString()), raw = setOf("percent")))
            return
        }
        if (options.quiet) return
        if (tty) {
            print("\r" + ("getting " + stage.lowercase() + " " + (fraction * 100).toInt() + "%").padEnd(60))
            lineOpen = true
        }
    }

    fun tools(ytDlp: File?, ffmpeg: File?) {
        if (options.json) {
            println(jsonObject(mapOf("event" to "tools-ready", "yt-dlp" to (ytDlp?.absolutePath ?: ""), "ffmpeg" to (ffmpeg?.absolutePath ?: ""))))
            return
        }
        if (options.quiet) return
        clearLine()
        println("yt-dlp: " + (ytDlp?.absolutePath ?: "missing"))
        println("ffmpeg: " + (ffmpeg?.absolutePath ?: "missing"))
    }

    fun item(position: Int, total: Int, title: String) {
        if (options.json) { println(jsonObject(mapOf("event" to "entry", "position" to position.toString(), "total" to total.toString(), "title" to title), raw = setOf("position", "total"))); return }
        if (options.quiet) return
        clearLine()
        println("[" + position + "/" + total + "] " + title)
    }

    fun progress(task: DownloadTask) {
        if (options.quiet) return
        val status = task.status.value
        val percent = (task.progress.value * 100).toInt()
        val now = System.currentTimeMillis()
        if (options.json) {
            if (percent == lastPercent && status == lastStatus) return
            if (now - lastPrintAt < 500 && status == lastStatus) return
            lastPercent = percent
            lastStatus = status
            lastPrintAt = now
            println(jsonObject(mapOf(
                "event" to "progress",
                "status" to status.name,
                "percent" to percent.toString(),
                "speed" to task.speed.value,
                "eta" to task.eta.value,
            ), raw = setOf("percent")))
            return
        }
        if (tty) {
            val text = when (status) {
                TaskStatus.MERGING -> "merging (" + task.phase.value + ")"
                TaskStatus.SUBTITLES -> "subtitles"
                else -> percent.toString().padStart(3) + "%  " + task.speed.value + "  eta " + task.eta.value
            }
            print("\r" + text.padEnd(58))
            lineOpen = true
        } else {
            if (percent == lastPercent && status == lastStatus) return
            if (now - lastPrintAt < 1000 && status == lastStatus) return
            lastPercent = percent
            lastStatus = status
            lastPrintAt = now
            println(
                "event=progress percent=" + percent + " status=" + status.name +
                    " speed=" + task.speed.value.ifBlank { "-" } +
                    " eta=" + task.eta.value.ifBlank { "-" }
            )
        }
    }

    fun done(file: File?, task: DownloadTask) {
        if (options.json) {
            println(jsonObject(mapOf(
                "event" to "done",
                "file" to (file?.absolutePath ?: ""),
                "bytes" to (file?.length() ?: 0L).toString(),
                "title" to task.title.value,
            ), raw = setOf("bytes")))
            return
        }
        clearLine()
        if (file != null) {
            val size = Engine.humanBytes((file.length()).toDouble())
            println("done: " + file.absolutePath + " (" + size + ")")
        } else {
            println("done, but yt-dlp did not say where the file went")
        }
    }

    fun failed(reason: String) {
        if (options.json) { println(jsonObject(mapOf("event" to "failed", "reason" to reason))); return }
        clearLine()
        System.err.println("failed: " + reason)
    }

    fun stopped() {
        if (options.json) { println(jsonObject(mapOf("event" to "cancelled"))); return }
        clearLine()
        System.err.println("stopped")
    }

    private fun clearLine() {
        if (lineOpen) {
            print("\r" + " ".repeat(60) + "\r")
            lineOpen = false
        }
    }
}

/** A JSON object with a fixed key order, numbers left as numbers. */
private fun jsonObject(values: Map<String, String>, raw: Set<String> = emptySet()): String =
    values.entries.joinToString(",", "{", "}") { (key, value) ->
        if (key in raw && value.isNotEmpty()) {
            "\"" + key + "\":" + value
        } else {
            "\"" + key + "\":\"" + escape(value) + "\""
        }
    }

private fun escape(value: String): String {
    val out = StringBuilder(value.length + 8)
    for (character in value) {
        when (character) {
            '"' -> out.append("\\\"")
            '\\' -> out.append("\\\\")
            '\n' -> out.append("\\n")
            '\r' -> out.append("\\r")
            '\t' -> out.append("\\t")
            else -> if (character < ' ') out.append(String.format("\\u%04x", character.code)) else out.append(character)
        }
    }
    return out.toString()
}
