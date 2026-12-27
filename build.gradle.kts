plugins {
    kotlin("jvm") version "2.2.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
    id("org.jetbrains.compose") version "1.13.0"
}

group = "app.loaders"
version = "0.7.7"

val skikoVersion = providers.gradleProperty("skiko.version").getOrElse("0.8.18")

kotlin {
    jvmToolchain(21)
}

dependencies {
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
            packageVersion = "0.7.7"
            description = "LOADERS - video downloader"
            vendor = "LOADERS"
            windows {
                iconFile.set(project.file("packaging/icon.ico"))
                menu = false
                shortcut = true
                perUserInstall = true
            }
            linux {
                iconFile.set(project.file("packaging/icon.png"))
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

gradle.projectsEvaluated {
    tasks.findByName("createDistributable")?.doLast {
        val image = layout.buildDirectory.dir("compose/binaries/main/app/LOADERS").get().asFile
        if (image.isDirectory) {
            image.resolve("VERSION").writeText(appImageVersion)
            renameMainJar(image)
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
