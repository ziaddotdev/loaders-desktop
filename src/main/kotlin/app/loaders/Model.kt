package app.loaders

import androidx.compose.runtime.mutableStateOf
import java.io.File

enum class TaskStatus { QUEUED, DOWNLOADING, MERGING, SUBTITLES, DONE, FAILED, CANCELLED }

class Quality(
    val id: String,
    val ar: String,
    val en: String,
    val args: List<String>,
    val audioOnly: Boolean,
) {
    fun label(lang: Lang) = if (lang == Lang.AR) ar else en

    /** Everything after the "-f <expression>" pair: container, sort, audio flags. */
    val extraArgs: List<String>
        get() = if (args.size >= 2 && args[0] == "-f") args.drop(2) else args
}

object QualityLevels {
    // Same choices as the phone (FormatSelectionRules.QualityPreset + the format
    // sheet's resolution entries), with the same wording, and the same yt-dlp
    // work behind each one: an mp4 result, a specific audio output, or a
    // resolution ceiling.
    val all = listOf(
        Quality(
            "best",
            "أفضل جودة (فيديو + صوت)",
            "Best available (video + audio)",
            listOf("-f", "bv*+ba/b", "--merge-output-format", "mp4"),
            false,
        ),
        Quality(
            "bestmp4",
            "أفضل MP4 (فيديو + صوت)",
            "Best MP4 (video + audio)",
            listOf(
                "-f",
                "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b",
                "--merge-output-format", "mp4",
                "-S", "codec:h264:aac",
            ),
            false,
        ),
        Quality(
            "1080",
            "1080p",
            "1080p",
            listOf("-f", "bv*[height<=1080]+ba/b[height<=1080]/b", "--merge-output-format", "mp4"),
            false,
        ),
        Quality(
            "720",
            "720p",
            "720p",
            listOf("-f", "bv*[height<=720]+ba/b[height<=720]/b", "--merge-output-format", "mp4"),
            false,
        ),
        Quality(
            "480",
            "480p",
            "480p",
            listOf("-f", "bv*[height<=480]+ba/b[height<=480]/b", "--merge-output-format", "mp4"),
            false,
        ),
        Quality(
            "audio",
            "صوت فقط (M4A)",
            "Audio only (M4A)",
            listOf("-f", "ba[ext=m4a]/ba/b", "-x", "--audio-format", "m4a", "--audio-quality", "0"),
            true,
        ),
        Quality(
            "audiomp3",
            "صوت فقط (MP3)",
            "Audio only (MP3)",
            listOf("-f", "ba/b", "-x", "--audio-format", "mp3", "--audio-quality", "0"),
            true,
        ),
    )

    fun byId(id: String): Quality = all.firstOrNull { it.id == id } ?: all.first()
}

class PlaylistItem(
    val id: String,
    val title: String,
    val duration: String,
    val url: String,
    val index: Int,
)

class PlaylistInfo(
    val sourceUrl: String,
    val items: List<PlaylistItem>,
)

class DownloadTask(
    val id: Int,
    val url: String,
    val quality: Quality,
    val outDir: File,
    val subtitles: Boolean = true,
    /** An exact stream id the user picked from the probed format list. */
    val formatId: String? = null,
    /** Container preference in force when the download was queued. */
    val container: String = "auto",
) {
    val status = mutableStateOf(TaskStatus.QUEUED)
    val progress = mutableStateOf(0f)
    val speed = mutableStateOf("")
    val eta = mutableStateOf("")
    val sizeText = mutableStateOf("")
    val title = mutableStateOf("")
    val outputFile = mutableStateOf<File?>(null)
    val error = mutableStateOf<String?>(null)
    val subtitleNote = mutableStateOf("")
    /** The exact stream ids the probe resolved, e.g. "137+140". */
    val resolvedFormat = mutableStateOf("")
    /** The file name (without extension) this task writes to. */
    val outputBase = mutableStateOf("")
    /** Picture the site advertised, shown while the download runs. */
    val thumbUrl = mutableStateOf("")
    val thumbImage = mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    /** Current post-processing stage reported by yt-dlp: merge, convert, audio, ... */
    val phase = mutableStateOf("")
    /** When the current stage started, so the row can show how long it has been there. */
    val phaseStartedAt = mutableStateOf(0L)
    val thumbPath = mutableStateOf("")

    @Volatile
    var process: Process? = null

    @Volatile
    var cancelled: Boolean = false

    val displayName: String get() = title.value.ifBlank { url }
}
