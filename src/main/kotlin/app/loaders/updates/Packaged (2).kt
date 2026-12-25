package app.loaders.updates

import app.loaders.AppPaths
import java.io.File

/**
 * Is this copy of LOADERS the Microsoft Store one?
 *
 * The Store owns updates for an MSIX app: it replaces the package itself, and
 * the package folder is read-only, so the in-app updater can never work there.
 * Two things identify that copy, and either one is enough:
 *
 *  - the marker file the MSIX layout carries next to the launcher;
 *  - the install sitting under the read-only WindowsApps folder, which is where
 *    Windows puts every installed package.
 *
 * The MSI and the zip builds have neither, so they keep the in-app updater.
 */
object PackagedInstall {

    const val MARKER = "store-install.txt"

    val isStore: Boolean by lazy { hasMarker() || underWindowsApps() }

    private fun hasMarker(): Boolean = runCatching {
        File(Updater.installDir(), MARKER).isFile
    }.getOrDefault(false)

    private fun underWindowsApps(): Boolean {
        if (!AppPaths.isWindows) return false
        val path = runCatching { Updater.installDir().absolutePath }.getOrNull() ?: return false
        return path.replace('/', '\\').lowercase().contains("\\windowsapps\\")
    }
}
