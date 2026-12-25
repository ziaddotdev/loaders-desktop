pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

rootProject.name = "loaders-desktop"

// :core    the download engine and everything it needs - no Compose UI, no Skiko, no AWT
// :cli     the terminal program, built only on :core
// :desktop the Compose Desktop app, built on :core
include(":core", ":desktop", ":cli")
