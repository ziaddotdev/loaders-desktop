package app.loaders

import androidx.compose.foundation.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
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
    CrashGuard.install()
    try {
        runMain(args)
    } catch (error: Throwable) {
        CrashGuard.report(error)
        kotlin.system.exitProcess(1)
    }
}

private fun runMain(args: Array<String>) {
    app.loaders.Log.i(
        "app",
        "start version=" + app.loaders.updates.APP_VERSION +
            " os=" + System.getProperty("os.name") + " " + System.getProperty("os.version") +
            " arch=" + System.getProperty("os.arch") +
            " data=" + app.loaders.AppPaths.baseDir.absolutePath +
            " image=" + app.loaders.updates.Updater.installDir().absolutePath,
    )
    if (args.isNotEmpty() && args[0] == "--crash-test") {
        // used to prove the crash dialog on a real run
        error("deliberate test failure from --crash-test")
    }
    if (args.isNotEmpty() && args[0] == "--cli-paths") {
        println("data=" + app.loaders.AppPaths.baseDir.absolutePath)
        println("config=" + app.loaders.AppPaths.configFile.absolutePath)
        println("log=" + app.loaders.AppPaths.logFile.absolutePath)
        println("bin=" + app.loaders.AppPaths.binDir.absolutePath)
        println("image=" + app.loaders.updates.Updater.installDir().absolutePath)
        return
    }
    if (args.isNotEmpty() && args[0] == "--cli-check-image") {
        val dir = File(args[1])
        val ver = args.getOrNull(2).orEmpty()
        try {
            app.loaders.updates.Updater.checkStaged(dir, ver)
            println("OK image is complete: " + dir.absolutePath)
        } catch (e: Exception) {
            println("FAIL " + e.message)
        }
        return
    }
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
    if (args.isNotEmpty() && args[0] == "--cli-changelog") {
        // prints the entry the update area would show, in both languages
        val ver = args.getOrNull(1) ?: app.loaders.updates.APP_VERSION
        val en = app.loaders.updates.Changelog.lines(ver, false)
        val ar = app.loaders.updates.Changelog.lines(ver, true)
        println("version=" + ver + " entry=" + app.loaders.updates.Changelog.has(ver))
        if (en.isEmpty()) println("none: no written changes for this version")
        en.forEach { println("en: " + it) }
        ar.forEach { println("ar: " + it) }
        return
    }
    if (args.isNotEmpty() && args[0] == "--cli-probe") {
        cliProbe(args)
        return
    }
    if (args.isNotEmpty() && args[0] == "--cli-report") {
        // Sends one report through the same path the Support screen uses, so the
        // relay can be checked from a terminal: --cli-report "what happened"
        val text = args.getOrNull(1) ?: "manual"
        val result = app.loaders.ErrorReport.submit(text, "cli", "report from --cli-report")
        println(
            if (result.isSuccess) "OK " + result.getOrNull()
            else "FAILED " + (result.exceptionOrNull()?.message ?: "unknown")
        )
        return
    }

    // A previous update may have left a staging or an old copy next to the app.
    app.loaders.updates.Updater.cleanLeftovers()

    application {
        val state = AppState()
        val geometry = remember { WindowPrefs.load() }
        var askBeforeClose by remember { mutableStateOf(false) }
        var windowRef by remember { mutableStateOf<java.awt.Window?>(null) }
        val keepGeometry = {
            windowRef?.let { frame ->
                runCatching { WindowPrefs.save(frame.x, frame.y, frame.width, frame.height) }
            }
            Unit
        }
        Window(
            onCloseRequest = {
                if (state.runningCount() > 0) {
                    askBeforeClose = true
                } else {
                    keepGeometry()
                    state.shutdown()
                    exitApplication()
                }
            },
            title = "LOADERS",
            icon = appIcon(),
            state = rememberWindowState(
                placement = WindowPlacement.Floating,
                position = WindowPosition(geometry.x.dp, geometry.y.dp),
                width = geometry.width.dp,
                height = geometry.height.dp,
            ),
        ) {
            androidx.compose.runtime.LaunchedEffect(Unit) {
                windowRef = window
                runCatching {
                    window.minimumSize = java.awt.Dimension(WindowPrefs.MIN_WIDTH, WindowPrefs.MIN_HEIGHT)
                }
            }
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
                if (askBeforeClose) {
                LoadersTheme(dark = state.isDark()) {
                app.loaders.ui.LoadersConfirmDialog(
                    title = strings.closeTitle,
                    body = strings.closeBody.replace("{n}", state.runningCount().toString()),
                    confirmLabel = strings.closeConfirm,
                    cancelLabel = strings.closeCancel,
                    onConfirm = {
                        askBeforeClose = false
                        keepGeometry()
                        state.shutdown()
                        exitApplication()
                    },
                    onDismiss = { askBeforeClose = false },
                )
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
        val qr = remember {
            runCatching {
                val bytes = object {}.javaClass.getResourceAsStream("/qr-phone.png")?.readBytes()
                    ?: return@runCatching null
                org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()
        }
        if (qr != null) {
            val label = if (state.lang.value == Lang.AR) "التطبيق على أندرويد" else "LOADERS on Android"
            Column(modifier = Modifier.padding(start = Space.sm, bottom = Space.md)) {
                Image(
                    bitmap = qr,
                    contentDescription = label,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Spacer(Modifier.size(Space.xs))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
        // One fixed slot for both states, so the label never shifts when the
        // indicator replaces the icon.
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (badgeCount > 0) {
                app.loaders.ui.DownloadsActivityBadge(count = badgeCount, slot = 20.dp)
            } else {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            }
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
