plugins {
    kotlin("jvm")
    application
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core"))
}

application {
    applicationName = "loaders"
    mainClass.set("app.loaders.cli.MainKt")
}

// One jar with the CLI and everything it needs inside.
val cliJar by tasks.registering(Jar::class) {
    group = "build"
    description = "Builds the single CLI jar."
    archiveFileName.set("loaders-cli.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "app.loaders.cli.MainKt"
        attributes["Implementation-Title"] = "LOADERS CLI"
        attributes["Implementation-Version"] = project.version.toString()
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    })
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/INDEX.LIST", "module-info.class")
}

// The JDK that builds the runtime. jpackage and jlink have to come from the same
// JDK, so both are resolved from the toolchain rather than from whatever JVM
// Gradle happens to run on.
val jdk21 = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }

// Modules the CLI needs at run time. java.desktop is deliberately absent: if
// anything in :core ever reaches for AWT or Swing, this image stops working
// immediately instead of shipping a hidden GUI dependency.
val cliModules = "java.base,java.net.http,java.logging,jdk.crypto.ec"

val cliImage by tasks.registering(Exec::class) {
    group = "distribution"
    description = "Builds a self-contained CLI app image with jpackage (no Java needed to run it)."
    dependsOn(cliJar)
    val inputDir = layout.buildDirectory.dir("cli-input")
    val destDir = layout.buildDirectory.dir("jpackage")
    val jpackage = jdk21.map { it.metadata.installationPath.file("bin/jpackage").asFile }
    inputs.file(cliJar.flatMap { it.archiveFile })
    outputs.dir(destDir)
    doFirst {
        val input = inputDir.get().asFile
        input.deleteRecursively()
        input.mkdirs()
        cliJar.get().archiveFile.get().asFile.copyTo(File(input, "loaders-cli.jar"), overwrite = true)
        destDir.get().asFile.deleteRecursively()
        destDir.get().asFile.mkdirs()
    }
    doFirst {
        val arguments = mutableListOf(
            jpackage.get().absolutePath,
            "--type", "app-image",
            "--name", "loaders-cli",
            "--input", inputDir.get().asFile.absolutePath,
            "--main-jar", "loaders-cli.jar",
            "--main-class", "app.loaders.cli.MainKt",
            "--app-version", project.version.toString(),
            "--vendor", "LOADERS",
            "--description", "LOADERS command line downloader",
            "--add-modules", cliModules,
            "--java-options", "-Dfile.encoding=UTF-8",
            "--dest", destDir.get().asFile.absolutePath,
        )
        // Without this the Windows launcher is a GUI-subsystem program: it has no
        // console of its own, so stdout goes nowhere and every command looks like
        // it did nothing. The flag does not exist on Linux or macOS, where the
        // launcher is an ordinary executable and already has the terminal.
        if (System.getProperty("os.name").lowercase().contains("win")) {
            arguments += "--win-console"
        }
        commandLine(arguments)
    }
}

// What a person actually downloads: the app image in one archive, named for the
// OS it runs on. The archive task has to be registered at the top level; Gradle
// refuses to create a task from inside another task's configuration block.
val osLabel = System.getProperty("os.name").lowercase().let {
    when {
        it.contains("win") -> "windows"
        it.contains("mac") || it.contains("darwin") -> "macos"
        else -> "linux"
    }
}
val archLabel = System.getProperty("os.arch").lowercase().let {
    when {
        it == "amd64" || it == "x86_64" -> "x64"
        it == "aarch64" || it == "arm64" -> "arm64"
        else -> it
    }
}
val cliArchiveName = "loaders-cli-${project.version}-$osLabel-$archLabel"

val cliArchiveFile = if (osLabel == "windows") {
    tasks.register<Zip>("cliArchiveFile") {
        dependsOn(cliImage)
        // Nested under the program's own folder: untarring straight into a
        // directory must not scatter bin/ and lib/ across it.
        into("loaders-cli") { from(layout.buildDirectory.dir("jpackage/loaders-cli")) }
        archiveFileName.set("$cliArchiveName.zip")
        destinationDirectory.set(layout.buildDirectory.dir("dist"))
    }
} else {
    tasks.register<Tar>("cliArchiveFile") {
        dependsOn(cliImage)
        into("loaders-cli") { from(layout.buildDirectory.dir("jpackage/loaders-cli")) }
        archiveFileName.set("$cliArchiveName.tar.gz")
        destinationDirectory.set(layout.buildDirectory.dir("dist"))
        compression = Compression.GZIP
    }
}

val cliArchive by tasks.registering {
    group = "distribution"
    description = "Packs the CLI app image into one archive for this OS."
    dependsOn(cliArchiveFile)
}
