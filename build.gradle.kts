plugins {
    kotlin("jvm") version "2.2.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
    id("org.jetbrains.compose") version "1.13.0"
}

group = "app.loaders"
version = "0.7.4"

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
}

compose.desktop {
    application {
        mainClass = "app.loaders.MainKt"

        nativeDistributions {
            packageName = "LOADERS"
            packageVersion = "0.7.4"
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

// What the image must contain when the build is done. The updater checks these
// paths (docs/app-image.md), so the build has to produce exactly them:
//
//  - the module jar is renamed to app/loaders.jar, because jpackage names it
//    loaders-desktop-<version>-<hash>.jar and that name changes with every
//    build, while the updater and the swap script look for one fixed name;
//  - LOADERS.cfg is rewritten to point at the new name, or the launcher starts
//    nothing;
//  - VERSION carries the version, so the swap script can check that the folder
//    it is about to move in really is the version it downloaded.
//
// Windows images keep jars in app/, Linux images in lib/app/. Both are handled,
// so the same block works in the workflow and on a dev machine.
val appImageVersion = version.toString()

fun rewriteAppImage(image: File) {
    if (!image.isDirectory) return
    val jarDir = listOf(File(image, "app"), File(image, "lib/app")).firstOrNull { it.isDirectory }
    if (jarDir != null) {
        val moduleJar = jarDir.listFiles { file ->
            file.isFile && file.name.startsWith("loaders-desktop-") && file.name.endsWith(".jar")
        }?.firstOrNull()
        val target = File(jarDir, "loaders.jar")
        val oldName = moduleJar?.name
        if (moduleJar != null && moduleJar != target) {
            if (target.exists()) target.delete()
            moduleJar.renameTo(target)
        }
        if (oldName != null) {
            val appDir = "\$APPDIR/"
            jarDir.listFiles { file -> file.isFile && file.name.endsWith(".cfg") }?.forEach { cfg ->
                val text = cfg.readText()
                val rewritten = text.replace(appDir + oldName, appDir + "loaders.jar")
                if (rewritten != text) cfg.writeText(rewritten)
            }
        }
    }
    image.resolve("VERSION").writeText(appImageVersion)
}

gradle.projectsEvaluated {
    tasks.findByName("createDistributable")?.doLast {
        rewriteAppImage(layout.buildDirectory.dir("compose/binaries/main/app/LOADERS").get().asFile)
    }
}
