package app.loaders

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The phone's universal-playability pass. After a video lands, if it is not
 * H.264 video with AAC audio inside an MP4, it is re-encoded to exactly that, so
 * the file plays on any player and any phone. The phone does the same thing
 * with its own FFmpeg step (MediaMerger.ensureWhatsAppCompatibleMp4).
 */
object Media {

    data class Info(val container: String, val video: String, val audio: String) {
        val playableEverywhere: Boolean
            get() = container.startsWith("mp4") || container.startsWith("mov")
        val h264: Boolean get() = video.startsWith("h264")
        val aac: Boolean get() = audio.startsWith("aac")
        val needsNormalisation: Boolean get() = !(playableEverywhere && h264 && aac)
        override fun toString(): String = "$container/$video/$audio"
    }

    fun probe(ffprobe: File, file: File): Info? {
        val command = listOf(
            ffprobe.absolutePath,
            "-v", "error",
            "-show_entries", "stream=codec_type,codec_name:format=format_name",
            "-of", "default=noprint_wrappers=1",
            file.absolutePath,
        )
        val output = runCatching {
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            val text = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
            process.waitFor(60, TimeUnit.SECONDS)
            text
        }.getOrNull() ?: return null
        val container = Regex("format_name=([^\\n]+)").find(output)?.groupValues?.get(1)?.trim() ?: ""
        // ffprobe prints codec_name before codec_type, so pair them line by line.
        val streams = mutableListOf<Pair<String, String>>()
        var pending = ""
        for (line in output.lines()) {
            val text = line.trim()
            when {
                text.startsWith("codec_name=") -> pending = text.removePrefix("codec_name=")
                text.startsWith("codec_type=") -> {
                    streams += text.removePrefix("codec_type=") to pending
                    pending = ""
                }
            }
        }
        val video = streams.firstOrNull { it.first == "video" }?.second ?: ""
        val audio = streams.firstOrNull { it.first == "audio" }?.second ?: ""
        return Info(container, video, audio)
    }

    /**
     * Re-encodes to H.264/AAC MP4. Returns the file that now holds the result:
     * the same file when it was already an mp4, otherwise the new .mp4 next to
     * it with the old one removed. Null when the pass failed, in which case the
     * original is left exactly as it was.
     */
    fun normaliseToMp4(ffmpeg: File, file: File): File? {
        val finalTarget = File(file.parentFile, file.nameWithoutExtension + ".mp4")
        val work = File(file.parentFile, file.nameWithoutExtension + ".normalising.mp4")
        work.delete()
        val command = listOf(
            ffmpeg.absolutePath,
            "-y",
            "-i", file.absolutePath,
            "-c:v", "libx264",
            "-preset", "veryfast",
            "-crf", "20",
            "-pix_fmt", "yuv420p",
            "-c:a", "aac",
            "-b:a", "192k",
            "-movflags", "+faststart",
            work.absolutePath,
        )
        val done = runCatching {
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (reader.readLine() != null) Unit
            }
            process.waitFor(30, TimeUnit.MINUTES) && process.exitValue() == 0
        }.getOrDefault(false)
        if (!done || !work.isFile || work.length() == 0L) {
            work.delete()
            return null
        }
        // Only now touch the original: the encode is complete and non-empty.
        if (finalTarget.absolutePath != file.absolutePath) {
            finalTarget.delete()
            runCatching { file.delete() }
        } else {
            runCatching { file.delete() }
        }
        if (work.renameTo(finalTarget)) return finalTarget
        runCatching { work.copyTo(finalTarget, overwrite = true); work.delete() }
        return if (finalTarget.isFile) finalTarget else null
    }
}
