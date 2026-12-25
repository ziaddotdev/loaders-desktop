package app.loaders.updates

import app.loaders.AppPaths
import app.loaders.Log
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream

const val APP_VERSION = "0.7.5"
const val REPO = "ziaddotdev/loaders-desktop-releases"

data class ReleaseInfo(
    val tag: String,
    val name: String,
    val notes: String,
    val zipUrl: String?,
    val msiUrl: String? = null,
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
        Log.i("update", "checking the latest release on GitHub")
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) {
            Log.w("update", "GitHub answered ${response.statusCode()}")
            throw IOException("GitHub answered ${response.statusCode()}")
        }
        val body = response.body()
        val tag = jsonString(body, "tag_name") ?: throw IOException("no tag in the release")
        val name = jsonString(body, "name") ?: tag
        val notes = jsonString(body, "body") ?: ""
        val zipUrl = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.zip)\"")
            .find(body)?.groupValues?.get(1)
        val msiUrl = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.msi)\"")
            .find(body)?.groupValues?.get(1)
        Log.i("update", "latest is $tag zip=${zipUrl != null} msi=${msiUrl != null}")
        return ReleaseInfo(tag, name, notes, zipUrl, msiUrl)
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

class InstallNotWritable(val dir: File) : IOException("not writable: " + dir.absolutePath)

/**
 * In-app update, staged and swapped.
 *
 * The running exe cannot replace itself on Windows, and copying files over a live
 * folder can be interrupted halfway into a mixed folder. So nothing is ever
 * copied over the install:
 *
 *  1. the release zip is downloaded into %LOCALAPPDATA%\LOADERS\update and
 *     unpacked into a sibling folder next to the install folder,
 *     `<name>.new-<version>`. The sibling is on the same volume, so moving it is
 *     a rename, not a copy;
 *  2. the staged tree is checked before anything is touched: the exe, the jar,
 *     the bundled runtime, and the version marker the build writes;
 *  3. a .bat waits for this process, renames the live folder to
 *     `<name>.old-<version>`, renames the new one into place, starts it, and only
 *     deletes the old folder once the new build has stayed up. Every failure path
 *     puts the old folder back.
 *
 * Whatever path the .bat takes, it writes it to update-result.txt so the next
 * launch can say plainly whether it replaced or rolled back.
 */
object Updater {

    private const val EXE = "LOADERS.exe"

