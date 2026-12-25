package app.loaders

import java.io.File

/** What actually went wrong, worked out from the engine's own words. */
enum class ProblemKind { NO_SPACE, NOT_WRITABLE, REFUSED, UNKNOWN }

object DownloadProblems {

    /** Below this the download is likely to die part way, so it is refused up front. */
    const val LOW_SPACE_BYTES = 250L * 1024 * 1024

    fun classify(raw: String?): ProblemKind {
        val text = raw?.lowercase().orEmpty()
        if (text.isBlank()) return ProblemKind.UNKNOWN
        return when {
            "no space left" in text || "enospc" in text || "not enough space" in text ||
                "not enough free space" in text || "disk full" in text || "disk quota" in text -> ProblemKind.NO_SPACE
            "permission denied" in text || "eacces" in text || "access is denied" in text ||
                "read-only file system" in text || "readonly file system" in text -> ProblemKind.NOT_WRITABLE
            "http error 403" in text || "403: forbidden" in text || "http error 401" in text ||
                "http error 410" in text || "unable to download video data" in text ||
                "signature" in text && "failed" in text -> ProblemKind.REFUSED
            else -> ProblemKind.UNKNOWN
        }
    }

    /** True when the fix is "pick a different folder", which the UI offers as a button. */
    fun folderProblem(kind: ProblemKind): Boolean = kind == ProblemKind.NO_SPACE || kind == ProblemKind.NOT_WRITABLE

    /** The sentence a person reads instead of the engine's text. Never a raw exception. */
    fun human(kind: ProblemKind, s: Strings, dir: File): String = when (kind) {
        ProblemKind.NO_SPACE -> s.problemNoSpace.replace("{folder}", dir.absolutePath)
        ProblemKind.NOT_WRITABLE -> s.problemNotWritable.replace("{folder}", dir.absolutePath)
        ProblemKind.REFUSED -> s.problemRefused.replace("{path}", AppPaths.logFile.absolutePath)
        ProblemKind.UNKNOWN -> s.problemUnknown.replace("{path}", AppPaths.logFile.absolutePath)
    }

    /**
     * Checked before a download starts. Returns the sentence to show, or null when the
     * folder is fine. [freeBytes] is passed in so the number shown is the real one.
     */
    fun preflight(dir: File, s: Strings, freeBytes: Long = dir.usableSpace): String? {
        if (!dir.isDirectory || !dir.canWrite()) {
            return s.problemNotWritable.replace("{folder}", dir.absolutePath)
        }
        if (freeBytes in 1 until LOW_SPACE_BYTES) {
            val mb = (freeBytes / (1024 * 1024)).coerceAtLeast(0)
            return s.spaceLeft.replace("{mb}", mb.toString()).replace("{folder}", dir.absolutePath)
        }
        return null
    }
}
