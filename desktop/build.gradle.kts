import java.net.URI
import java.util.concurrent.TimeUnit

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
}

// The project jar is renamed to loaders.jar inside the app image (see
// renameMainJar), and the updater looks for that fixed name. Keeping the archive
// name starting with "loaders" is what lets that rename find exactly one jar.
base {
    archivesName.set("loaders-desktop")
}

val skikoVersion = providers.gradleProperty("skiko.version").getOrElse("0.8.18")

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.common)
    implementation(compose.foundation)
    implementation("org.jetbrains.compose.material3:material3:1.13.0")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:$skikoVersion")
    implementation("org.jetbrains.skiko:skiko-awt-runtime-windows-x64:$skikoVersion")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed", "skipped") }
}

compose.desktop {
    application {
        mainClass = "app.loaders.MainKt"

        nativeDistributions {
            packageName = "LOADERS"
            packageVersion = project.version.toString()
            description = "LOADERS - video downloader"
            vendor = "LOADERS"
            copyright = "GPL-3.0"
            licenseFile.set(rootProject.file("LICENSE"))
            windows {
                iconFile.set(rootProject.file("packaging/icon.ico"))
                menu = false
                shortcut = true
                perUserInstall = true
            }
            linux {
                iconFile.set(rootProject.file("packaging/icon.png"))
                // A .deb has to name a maintainer; this is the address the app
                // already shows for support reports.
                debMaintainer = "ziadyahya@tutamail.com"
                menuGroup = "AudioVideo"
                appCategory = "AudioVideo"
                shortcut = true
            }
            modules(
                "java.net.http",
                "java.desktop",
                "java.logging",
                "java.prefs",
                "java.naming",
                "java.management",
                "jdk.crypto.ec",
            )
        }
    }
}

// One jar with every dependency inside, including the Skiko native runtimes for
// Windows and Linux. The Windows distribution runs this jar on a jlinked runtime.
tasks.register<Jar>("fatJar") {
    group = "build"
    archiveFileName.set("loaders.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest { attributes["Main-Class"] = "app.loaders.MainKt" }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    })
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/INDEX.LIST", "module-info.class")
}

// The app image carries its own version marker so the update script can check
// that the folder it is about to swap in really is the version it downloaded.
//
// jpackage names the app's own jar after the project plus a content hash
// (loaders-desktop-0.7.4-1b6d9efd.jar). The in-app updater looks for the fixed
// name app/loaders.jar, and an app that is already installed cannot be taught a
// new name, so the image is fixed here instead: the jar is renamed to
// loaders.jar and LOADERS.cfg is pointed at it. This runs on the app image that
// both the zip and the MSI are produced from. See docs/app-image.md.
val appImageVersion = version.toString()
val mainJarName = "loaders.jar"

fun renameMainJar(image: File) {
    val appDir = listOf(image.resolve("app"), image.resolve("lib/app"))
        .firstOrNull { it.isDirectory } ?: return
    val cfg = appDir.listFiles()?.filter { it.isFile && it.name == "LOADERS.cfg" }?.firstOrNull() ?: return
    val jar = appDir.listFiles()?.filter {
        it.isFile && it.name.endsWith(".jar") && it.name != mainJarName && it.name.startsWith("loaders")
    }?.singleOrNull() ?: return
    val target = appDir.resolve(mainJarName)
    if (target.exists()) target.delete()
    if (!jar.renameTo(target)) return
    cfg.writeText(cfg.readText().replace(jar.name, mainJarName))
}

fun downloadFile(url: String, dest: File) {
    if (dest.isFile && dest.length() > 0) return
    dest.parentFile?.mkdirs()
    val connection = URI(url).toURL().openConnection()
    connection.connectTimeout = 30_000
    connection.readTimeout = 600_000
    connection.setRequestProperty("User-Agent", "LOADERS-build")
    connection.getInputStream().use { input -> dest.outputStream().use { out -> input.copyTo(out) } }
    if (dest.length() == 0L) throw GradleException("empty download from $url")
}

/**
 * Puts the Linux builds of yt-dlp, ffmpeg and ffprobe inside the app image, in
 * lib/tools next to the bundled runtime, so an installed copy needs nothing from
 * the machine it lands on and nothing fetched on first launch. Toolchain looks
 * there before it looks on PATH.
 *
 * Downloads are cached in build/tools-cache, so a rebuild does not fetch them
 * again. This only runs when the build itself is on Linux: a Windows or macOS
 * image keeps fetching its own tools on first run, exactly as before.
 */
fun bundleLinuxTools(image: File) {
    val osName = System.getProperty("os.name").lowercase()
    if (!osName.contains("linux")) return
    val arch = System.getProperty("os.arch").lowercase()
    val arm = arch == "aarch64" || arch == "arm64"
    val toolsDir = File(image, "lib/tools").apply { mkdirs() }
    val cache = File(layout.buildDirectory.get().asFile, "tools-cache").apply { mkdirs() }
    val lines = mutableListOf<String>()

    val ytAsset = if (arm) "yt-dlp_linux_aarch64" else "yt-dlp_linux"
    val ytSource = File(cache, ytAsset)
    downloadFile("https://github.com/yt-dlp/yt-dlp/releases/latest/download/$ytAsset", ytSource)
    val yt = File(toolsDir, "yt-dlp")
    ytSource.copyTo(yt, overwrite = true)
    yt.setExecutable(true)
    lines += "yt-dlp: $ytAsset (" + yt.length() + " bytes) from yt-dlp/yt-dlp latest"

    val ffmpegAsset = if (arm) "ffmpeg-master-latest-linuxarm64-lgpl.tar.xz" else "ffmpeg-master-latest-linux64-lgpl.tar.xz"
    val ffArchive = File(cache, ffmpegAsset)
    downloadFile("https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/$ffmpegAsset", ffArchive)
    val unpacked = File(cache, "ffmpeg-unpacked")
    if (!File(unpacked, "bin/ffmpeg").isFile) {
        unpacked.deleteRecursively()
        unpacked.mkdirs()
        val process = ProcessBuilder("tar", "-xJf", ffArchive.absolutePath, "-C", unpacked.absolutePath)
            .inheritIO()
            .start()
        if (!process.waitFor(300, TimeUnit.SECONDS) || process.exitValue() != 0) {
            throw GradleException("could not unpack ${ffArchive.name}")
        }
    }
    for (name in listOf("ffmpeg", "ffprobe")) {
        val built = unpacked.walkTopDown().firstOrNull { it.isFile && it.name == name && it.parentFile.name == "bin" }
            ?: throw GradleException("$name was not in ${ffArchive.name}")
        val target = File(toolsDir, name)
        built.copyTo(target, overwrite = true)
        target.setExecutable(true)
        lines += "$name: $ffmpegAsset (" + target.length() + " bytes) from BtbN/FFmpeg-Builds latest"
    }
    File(toolsDir, "VERSIONS.txt").writeText(lines.joinToString("\n") + "\n")
    // The downloads are only a staging step: once they are in the image, the
    // archive and the unpacked tree are dead weight next to it.
    ffArchive.delete()
    unpacked.deleteRecursively()
    logger.lifecycle("bundled Linux tools into ${toolsDir.absolutePath}")
    lines.forEach { logger.lifecycle("  $it") }
}

gradle.projectsEvaluated {
    tasks.findByName("createDistributable")?.doLast {
        val image = layout.buildDirectory.dir("compose/binaries/main/app/LOADERS").get().asFile
        if (image.isDirectory) {
            image.resolve("VERSION").writeText(appImageVersion)
            renameMainJar(image)
            bundleLinuxTools(image)
            // 0.7.2 and 0.7.3 refuse any update whose staged folder has no
            // runtime/bin/javaw.exe, and a jpackage image has no java launcher at
            // all (LOADERS.exe loads jvm.dll). Without this file an installed
            // 0.7.2/0.7.3 downloads the update and then stops with "the update has
            // no bundled runtime", so it can never update itself. The JDK's own
            // javaw.exe is copied in - unused by this app - only so those builds
            // pass their own check once.
            val javaw = File(System.getProperty("java.home"), "bin/javaw.exe")
            if (javaw.isFile) {
                javaw.copyTo(File(image, "runtime/bin/javaw.exe"), overwrite = true)
            }
        }
    }
}

// ---- Linux packaging -------------------------------------------------------
// The .deb and the .rpm are built from the app image above, so they carry the
// bundled tools and the loaders.jar name the updater expects.

val jdk21 = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }

