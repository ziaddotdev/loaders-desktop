package app.loaders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.loaders.ui.BrandDisplayFont
import app.loaders.ui.Destination
import app.loaders.ui.LoadersTheme
import app.loaders.ui.Space
import app.loaders.ui.LibraryScreen
import app.loaders.ui.SettingsRoot
import app.loaders.ui.uiStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File

fun main(args: Array<String>) {
    if (args.isNotEmpty() && args[0] == "--cli-download") {
        cliDownload(args)
        return
    }
    if (args.isNotEmpty() && args[0] == "--cli-normalise") {
        val file = args.getOrNull(1)?.let { File(it) }
        val tools = Toolchain(AppPaths.binDir)
        val ffmpeg = tools.ffmpeg()
        val ffprobe = tools.ffprobe()
        if (file == null || !file.isFile || ffmpeg == null || ffprobe == null) {
            println("usage: --cli-normalise <file>")
            return
        }
        val before = Media.probe(ffprobe, file)
        println("before=$before needs=${before?.needsNormalisation}")
        if (before != null && before.needsNormalisation) {
            val out = Media.normaliseToMp4(ffmpeg, file)
            println("result=${out?.absolutePath}")
            println("after=${out?.let { Media.probe(ffprobe, it) }}")
        } else {
            println("result=${file.absolutePath}")
            println("after=$before")
        }
        return
    }
    if (args.isNotEmpty() && args[0] == "--cli-probe") {
        cliProbe(args)
        return
    }

    // A previous update may have left a staging or an old copy next to the app.
    app.loaders.updates.Updater.cleanLeftovers()

    application {
        val state = AppState()
        Window(
            onCloseRequest = {
                state.shutdown()
                exitApplication()
            },
            title = "LOADERS",
            icon = appIcon(),
            state = rememberWindowState(width = 1120.dp, height = 780.dp),
        ) {
            val arabic = state.lang.value == Lang.AR
            val strings = uiStrings(arabic)
            CompositionLocalProvider(
                LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                LoadersTheme(dark = state.isDark()) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Row(Modifier.fillMaxSize()) {
                            NavRail(state, strings)
                            Box(Modifier.weight(1f).padding(start = Space.lg, top = Space.lg, end = Space.lg, bottom = Space.md)) {
                                when (state.destination.value) {
                                    Destination.HOME -> LoadersApp(state, showInput = true)
                                    Destination.DOWNLOADS -> LoadersApp(state, showInput = false)
                                    Destination.LIBRARY -> LibraryScreen(state, strings)
                                    Destination.SETTINGS -> SettingsRoot(state, strings)
                                    Destination.SUPPORT -> app.loaders.ui.SupportScreen(state, strings)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun appIcon(): androidx.compose.ui.graphics.painter.Painter? = runCatching {
    val bytes = object {}.javaClass.getResourceAsStream("/icon.png")?.readBytes() ?: return null
    BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap())
}.getOrNull()

@Composable
private fun NavRail(state: AppState, strings: app.loaders.ui.UiStrings) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = Space.lg, horizontal = Space.sm),
    ) {
        Text(
            text = "LOADERS",
            fontFamily = BrandDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = 4.sp,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = Space.sm, bottom = Space.lg),
        )
        RailItem(Icons.Outlined.Home, strings.navHome, state.destination.value == Destination.HOME) {
            state.destination.value = Destination.HOME
        }
        val activeDownloads = state.tasks.count {
            it.status.value == TaskStatus.QUEUED ||
                it.status.value == TaskStatus.DOWNLOADING ||
                it.status.value == TaskStatus.MERGING ||
                it.status.value == TaskStatus.SUBTITLES
        }
        RailItem(
            Icons.Outlined.Download,
            strings.navDownloads,
            state.destination.value == Destination.DOWNLOADS,
            badgeCount = activeDownloads,
        ) {
            state.destination.value = Destination.DOWNLOADS
        }
        RailItem(Icons.Outlined.VideoLibrary, strings.navLibrary, state.destination.value == Destination.LIBRARY) {
            state.destination.value = Destination.LIBRARY
        }
        RailItem(Icons.Outlined.Email, strings.navSupport, state.destination.value == Destination.SUPPORT) {
            state.destination.value = Destination.SUPPORT
        }
        RailItem(Icons.Outlined.Settings, strings.navSettings, state.destination.value == Destination.SETTINGS) {
            state.settingsPage.value = app.loaders.ui.SettingsPage.ROOT
            state.destination.value = Destination.SETTINGS
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = if (state.lang.value == Lang.AR) "الإصدار " + app.loaders.ui.ltr(app.loaders.updates.APP_VERSION) else "Version " + app.loaders.updates.APP_VERSION,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = Space.sm),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    badgeCount: Int = 0,
    onClick: () -> Unit,
) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(container, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = Space.sm, vertical = Space.xs + 2.dp),
    ) {
        if (badgeCount > 0) {
            app.loaders.ui.DownloadsActivityBadge(count = badgeCount)
        } else {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(Space.sm))
        Text(label, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

/** Headless path used by the build to prove the engine works end to end. */
private fun cliDownload(args: Array<String>) {
    val url = args.getOrNull(1)
    if (url == null) {
        println("usage: --cli-download <url> [qualityId] [outDir] [nosubs]")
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
