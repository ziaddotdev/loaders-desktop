package app.loaders.updates

import app.loaders.AppPaths
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream

const val APP_VERSION = "0.5.1"
const val REPO = "ziaddotdev/loaders-desktop-releases"

data class ReleaseInfo(
    val tag: String,
    val name: String,
    val notes: String,
    val zipUrl: String?,
) {
    val version: String get() = tag.removePrefix("v").removePrefix("V")
}

/**
 * Reads the latest release from GitHub. A plain read: no account, no token, no
 * telemetry, and nothing about the user is sent.
 */
object Releases {

    fun latest(): ReleaseInfo? {
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()
        val request = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/$REPO/releases/latest"))
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LOADERS-desktop")
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) throw IOException("GitHub answered ${response.statusCode()}")
        val body = response.body()
        val tag = jsonString(body, "tag_name") ?: throw IOException("no tag in the release")
        val name = jsonString(body, "name") ?: tag
        val notes = jsonString(body, "body") ?: ""
        val zipUrl = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.zip)\"")
            .find(body)?.groupValues?.get(1)
        return ReleaseInfo(tag, name, notes, zipUrl)
    }

    /** Minimal JSON string reader: enough for the few fields above. */
    private fun jsonString(json: String, key: String): String? {
        val marker = "\"$key\""
        val start = json.indexOf(marker)
        if (start < 0) return null
        var index = json.indexOf(':', start + marker.length)
        if (index < 0) return null
        index++
        while (index < json.length && json[index].isWhitespace()) index++
        if (index >= json.length || json[index] != '"') return null
        index++
        val out = StringBuilder()
        while (index < json.length) {
            val c = json[index]
            when {
                c == '\\' && index + 1 < json.length -> {
                    when (val next = json[index + 1]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'u' -> {
                            val hex = json.substring(index + 2, minOf(index + 6, json.length))
                            out.append(hex.toIntOrNull(16)?.toChar() ?: '?')
                            index += 4
                        }
                        else -> out.append(next)
                    }
                    index += 2
                }
                c == '"' -> return out.toString()
                else -> {
                    out.append(c)
                    index++
                }
            }
        }
        return out.toString()
    }

    fun isNewer(latest: String, current: String = APP_VERSION): Boolean {
        fun parts(value: String) = value.removePrefix("v").split('.', '-', '+')
            .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }
}

/**
 * In-app update: the running exe cannot replace itself on Windows, so the new
 * build is unpacked to a temp folder and a small .bat waits for this process to
 * exit, copies the files over and starts the app again. Nothing is touched
 * until the download and the unpack both succeeded.
 */
class InstallNotWritable(val dir: File) : IOException("not writable: " + dir.absolutePath)

object Updater {

    fun installDir(): File {
        val codeSource = Updater::class.java.protectionDomain?.codeSource?.location
        val jar = codeSource?.let { runCatching { File(it.toURI()) }.getOrNull() }
        val appDir = jar?.parentFile
        return appDir?.parentFile ?: AppPaths.baseDir
    }

    /** Result the .bat leaves behind for the next launch to read. */
    fun resultFile(): File = File(AppPaths.baseDir, "update-result.txt")

    fun readResult(): String? {
        val file = resultFile()
        if (!file.isFile) return null
        val text = runCatching { file.readText().trim() }.getOrDefault("")
        runCatching { file.delete() }
        return text.ifBlank { null }
    }

    /** Can this process actually write into the install folder? */
    fun canWrite(dir: File): Boolean = runCatching {
        dir.mkdirs()
        val probe = File(dir, ".loaders-write-test")
        probe.writeText("ok")
        probe.delete()
        true
    }.getOrDefault(false)

    fun stageAndSwap(release: ReleaseInfo, onStage: (String) -> Unit): File {
        val zipUrl = release.zipUrl ?: throw IOException("this release has no zip attached")
        val work = File(System.getProperty("java.io.tmpdir"), "loaders-update-${release.version}").apply {
            deleteRecursively()
            mkdirs()
        }
        val zip = File(work, "update.zip")
        onStage("download")
        download(zipUrl, zip)
        onStage("unpack")
        val staging = File(work, "app").apply { mkdirs() }
        unzip(zip, staging)
        onStage("swap")
        val install = installDir()
        // Refuse before anything closes: a folder we cannot write to would leave the
        // person with a closed app and no explanation.
        if (!canWrite(install)) throw InstallNotWritable(install)
        val bat = writeSwapScript(staging, install)
        launchSwap(bat)
        return bat
    }

    private fun download(url: String, target: File) {
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build()
        val request = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "LOADERS-desktop").build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() !in 200..299) throw IOException("HTTP ${response.statusCode()}")
        val partial = File(target.absolutePath + ".part")
        response.body().use { input -> partial.outputStream().use { output -> input.copyTo(output) } }
        Files.move(partial.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun unzip(zip: File, target: File) {
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            var entry = input.nextEntry
            while (entry != null) {
                val out = File(target, entry.name)
                if (!out.canonicalPath.startsWith(target.canonicalPath + File.separator) && out.canonicalPath != target.canonicalPath) {
                    throw IOException("unexpected path in the update: ${entry.name}")
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { input.copyTo(it) }
                }
                input.closeEntry()
                entry = input.nextEntry
            }
        }
    }

    private fun writeSwapScript(staging: File, install: File): File {
        val script = File(staging.parentFile, "apply-update.bat")
        val result = resultFile().absolutePath
        val pid = ProcessHandle.current().pid()
        val text = """
            @echo off
            setlocal
            set "SRC=$staging"
            set "DST=$install"
            set "RESULT=$result"
            set "EXE=%DST%\LOADERS.exe"
            set "PID=$pid"
            rem wait for the instance that started this update, by pid
            :waitpid
            tasklist /FI "PID eq %PID%" 2>nul | find "%PID%" >nul
            if not errorlevel 1 (
              timeout /t 1 /nobreak >nul
              goto waitpid
            )
            rem do not copy while another copy of the app is open
            set /a tries=0
            :others
            tasklist /FI "IMAGENAME eq LOADERS.exe" 2>nul | find /I "LOADERS.exe" >nul
            if errorlevel 1 goto copy
            set /a tries+=1
            if %tries% GEQ 20 (
              >"%RESULT%" echo busy
              exit /b 0
            )
            timeout /t 1 /nobreak >nul
            goto others
            :copy
            xcopy "%SRC%\*" "%DST%\" /E /Y /I >nul
            if errorlevel 1 (
              >"%RESULT%" echo failed:%errorlevel%
              goto relaunch
            )
            >"%RESULT%" echo ok
            :relaunch
            if exist "%EXE%" start "" "%EXE%"
            exit /b 0
        """.trimIndent().replace("\n", "\r\n")
        script.writeText(text)
        return script
    }

    private fun launchSwap(script: File) {
        ProcessBuilder("cmd", "/c", "start", "\"\"", "/min", script.absolutePath)
            .directory(script.parentFile)
            .start()
    }
}
