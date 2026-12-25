package app.loaders

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

/**
 * Finds yt-dlp and ffmpeg, and fetches them on first run when they are missing.
 * The only network requests the app ever makes are these two downloads (plus the
 * video download itself). Nothing about the user is sent anywhere.
 */
class Toolchain(private val binDir: File) {

    private val isWindows: Boolean = AppPaths.isWindows
    private val isMac: Boolean = System.getProperty("os.name").lowercase().let { it.contains("mac") || it.contains("darwin") }
    private val isArm: Boolean = System.getProperty("os.arch").lowercase().let { it == "aarch64" || it == "arm64" }

    private fun exeName(base: String) = if (isWindows) "$base.exe" else base

    /**
     * Tools that ship inside the package. The Linux image carries yt-dlp, ffmpeg
     * and ffprobe in lib/tools, next to the bundled runtime; the Docker image
     * puts them on PATH instead. Checked after the user's own copy (so an update
     * can still replace them) and before PATH (so a packaged build uses what it
     * was tested with).
     */
    private val bundledDir: File? = runCatching {
        val explicit = System.getProperty("loaders.tools.dir")
        val dir = if (!explicit.isNullOrBlank()) {
            File(explicit)
        } else {
            File(File(System.getProperty("java.home")).parentFile, "tools")
        }
        dir.takeIf { it.isDirectory }
    }.getOrNull()

    /** The release asset that fits this machine. yt-dlp publishes one per platform. */
    private fun ytDlpAsset(): String = when {
        isWindows -> "yt-dlp.exe"
        isMac -> "yt-dlp_macos"
        isArm -> "yt-dlp_linux_aarch64"
        else -> "yt-dlp_linux"
    }

    private fun denoAsset(): String = when {
        isWindows -> "deno-x86_64-pc-windows-msvc.zip"
        isMac && isArm -> "deno-aarch64-apple-darwin.zip"
        isMac -> "deno-x86_64-apple-darwin.zip"
        isArm -> "deno-aarch64-unknown-linux-gnu.zip"
        else -> "deno-x86_64-unknown-linux-gnu.zip"
    }

    fun ytDlp(): File? = find("yt-dlp")

    fun ffmpeg(): File? = find("ffmpeg")

    fun ffprobe(): File? = find("ffprobe")

    fun ready(): Boolean = ytDlp() != null && ffmpeg() != null

    /** The JavaScript runtime yt-dlp needs to solve YouTube signatures. */
    fun deno(): File? = find("deno")

