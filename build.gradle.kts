// One version for all three targets. The app image, the CLI archive and the
// Docker image all read it from here.
plugins {
    kotlin("jvm") version "2.2.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20" apply false
    id("org.jetbrains.compose") version "1.13.0" apply false
}

allprojects {
    group = "app.loaders"
    version = "0.7.5"
}
