package app.loaders.updates

/**
 * Prints which copy of the app this is, for the packaging build.
 *
 * It is kept out of Main on purpose: the jar inside the app image does not carry
 * the UI's dependencies, so this has to run without touching Compose. The MSIX
 * build runs it from the installed package and fails unless it says store=true.
 */
fun main() {
    println("image=" + Updater.installDir().absolutePath)
    println("store=" + PackagedInstall.isStore)
}
