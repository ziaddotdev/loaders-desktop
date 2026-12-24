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
}

object QualityLevels {
    val all = listOf(
        Quality("best", "أفضل جودة", "Best quality", listOf("-f", "bv*+ba/b"), false),
        Quality("1080", "1080p", "1080p", listOf("-f", "bv*[height<=1080]+ba/b[height<=1080]/b"), false),
        Quality("720", "720p", "720p", listOf("-f", "bv*[height<=720]+ba/b[height<=720]/b"), false),
        Quality("480", "480p", "480p", listOf("-f", "bv*[height<=480]+ba/b[height<=480]/b"), false),
        Quality(
            "audio", "صوت MP3", "Audio MP3",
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
    /** Current post-processing stage reported by yt-dlp: merge, convert, audio, ... */
    val phase = mutableStateOf("")
    val thumbPath = mutableStateOf("")

    @Volatile
    var process: Process? = null

    @Volatile
    var cancelled: Boolean = false

    val displayName: String get() = title.value.ifBlank { url }
}