    /**
     * Fetches deno next to the other tools. Best effort on purpose: a machine without
     * it downloads exactly as it does today, and the failure only goes to the log.
     */
    fun ensureDeno() {
        if (deno() != null) return
        runCatching {
            val target = File(binDir, exeName("deno"))
            val url = "https://github.com/denoland/deno/releases/latest/download/" + denoAsset()
            val zip = File(binDir, "deno.zip")
            download(url, zip) { }
            ZipInputStream(zip.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name == exeName("deno")) {
                        target.outputStream().use { out -> zis.copyTo(out) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            zip.delete()
            if (!isWindows) target.setExecutable(true)
        }.onFailure { Log.w("deno", "bootstrap failed: " + (it.message ?: it.javaClass.simpleName)) }
    }

    private fun find(base: String): File? {
        val name = exeName(base)
        val local = File(binDir, name)
        if (local.isFile && local.length() > 0) return local
        bundledDir?.let { dir ->
            val bundled = File(dir, name)
            if (bundled.isFile && bundled.length() > 0) return bundled
        }
        val path = System.getenv("PATH") ?: return null
        for (dir in path.split(File.pathSeparatorChar)) {
            if (dir.isBlank()) continue
            val candidate = File(dir, name)
            if (candidate.isFile) return candidate
        }
        return null
    }

    /**
     * Ensures both tools exist. [onStage] receives a stage label key and a 0..1 progress.
     */
    /** Deletes the local copies so the next ensure() downloads them again. */
    fun refresh() {
        File(binDir, exeName("yt-dlp")).delete()
        File(binDir, exeName("ffmpeg")).delete()
        File(binDir, exeName("ffprobe")).delete()
    }

    fun ensure(force: Boolean = false, onStage: (Stage, Float) -> Unit) {
        // force = the user asked for an update, so fetch the app's own copy even
        // when something on PATH would have satisfied ready().
        if (!force && ready()) {
            onStage(Stage.READY, 1f)
            return
        }
        try {
            if (force || File(binDir, exeName("yt-dlp")).let { !it.isFile || it.length() == 0L }) {
                onStage(Stage.YTDLP, 0f)
                val target = File(binDir, exeName("yt-dlp"))
                // the standalone build: the plain "yt-dlp" asset is a Python
                // zipapp that needs Python 3.11+, which is not guaranteed
                val url = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/" + ytDlpAsset()
                download(url, target) { onStage(Stage.YTDLP, it) }
                if (!isWindows) target.setExecutable(true)
            }
            // ffmpeg is only ever fetched on Windows; elsewhere it comes from PATH.
            if (isWindows && (force || File(binDir, exeName("ffmpeg")).let { !it.isFile || it.length() == 0L })) {
                onStage(Stage.FFMPEG, 0f)
                if (isWindows) {
                    val zip = File(binDir, "ffmpeg.zip")
                    download(
                        "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-win64-lgpl.zip",
                        zip,
                    ) { onStage(Stage.FFMPEG, it) }
                    extractFfmpeg(zip, binDir)
                    zip.delete()
                } else {
                    throw IOException("ffmpeg not found on PATH")
                }
            }
            ensureDeno()
            onStage(Stage.READY, 1f)
        } catch (t: Throwable) {
            onStage(Stage.FAILED, 0f)
            throw t
        }
    }


    /** The version of the yt-dlp copy on disk, or "" when there is none. */
    fun installedVersion(): String {
        val exe = ytDlp() ?: return ""
        return runCatching {
            val process = ProcessBuilder(exe.absolutePath, "--version").redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)
            // never surface arbitrary output: only a real version line counts
            output.lines().map { it.trim() }
                .lastOrNull { Regex("^\\d{4}\\.\\d{2}\\.\\d{2}").containsMatchIn(it) }
                .orEmpty()
        }.getOrDefault("")
    }

    /** The newest yt-dlp release upstream, read without downloading anything. */
    fun latestVersion(): String? = runCatching {
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build()
        val request = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest"))
            .header("User-Agent", "LOADERS-desktop")
            .header("Accept", "application/vnd.github+json")
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) return@runCatching null
        Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(response.body())?.groupValues?.get(1)?.trim()
    }.getOrNull()

    /** The newest deno release upstream, read without downloading anything. */
    fun latestDenoVersion(): String? = runCatching {
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build()
        val request = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/denoland/deno/releases/latest"))
            .header("User-Agent", "LOADERS-desktop")
            .header("Accept", "application/vnd.github+json")
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) return@runCatching null
        Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(response.body())?.groupValues?.get(1)?.trim()?.removePrefix("v")
    }.getOrNull()

    /** What the app would do if the user pressed Update, worked out before any download. */
    data class UpdatePlan(val installed: String, val latest: String?, val upToDate: Boolean, val needsDeno: Boolean)

    fun planUpdate(): UpdatePlan {
        val installed = installedVersion()
        val latest = latestVersion()
        return UpdatePlan(
            installed = installed,
            latest = latest,
            upToDate = latest != null && installed.isNotBlank() && installed == latest,
            needsDeno = deno() == null,
        )
    }

    enum class Stage { YTDLP, FFMPEG, READY, FAILED }

    private fun download(url: String, dest: File, onProgress: (Float) -> Unit) {
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .build()
        val request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "LOADERS-desktop")
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() !in 200..299) {
            throw IOException("HTTP ${response.statusCode()} from $url")
        }
        val total = response.headers().firstValueAsLong("content-length").orElse(-1L)
        dest.parentFile?.mkdirs()
        val partial = File(dest.absolutePath + ".part")
        var read = 0L
        response.body().use { input ->
            partial.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                    read += n
                    if (total > 0) onProgress((read.toDouble() / total).toFloat().coerceIn(0f, 1f))
                }
            }
        }
        Files.move(partial.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun extractFfmpeg(zip: File, outDir: File) {
        var found = 0
        ZipInputStream(zip.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val base = entry.name.substringAfterLast('/')
                if (!entry.isDirectory && (base == "ffmpeg.exe" || base == "ffprobe.exe")) {
                    File(outDir, base).outputStream().use { out -> zis.copyTo(out) }
                    found++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (found == 0) throw IOException("ffmpeg.exe not found in the archive")
    }
}
