package app.loaders

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * One stream yt-dlp reported for a link, classified the same way the phone
 * classifies it (FormatSelectionRules.classifyFormat): a format is video, audio,
 * or both, and never a subtitle, thumbnail or storyboard.
 */
data class Fmt(
    val id: String,
    val ext: String,
    val height: Int?,
    val width: Int?,
    val vcodec: String?,
    val acodec: String?,
    val abr: Double?,
    val tbr: Double?,
    val note: String?,
) {
    val hasVideo: Boolean get() = vcodec != null && vcodec != "none"
    val hasAudio: Boolean get() = acodec != null && acodec != "none"
    val videoOnly: Boolean get() = hasVideo && !hasAudio
    val audioOnly: Boolean get() = hasAudio && !hasVideo
    val h264: Boolean get() = vcodec?.startsWith("avc1") == true || vcodec?.startsWith("h264") == true
}

/**
 * Probes a link once and turns the stream list into the exact format id the
 * phone would run, so the desktop stops guessing with a search expression.
 *
 * The phone's rules, from FormatSelectionRules.resolvePreset:
 *  - Best available: highest resolution, then highest bitrate; a separate audio
 *    stream when the best video has none.
 *  - Best MP4: prefer H.264 inside mp4, fall back to any mp4, then to the best.
 *  - Audio only: best audio stream, preferring m4a so the file can be remuxed
 *    instead of re-encoded.
 */
/** What one probe returns: the streams, and the picture the site advertises. */
data class ProbeResult(val formats: List<Fmt>, val thumbnail: String?, val title: String?)

object Formats {

    private val NON_MEDIA = setOf("mhtml", "jpg", "jpeg", "webp", "png", "gif", "vtt", "srt", "ass", "lrc", "json", "txt")
    private val AUDIO_EXT = setOf("m4a", "mp3", "aac", "opus", "ogg", "oga", "flac", "wav", "weba", "mka")
    private val VIDEO_EXT = setOf("mp4", "m4v", "webm", "mkv", "mov", "3gp", "ts", "flv", "avi")

    fun probe(ytDlp: File, url: String): List<Fmt> = probeDetailed(ytDlp, url).formats

    /** Runs -J and reads the format list and the thumbnail. */
    fun probeDetailed(ytDlp: File, url: String): ProbeResult {
        val command = listOf(
            ytDlp.absolutePath,
            "-J",
            "--no-playlist",
            "--no-warnings",
            "--socket-timeout", "25",
            "--retries", "3",
            url,
        )
        val process = ProcessBuilder(command).redirectErrorStream(false).start()
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val finished = process.waitFor(90, TimeUnit.SECONDS)
        if (!finished) {
            runCatching { process.destroyForcibly() }
            return ProbeResult(emptyList(), null, null)
        }
        if (process.exitValue() != 0) return ProbeResult(emptyList(), null, null)
        return ProbeResult(parse(output), thumbnail(output), string(output, "title"))
    }

    /** The largest picture the site offers, falling back to the single thumbnail field. */
    fun thumbnail(json: String): String? {
        val arrayStart = json.indexOf("\"thumbnails\"")
        if (arrayStart >= 0) {
            val open = json.indexOf('[', arrayStart)
            val close = if (open >= 0) json.indexOf(']', open) else -1
            if (open >= 0 && close > open) {
                val body = json.substring(open, close)
                val best = Regex("\\{[^{}]*\\}").findAll(body).mapNotNull { entry ->
                    val text = entry.value
                    val url = Regex("\"url\"\\s*:\\s*\"(https?://[^\"]+)\"").find(text)?.groupValues?.get(1)
                        ?: return@mapNotNull null
                    val width = Regex("\"width\"\\s*:\\s*([0-9]+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    width to url
                }.maxByOrNull { it.first }
                if (best != null) return best.second
            }
        }
        return string(json, "thumbnail")
    }

    /** Reads the "formats" array without a JSON dependency: flat objects, simple values. */
    fun parse(json: String): List<Fmt> {
        val start = json.indexOf("\"formats\"")
        if (start < 0) return emptyList()
        val arrayStart = json.indexOf('[', start)
        if (arrayStart < 0) return emptyList()
        val out = mutableListOf<Fmt>()
        var depth = 0
        var inString = false
        var escaped = false
        var objectStart = -1
        var index = arrayStart
        while (index < json.length) {
            val c = json[index]
            when {
                escaped -> escaped = false
                c == '\\' && inString -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' -> {
                    if (depth == 0) objectStart = index
                    depth++
                }
                c == '}' -> {
                    depth--
                    if (depth == 0 && objectStart >= 0) {
                        readObject(json.substring(objectStart, index + 1))?.let { out.add(it) }
                        objectStart = -1
                    }
                }
                c == ']' && depth == 0 -> return out
            }
            index++
        }
        return out
    }

