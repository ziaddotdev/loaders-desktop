package app.loaders

import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.swing.BorderFactory
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JTextField
import javax.swing.SwingUtilities

/**
 * Nothing crashes silently. Any uncaught failure is written to the log file and the
 * user gets one short dialog with the log path, ready to copy. The stack trace never
 * goes in front of them.
 */
object CrashGuard {

    /** Installs the handler for the UI thread and every background thread. */
    fun install() {
        Thread.setDefaultUncaughtExceptionHandler { _, error -> report(error) }
    }

    /** Runs [block]; a failure is logged and shown instead of killing the process silently. */
    fun <T> guard(block: () -> T): T? = try {
        block()
    } catch (error: Throwable) {
        report(error)
        null
    }

    /** Writes a failure to the log without putting anything in front of the user. */
    fun log(tag: String, error: Throwable) {
        runCatching {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            AppPaths.logFile.appendText("\n--- $stamp  $tag ---\n${error.message}\n")
        }
    }

    fun report(error: Throwable) {
        val path = runCatching { writeLog(error) }.getOrElse { AppPaths.logFile.absolutePath }
        runCatching { showDialog(path) }
    }

    private fun writeLog(error: Throwable): String {
        val file: File = AppPaths.logFile
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        runCatching {
            file.parentFile?.mkdirs()
            file.appendText("\n===== $stamp  v${app.loaders.updates.APP_VERSION} =====\n$trace")
        }
        return file.absolutePath
    }

    private fun showDialog(path: String) {
        val arabic = Config.lang() == Lang.AR
        val title = if (arabic) "حصل خطأ في لودرز" else "LOADERS hit a problem"
        val body = if (arabic) {
            "التطبيق وقف بسبب خطأ غير متوقع. التفاصيل اتسجلت في الملف اللي تحت، انسخ المسار وابعته في بلاغ."
        } else {
            "The app stopped because of an unexpected error. The details are in the file below; copy the path and send it with a report."
        }
        val copyLabel = if (arabic) "انسخ المسار" else "Copy path"
        val closeLabel = if (arabic) "إغلاق" else "Close"

        val show = Runnable {
            val field = JTextField(path).apply {
                isEditable = false
                maximumSize = Dimension(Int.MAX_VALUE, 26)
                preferredSize = Dimension(420, 26)
                border = BorderFactory.createCompoundBorder(
                    border,
                    BorderFactory.createEmptyBorder(2, 4, 2, 4),
                )
            }
            val panel = JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                border = BorderFactory.createEmptyBorder(8, 8, 8, 8)
                add(JLabel("<html><body><div style='width:380px'>$body</div></body></html>"))
                add(Box.createVerticalStrut(8))
                add(field)
            }
            val copy = JButton(copyLabel)
            copy.addActionListener {
                runCatching {
                    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(path), null)
                }
                copy.text = if (arabic) "اتنسخ" else "Copied"
            }
            val close = JButton(closeLabel)
            val options = JPanel(BorderLayout())
            val buttons = JPanel().apply {
                layout = BoxLayout(this, BoxLayout.X_AXIS)
                add(copy)
                add(Box.createHorizontalStrut(8))
                add(close)
            }
            options.add(buttons, BorderLayout.EAST)
            val pane = JOptionPane(panel, JOptionPane.ERROR_MESSAGE, JOptionPane.DEFAULT_OPTION, null, arrayOf<Any>(), null)
            pane.add(options, BorderLayout.SOUTH)
            val dialog = pane.createDialog(null, title)
            dialog.isResizable = false
            close.addActionListener { dialog.dispose() }
            dialog.isVisible = true
            dialog.dispose()
        }
        // Block until the user has seen it: the caller may be about to exit.
        if (SwingUtilities.isEventDispatchThread()) show.run() else SwingUtilities.invokeAndWait(show)
    }
}
