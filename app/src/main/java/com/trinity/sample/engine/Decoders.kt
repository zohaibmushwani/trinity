package com.trinity.sample.engine

import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import java.io.IOException

private fun MediaExtractor.mime(track: Int) = getTrackFormat(track).getString(MediaFormat.KEY_MIME).orEmpty()

private fun MediaExtractor.tracks(kind: String) = (0 until trackCount).filter { mime(it).startsWith(kind) }

/** The first video track with pictures in it. Some apps leave an empty one in their files. */
internal fun MediaExtractor.findVideo(): Int? {
    val tracks = tracks("video/")
    if (tracks.size < 2) return tracks.firstOrNull()
    return tracks.firstOrNull { track ->
        selectTrack(track)
        seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        (sampleTrackIndex == track).also { unselectTrack(track) }
    } ?: tracks.first()
}

/** The first sound track, or the first that this phone can play if there are more. */
internal fun MediaExtractor.findSound(): Int? = tracks("audio/").let { tracks -> tracks.firstOrNull { Decoders.isKnown(mime(it)) } ?: tracks.firstOrNull() }

/** What this phone can read. */
internal object Decoders {
    private const val PROBE_MS = 6_000L

    /** False if the phone has nothing at all for this kind of video or sound. */
    fun isKnown(mime: String): Boolean = names(mime).isNotEmpty()

    private fun names(mime: String): List<String> = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filter { info -> !info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }.map { it.name }
        // Those are only for bought films.
        .filterNot { it.endsWith(".secure") }

    /**
     * Starts a decoder. The phone's first choice can refuse a file that another one takes, such as a
     * very large video or a rare kind of colours.
     */
    fun open(format: MediaFormat, surface: Surface?): MediaCodec {
        val mime = format.getString(MediaFormat.KEY_MIME) ?: throw IOException("Unknown kind of media")
        val best = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format) }.getOrNull()
        var failure: Exception? = null
        for (name in (listOfNotNull(best) + names(mime)).distinct()) {
            var codec: MediaCodec? = null
            try {
                codec = MediaCodec.createByCodecName(name)
                codec.configure(format, surface, null, 0)
                codec.start()
                return codec
            } catch (e: Exception) {
                codec?.release()
                // All in use: the caller tries again later. A slow decoder instead would stay for the whole clip.
                if (e.isBusy) throw e
                failure = failure ?: e
            }
        }
        throw failure ?: IOException("No decoder for $mime")
    }

    private val Exception.isBusy: Boolean
        get() = this is MediaCodec.CodecException &&
            (errorCode == MediaCodec.CodecException.ERROR_INSUFFICIENT_RESOURCE || errorCode == MediaCodec.CodecException.ERROR_RECLAIMED)

    /** True if it does what was asked for and turns HDR into ordinary pictures. */
    fun makesOrdinary(codec: MediaCodec): Boolean = Build.VERSION.SDK_INT >= 31 && codec.inputFormat.run {
        containsKey(MediaFormat.KEY_COLOR_TRANSFER_REQUEST) && getInteger(MediaFormat.KEY_COLOR_TRANSFER_REQUEST) == MediaFormat.COLOR_TRANSFER_SDR_VIDEO
    }

    /**
     * Whether a picture comes out of [path]. What a phone says about itself is not enough: many play more
     * than they list, and some list more than they play. Only a clear no counts, not a decoder that is slow or busy.
     */
    fun showsPicture(path: String): Boolean {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var texture: SurfaceTexture? = null
        var surface: Surface? = null
        try {
            extractor.setDataSource(path)
            val track = extractor.findVideo() ?: return false
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            if (!isKnown(format.getString(MediaFormat.KEY_MIME).orEmpty())) return false
            if (Build.VERSION.SDK_INT >= 26) {
                texture = SurfaceTexture(false)
                surface = Surface(texture)
            }
            codec = open(format, surface)
            val info = MediaCodec.BufferInfo()
            val until = SystemClock.elapsedRealtime() + PROBE_MS
            var isFed = false
            while (SystemClock.elapsedRealtime() < until) {
                if (!isFed) isFed = codec.feed(extractor, 0) == Fed.ENDED
                val index = codec.dequeueOutputBuffer(info, 5_000)
                if (index < 0) continue
                if (info.size > 0) return true
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return false
                codec.releaseOutputBuffer(index, false)
            }
            return true
        } catch (e: Exception) {
            return e.isBusy
        } finally {
            codec?.release()
            surface?.release()
            texture?.release()
            extractor.release()
        }
    }
}
