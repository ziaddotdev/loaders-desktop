plugins {
    kotlin("jvm")
    `java-library`
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    // Compose's snapshot-state library and nothing else. The engine's task fields
    // are observable through it, but there is no Compose UI, no Skiko and no AWT
    // on this module's classpath - the CLI proves that by running on a jlink
    // runtime built without java.desktop.
    api(compose.runtime)
}