fun linuxPackageTask(type: String, extra: List<String>) = tasks.register<Exec>("package" + type.replaceFirstChar { it.uppercase() }) {
    group = "distribution"
    description = "Builds the Linux .$type from the app image."
    dependsOn("createDistributable")
    val image = layout.buildDirectory.dir("compose/binaries/main/app/LOADERS").get().asFile
    val dest = layout.buildDirectory.dir("linux-packages").get().asFile
    val jpackage = jdk21.get().metadata.installationPath.file("bin/jpackage").asFile
    doFirst {
        if (!File(image, "LOADERS").exists() && !File(image, "bin/LOADERS").exists()) {
            throw GradleException("no app image at ${image.absolutePath}; run createDistributable first")
        }
        // Only clear this format's own file. Wiping the whole folder deleted the
        // .deb when the .rpm ran next in the same build, which is how the first
        // Linux run produced an rpm and no deb.
        dest.mkdirs()
        dest.listFiles { file -> file.name.endsWith(".$type") }?.forEach { it.delete() }
        commandLine(
            listOf(
                jpackage.absolutePath,
                "--type", type,
                "--name", "LOADERS",
                "--app-image", image.absolutePath,
                "--app-version", project.version.toString(),
                "--vendor", "LOADERS",
                "--description", "LOADERS - video downloader",
                "--dest", dest.absolutePath,
            ) + extra
        )
    }
}

val packageDeb = linuxPackageTask(
    "deb",
    listOf(
        "--linux-deb-maintainer", "ziadyahya@tutamail.com",
        "--linux-menu-group", "AudioVideo",
        "--linux-app-category", "AudioVideo",
        "--linux-shortcut",
        "--icon", rootProject.file("packaging/icon.png").absolutePath,
        "--license-file", rootProject.file("LICENSE").absolutePath,
    ),
)

val packageRpm = linuxPackageTask(
    "rpm",
    listOf(
        "--linux-menu-group", "AudioVideo",
        "--linux-app-category", "AudioVideo",
        "--linux-shortcut",
        "--icon", rootProject.file("packaging/icon.png").absolutePath,
        "--license-file", rootProject.file("LICENSE").absolutePath,
    ),
)
