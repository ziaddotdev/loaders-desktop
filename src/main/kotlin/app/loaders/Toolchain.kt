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

    private fun exeName(base: String) = if (isWindows) "$base.exe" else base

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
            val url = if (isWindows) {
                "https://github.com/denoland/deno/releases/latest/download/deno-x86_64-pc-windows-msvc.zip"
            } else {
                "https://github.com/denoland/deno/releases/latest/download/deno-x86_64-unknown-linux-gnu.zip"
            }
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
        }.onFailure { CrashGuard.log("deno bootstrap", it) }
    }

    private fun find(base: String): File? {
        val name = exeName(base)
        val local = File(binDir, name)
        if (local.isFile && local.length() > 0) return local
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

    fun ensure(onStage: (Stage, Float) -> Unit) {
        if (ready()) {
            onStage(Stage.READY, 1f)
            return
        }
        try {
            if (ytDlp() == null) {
                onStage(Stage.YTDLP, 0f)
                val target = File(binDir, exeName("yt-dlp"))
                val url = if (isWindows) {
                    "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe"
                } else {
                    "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp"
                }
                download(url, target) { onStage(Stage.YTDLP, it) }
                if (!isWindows) target.setExecutable(true)
            }
            if (ffmpeg() == null) {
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
