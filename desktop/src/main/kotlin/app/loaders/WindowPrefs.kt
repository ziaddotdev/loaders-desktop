package app.loaders

/*
 * Window geometry: where the window was, clamped so its title bar is reachable
 * on a monitor that exists now. This is the only part of the old Config.kt that
 * needs AWT, so it lives with the app and not in the shared engine.
 */

/** Last window size and position, restored on launch and kept on a visible screen. */
data class WindowGeometry(val x: Int, val y: Int, val width: Int, val height: Int)

object WindowPrefs {
    const val MIN_WIDTH = 880
    const val MIN_HEIGHT = 600
    const val DEFAULT_WIDTH = 1120
    const val DEFAULT_HEIGHT = 780

    private fun screens(): List<java.awt.Rectangle> = runCatching {
        java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
            .screenDevices.map { it.defaultConfiguration.bounds }
    }.getOrDefault(emptyList())

    /** Saved geometry, clamped so the title bar is reachable on a monitor that exists now. */
    fun load(): WindowGeometry {
        val w = Config.windowWidth()
        val h = Config.windowHeight()
        val x = Config.windowX()
        val y = Config.windowY()
        if (w == null || h == null || x == null || y == null) return centred(screens(), DEFAULT_WIDTH, DEFAULT_HEIGHT)

        val all = screens()
        if (all.isEmpty()) return WindowGeometry(x, y, w.coerceAtLeast(MIN_WIDTH), h.coerceAtLeast(MIN_HEIGHT))
        val maxW = all.maxOf { it.width }
        val maxH = all.maxOf { it.height }
        val width = w.coerceIn(MIN_WIDTH, maxOf(MIN_WIDTH, maxW))
        val height = h.coerceIn(MIN_HEIGHT, maxOf(MIN_HEIGHT, maxH))

        // the title bar has to sit on a screen we can actually see
        val bar = java.awt.Rectangle(x, y, width, 48)
        val reachable = all.any { screen ->
            val overlap = screen.intersection(bar)
            !overlap.isEmpty && overlap.width >= 120 && overlap.height >= 24
        }
        return if (reachable) WindowGeometry(x, y, width, height) else centred(all, width, height)
    }

    private fun centred(all: List<java.awt.Rectangle>, width: Int, height: Int): WindowGeometry {
        val screen = all.firstOrNull() ?: return WindowGeometry(0, 0, width, height)
        val w = width.coerceAtMost(screen.width)
        val h = height.coerceAtMost(screen.height)
        return WindowGeometry(
            screen.x + ((screen.width - w) / 2).coerceAtLeast(0),
            screen.y + ((screen.height - h) / 2).coerceAtLeast(0),
            w,
            h,
        )
    }

    fun save(x: Int, y: Int, width: Int, height: Int) = Config.saveWindowGeometry(x, y, width, height)
}
