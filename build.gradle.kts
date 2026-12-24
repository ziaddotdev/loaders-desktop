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

// The app image carries its own version marker so the update script can check
// that the folder it is about to swap in really is the version it downloaded.
val appImageVersion = version.toString()
gradle.projectsEvaluated {
    tasks.findByName("createDistributable")?.doLast {
        val image = layout.buildDirectory.dir("compose/binaries/main/app/LOADERS").get().asFile
        if (image.isDirectory) image.resolve("VERSION").writeText(appImageVersion)
    }
}
