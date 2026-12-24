package app.loaders

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File

fun main(args: Array<String>) {
    if (args.isNotEmpty() && args[0] == "--cli-download") {
        cliDownload(args)
        return
    }
    if (args.isNotEmpty() && args[0] == "--cli-probe") {
        cliProbe(args)
        return
    }

    application {
        val state = AppState()
        Window(
            onCloseRequest = {
                state.shutdown()
                exitApplication()
            },
            title = "LOADERS",
            state = rememberWindowState(width = 1060.dp, height = 740.dp),
        ) {
            val lang = state.lang.value
            CompositionLocalProvider(
                LocalLayoutDirection provides if (lang == Lang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                LoadersTheme {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        LoadersApp(state)
                    }
                }
            }
        }
    }
}

/**
 * Headless path used by the build to prove the engine works end to end:
 * `--cli-download <url> [qualityId] [outDir]`
 */
private fun cliDownload(args: Array<String>) {
    val url = args.getOrNull(1)
    if (url == null) {
        println("usage: --cli-download <url> [qualityId] [outDir]")
        return
    }
    val quality = QualityLevels.byId(args.getOrNull(2) ?: "best")
    val outDir = File(args.getOrNull(3) ?: AppPaths.defaultDownloadDir.absolutePath).apply { mkdirs() }
    val tools = Toolchain(AppPaths.binDir)
    println("tools: yt-dlp=${tools.ytDlp()} ffmpeg=${tools.ffmpeg()}")
    tools.ensure { stage, fraction -> println("stage=$stage ${(fraction * 100).toInt()}%") }

    val task = DownloadTask(1, url, quality, outDir, subtitles = args.getOrNull(4) != "nosubs")
    val engine = Engine(tools)
    engine.enqueue(task)
    var lastPercent = -1
    runBlocking {
        while (task.status.value == TaskStatus.QUEUED ||
            task.status.value == TaskStatus.DOWNLOADING ||
            task.status.value == TaskStatus.MERGING ||
            task.status.value == TaskStatus.SUBTITLES
        ) {
            val percent = (task.progress.value * 100).toInt()
            if (percent != lastPercent) {
                lastPercent = percent
                println("progress=$percent% speed=${task.speed.value} eta=${task.eta.value} status=${task.status.value}")
            }
            delay(300)
        }
    }
    println("final status=${task.status.value}")
    println("file=${task.outputFile.value}")
    println("error=${task.error.value}")
    kotlin.system.exitProcess(if (task.status.value == TaskStatus.DONE) 0 else 1)
}

private fun cliProbe(args: Array<String>) {
    val url = args.getOrNull(1) ?: run { println("usage: --cli-probe <url>"); return }
    val tools = Toolchain(AppPaths.binDir)
    val engine = Engine(tools)
    val latch = java.util.concurrent.CountDownLatch(1)
    engine.probe(url) { result ->
        result.onSuccess { items ->
            println("items=" + items.size)
            items.take(6).forEach { println("  " + it.index + ": " + it.id + " | " + it.title + " | " + it.duration + " | " + it.url) }
        }.onFailure { println("probe failed: " + it.message) }
        latch.countDown()
    }
    latch.await(90, java.util.concurrent.TimeUnit.SECONDS)
}