    private fun readObject(body: String): Fmt? {
        val id = string(body, "format_id") ?: return null
        val ext = (string(body, "ext") ?: "").lowercase()
        val note = string(body, "format_note")
        if (ext in NON_MEDIA) return null
        val vcodec = string(body, "vcodec")
        val acodec = string(body, "acodec")
        if (vcodec == null && acodec == null && ext !in AUDIO_EXT && ext !in VIDEO_EXT) return null
        return Fmt(
            id = id,
            ext = ext,
            height = number(body, "height")?.toInt(),
            width = number(body, "width")?.toInt(),
            vcodec = vcodec,
            acodec = acodec,
            abr = number(body, "abr"),
            tbr = number(body, "tbr"),
            note = note,
        )
    }

    private fun string(body: String, key: String): String? {
        val match = Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(body) ?: return null
        return jsonUnescape(match.groupValues[1])
    }

    /**
     * yt-dlp's -J writes non-ASCII as \uXXXX escapes. Reading them literally gave a
     * title made of "u0643" fragments, and the filename sanitiser then ate the
     * backslashes, so an Arabic title was saved as garbage.
     */
    fun jsonUnescape(value: String): String {
        if ('\\' !in value) return value
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val c = value[index]
            if (c != '\\' || index + 1 >= value.length) {
                out.append(c)
                index++
                continue
            }
            when (val next = value[index + 1]) {
                'u' -> {
                    val hex = value.substring(index + 2, minOf(index + 6, value.length))
                    val code = hex.toIntOrNull(16)
                    if (code != null && hex.length == 4) {
                        out.append(code.toChar())
                        index += 6
                    } else {
                        out.append(next)
                        index += 2
                    }
                }
                'n' -> { out.append('\n'); index += 2 }
                't' -> { out.append('\t'); index += 2 }
                'r' -> { out.append('\r'); index += 2 }
                '"' -> { out.append('"'); index += 2 }
                '/' -> { out.append('/'); index += 2 }
                '\\' -> { out.append('\\'); index += 2 }
                else -> { out.append(next); index += 2 }
            }
        }
        return out.toString()
    }

    private fun number(body: String, key: String): Double? {
        val match = Regex("\"$key\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)").find(body) ?: return null
        return match.groupValues[1].toDoubleOrNull()
    }

    private fun bestVideo(list: List<Fmt>, ceiling: Int? = null, mp4Only: Boolean = false): Fmt? {
        val candidates = list.filter { it.hasVideo }
            .filter { ceiling == null || (it.height ?: 0) <= ceiling }
        val scoped = when {
            mp4Only -> candidates.filter { it.ext == "mp4" && it.h264 }
                .ifEmpty { candidates.filter { it.ext == "mp4" } }
                .ifEmpty { candidates }
            else -> candidates
        }
        return scoped.maxWithOrNull(compareBy({ it.height ?: 0 }, { it.tbr ?: 0.0 }, { it.width ?: 0 }))
    }

    private fun bestAudio(list: List<Fmt>, preferM4a: Boolean = true): Fmt? {
        val audios = list.filter { it.hasAudio }
        val preferred = if (preferM4a) audios.filter { it.ext == "m4a" || it.ext == "mp4" } else audios
        val pool = preferred.ifEmpty { audios }
        return pool.maxWithOrNull(compareBy({ it.abr ?: 0.0 }, { it.tbr ?: 0.0 }))
    }

    /**
     * The exact selector for a choice, mirroring the phone: a specific id, or
     * "video+audio" when the best video carries no sound. Null means "probe had
     * nothing usable, keep the expression".
     */
    fun selector(list: List<Fmt>, qualityId: String): String? {
        if (list.isEmpty()) return null
        if (qualityId == "audio") {
            return bestAudio(list)?.id ?: return null
        }
        val ceiling = when (qualityId) {
            "1080" -> 1080
            "720" -> 720
            "480" -> 480
            else -> null
        }
        val video = bestVideo(list, ceiling, mp4Only = qualityId == "bestmp4") ?: return null
        if (video.hasAudio) return video.id
        val audio = bestAudio(list) ?: return video.id
        return "${video.id}+${audio.id}"
    }
}