    fun installDir(): File {
        val codeSource = Updater::class.java.protectionDomain?.codeSource?.location
        val jar = codeSource?.let { runCatching { File(it.toURI()) }.getOrNull() }
        val appDir = jar?.parentFile ?: return AppPaths.baseDir
        // jpackage puts the jar in app/ on Windows and in lib/app on Linux. The
        // image root is whichever folder holds runtime/, so look for it instead
        // of counting levels: the old count was right on Windows and wrong on
        // Linux, which pointed the updater at lib/.
        var dir: File? = appDir
        while (dir != null) {
            // the image root is the folder with the version marker, or the one
            // that holds app/, runtime/ and the launcher side by side. lib/ on
            // Linux also has a runtime/ inside it, so runtime alone is not enough.
            val versioned = File(dir, "VERSION").isFile
            val windowsImage = File(dir, "runtime").isDirectory &&
                File(dir, "app").isDirectory &&
                File(dir, EXE).isFile
            if (versioned || windowsImage) return dir
            dir = dir.parentFile
        }
        return appDir.parentFile ?: AppPaths.baseDir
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

    /** Can this process actually write into this folder? */
    fun canWrite(dir: File): Boolean = runCatching {
        dir.mkdirs()
        val probe = File(dir, ".loaders-write-test")
        probe.writeText("ok")
        probe.delete()
        true
    }.getOrDefault(false)

    private fun workDir(): File = File(AppPaths.baseDir, "update").apply { mkdirs() }

    /**
     * Removes folders a previous update left behind. Only runs when the app is
     * sitting in its real install folder, so a staged copy is never deleted
     * before it has been moved into place.
     */
    fun cleanLeftovers() {
        runCatching {
            val install = installDir()
            if (install.name.contains(".new-")) return
            val parent = install.parentFile ?: return
            val prefixes = listOf("${install.name}.new-", "${install.name}.old-")
            parent.listFiles()?.forEach { sibling ->
                if (sibling.isDirectory && prefixes.any { sibling.name.startsWith(it) }) {
                    runCatching { sibling.deleteRecursively() }
                }
            }
        }
    }

    fun stageAndSwap(release: ReleaseInfo, onStage: (String) -> Unit): File {
        try {
            return stageAndSwapUnlogged(release, onStage)
        } catch (error: Throwable) {
            Log.e("update", "the swap path failed", error)
            throw error
        }
    }

    private fun stageAndSwapUnlogged(release: ReleaseInfo, onStage: (String) -> Unit): File {
        val zipUrl = release.zipUrl ?: throw IOException("this release has no zip attached")
        val install = installDir()
        if (!canWrite(install)) throw InstallNotWritable(install)
        val parent = install.parentFile ?: throw InstallNotWritable(install)
        // The swap is two renames in the folder that holds the install folder, so
        // that folder has to be writable too.
        if (!canWrite(parent)) throw InstallNotWritable(parent)

        val version = release.version
        val staging = File(parent, "${install.name}.new-$version")
        val old = File(parent, "${install.name}.old-$version")
        staging.deleteRecursively()
        old.deleteRecursively()

        val work = workDir()
        val zip = File(work, "update-$version.zip")
        onStage("download")
        Log.i("update", "stage download version=$version")
        download(zipUrl, zip)
        onStage("unpack")
        Log.i("update", "stage unpack version=$version")
        staging.mkdirs()
        unzip(zip, staging)
        runCatching { zip.delete() }

        onStage("check")
        Log.i("update", "stage check version=$version")
        checkStaged(staging, version)
        File(staging, "VERSION").writeText(version)

        onStage("swap")
        Log.i("update", "stage swap version=$version")
        if (!AppPaths.isWindows) {
            // The same two renames the .bat does on Windows, done in process.
            // Renaming a folder the running app sits in is fine on Linux, and it
            // is how this path is tested off Windows.
            if (old.exists()) old.deleteRecursively()
            if (!install.renameTo(old)) throw IOException("could not move the old folder aside")
            if (!staging.renameTo(install)) {
                old.renameTo(install)
                throw IOException("could not move the new folder into place")
            }
            return File(install, "VERSION")
        }
        val script = writeSwapScript(staging, install, old, version)
        launchSwap(script)
        return script
    }

    /**
     * The second path, for when the folder swap cannot run at all: install the
     * per-user MSI from the same release. It replaces the program files only.
     * Settings, the download list and the chosen download folder live outside
     * the app folder (%LOCALAPPDATA%\LOADERS-data), so the installer leaves them
     * alone; that is exactly what moving them out in 0.7.4 was for.
     */
    fun installWithInstaller(release: ReleaseInfo, onStage: (String) -> Unit): File {
        val url = release.msiUrl ?: throw IOException("this release has no installer attached")
        val work = workDir()
        val msi = File(work, "LOADERS-${release.version}.msi")
        onStage("download-installer")
        download(url, msi)
        onStage("install")
        Log.i("update", "stage install with the msi version=${release.version}")
        val script = File(work, "run-installer.bat")
        script.writeText(
            INSTALL_SCRIPT
                .replace("@MSI@", msi.absolutePath)
                .replace("@PID@", ProcessHandle.current().pid().toString())
                .replace("\n", "\r\n")
        )
        launchSwap(script)
        return msi
    }

    private val INSTALL_SCRIPT = """
        @echo off
        setlocal EnableExtensions
        cd /d "%~dp0"
        set "MSI=@MSI@"
        set "PID=@PID@"
        rem the running app has to be gone before its files can be replaced
        :waitpid
        tasklist /FI "PID eq %PID%" /NH /FO CSV 2>nul | findstr /C:",%PID%," >nul
        if not errorlevel 1 (
          ping -n 2 127.0.0.1 >nul
          goto waitpid
        )
        msiexec /i "%MSI%" /qb /norestart
        exit /b 0
    """.trimIndent()

    /** Is the unpacked tree a complete app image of the version we asked for? */
    fun checkStaged(staging: File, version: String) {
        if (!File(staging, EXE).isFile) throw IOException("the update has no $EXE")
        if (!File(staging, "app/loaders.jar").isFile) throw IOException("the update has no app/loaders.jar")
        // a jpackage image has no java.exe/javaw.exe: the launcher loads jvm.dll
        // directly. Check what the image really contains (see docs/app-image.md).
        if (!File(staging, "runtime/bin/server/jvm.dll").isFile) throw IOException("the update has no bundled runtime")
        if (!File(staging, "runtime/release").isFile) throw IOException("the update has no runtime release file")
        val marker = File(staging, "VERSION")
        if (marker.isFile) {
            val staged = marker.readText().trim().removePrefix("v")
            if (staged != version.removePrefix("v")) {
                throw IOException("the update says $staged, the release says $version")
            }
        }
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

    /**
     * The swap script. Kept outside the folders it moves: cmd holds the .bat open,
     * and the staging folder becomes the install folder.
     *
     * Result codes: replaced, rolled-back, busy, failed:incomplete,
     * failed:old-locked, failed:lost.
     */
    private fun writeSwapScript(staging: File, install: File, old: File, version: String): File {
        val script = File(workDir(), "apply-update.bat")
        val text = SWAP_SCRIPT
            .replace("@NEW@", staging.absolutePath)
            .replace("@DST@", install.absolutePath)
            .replace("@OLD@", old.absolutePath)
            .replace("@RESULT@", resultFile().absolutePath)
            .replace("@DATA@", AppPaths.baseDir.absolutePath)
            .replace("@PID@", ProcessHandle.current().pid().toString())
            .replace("@VER@", version)
            .replace("\n", "\r\n")
        script.writeText(text)
        return script
    }

    private fun launchSwap(script: File) {
        ProcessBuilder("cmd", "/c", "start", "", "/min", "\"${script.absolutePath}\"")
            .directory(script.parentFile)
            .start()
    }

    private val SWAP_SCRIPT = """
        @echo off
        setlocal EnableExtensions
        rem run from our own folder: never from a folder we are about to rename
        cd /d "%~dp0"
        set "NEW=@NEW@"
        set "DST=@DST@"
        set "OLD=@OLD@"
        set "RESULT=@RESULT@"
        set "DATA=@DATA@"
        set "PID=@PID@"
        set "VER=@VER@"

        rem 0. a build older than 0.7.4 kept the user's own files inside the app
        rem    folder. Copy them out before the folder moves, or the swap would
        rem    take the settings, the download list and the log with it.
        if not exist "%DATA%" mkdir "%DATA%" >nul 2>&1
        for %%F in (config.properties library.tsv last-run.log) do (
          if exist "%DST%\%%F" if not exist "%DATA%\%%F" copy /y "%DST%\%%F" "%DATA%\%%F" >nul 2>&1
        )

        rem 1. the app that started this update has to be gone first
        :waitpid
        tasklist /FI "PID eq %PID%" /NH /FO CSV 2>nul | findstr /C:",%PID%," >nul
        if not errorlevel 1 (
          ping -n 2 127.0.0.1 >nul
          goto waitpid
        )

        rem 2. no other copy of the app may be running, or the folder will not move
        set /a tries=0
        :others
        tasklist /FI "IMAGENAME eq LOADERS.exe" /NH /FO CSV 2>nul | findstr /I /C:"LOADERS.exe" >nul
        if errorlevel 1 goto check
        set /a tries+=1
        if %tries% GEQ 20 goto busy
        ping -n 2 127.0.0.1 >nul
        goto others
        :busy
        >"%RESULT%" echo busy
        exit /b 0

        rem 3. the unpacked copy has to be a complete app image of the right version
        :check
        if not exist "%NEW%\LOADERS.exe" goto incomplete
        if not exist "%NEW%\app\loaders.jar" goto incomplete
        if not exist "%NEW%\runtime\bin\server\jvm.dll" goto incomplete
        if not exist "%NEW%\runtime\release" goto incomplete
        set "MARK="
        if exist "%NEW%\VERSION" set /p MARK=<"%NEW%\VERSION"
        if not "%MARK%"=="%VER%" goto incomplete
        goto swap
        :incomplete
        >"%RESULT%" echo failed:incomplete
        exit /b 0

        rem 4. rename the live folder aside, then the new one into its place.
        rem    Between these two renames both copies exist complete: nothing is lost.
        :swap
        if exist "%OLD%" rd /s /q "%OLD%" >nul 2>&1
        set /a tries=0
        :swapold
        move "%DST%" "%OLD%" >nul 2>&1
        if not exist "%DST%" goto swaplive
        set /a tries+=1
        if %tries% GEQ 10 goto oldlocked
        ping -n 2 127.0.0.1 >nul
        goto swapold
        :oldlocked
        >"%RESULT%" echo failed:old-locked
        exit /b 0

        :swaplive
        set /a tries=0
        :swaplive2
        move "%NEW%" "%DST%" >nul 2>&1
        if exist "%DST%\LOADERS.exe" goto launch
        set /a tries+=1
        if %tries% GEQ 10 goto restore
        ping -n 2 127.0.0.1 >nul
        goto swaplive2

        rem the new folder would not move in: put the old one back and stop
        :restore
        move "%OLD%" "%DST%" >nul 2>&1
        >"%RESULT%" echo rolled-back
        if exist "%DST%\LOADERS.exe" start "" /D "%DST%" "%DST%\LOADERS.exe"
        exit /b 0

        rem 5. start the new build and keep it only if it stays up
        :launch
        >"%RESULT%" echo replaced
        start "" /D "%DST%" "%DST%\LOADERS.exe"
        set /a tries=0
        :watch
        ping -n 2 127.0.0.1 >nul
        tasklist /FI "IMAGENAME eq LOADERS.exe" /NH /FO CSV 2>nul | findstr /I /C:"LOADERS.exe" >nul
        if not errorlevel 1 goto settle
        set /a tries+=1
        if %tries% GEQ 15 goto rollback
        goto watch

        rem it came up: give it a few seconds to prove it stays up
        :settle
        set /a tries=0
        :settle2
        ping -n 3 127.0.0.1 >nul
        tasklist /FI "IMAGENAME eq LOADERS.exe" /NH /FO CSV 2>nul | findstr /I /C:"LOADERS.exe" >nul
        if errorlevel 1 goto rollback
        set /a tries+=1
        if %tries% LSS 3 goto settle2
        rd /s /q "%OLD%" >nul 2>&1
        exit /b 0

        rem the new build did not stay up: throw it away and put the old one back
        :rollback
        rd /s /q "%DST%" >nul 2>&1
        if exist "%DST%" move "%DST%" "%NEW%.bad" >nul 2>&1
        move "%OLD%" "%DST%" >nul 2>&1
        if not exist "%DST%\LOADERS.exe" goto lost
        >"%RESULT%" echo rolled-back
        start "" /D "%DST%" "%DST%\LOADERS.exe"
        exit /b 0
        :lost
        >"%RESULT%" echo failed:lost
        exit /b 0
    """.trimIndent()
}
