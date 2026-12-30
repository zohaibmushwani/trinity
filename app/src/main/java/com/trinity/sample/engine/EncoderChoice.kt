package com.trinity.sample.engine

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.VideoCodec

/** What a phone says about one of its video encoders. No Android classes, so that tests can make their own. */
class EncoderInfo(
    val name: String,
    val codec: VideoCodec,
    /** Width and height must be a multiple of this. */
    val step: Int,
    val bitRates: IntRange,
    val hasVariableRate: Boolean,
    /** Whether the encoder lists this width and height. */
    val lists: (Int, Int) -> Boolean
)

/** One way to save a video. The ways are tried in order until one works. */
data class EncoderTry(
    val encoder: EncoderInfo,
    val codec: VideoCodec,
    val shortSide: Int,
    val plan: ExportPlan,
    val bitRate: Int,
    /** The picture is encoded lying on its side, and players turn it back, as with a phone's own camera. */
    val isTurned: Boolean = false
)

/** Decides in which order encoders and sizes are tried. */
object EncoderChoice {
    private val SHORT_SIDES = listOf(2160, 1080, 720, 540, 360)

    /**
     * The same picture on every encoder first; then H.264 instead of HEVC, then 30 frames instead of
     * more, then the next smaller sizes. What an encoder says about sizes only decides who goes first,
     * because some say no to sizes that work: configuring is the real test.
     */
    fun tries(profile: ExportProfile, encoders: List<EncoderInfo>, planFor: (shortSide: Int, fps: Int, step: Int) -> ExportPlan): List<EncoderTry> {
        val side = profile.resolution.shortSide
        val fps = profile.frameRate
        val calm = minOf(fps, 30)
        val levels = buildList {
            add(Triple(profile.videoCodec, side, fps))
            add(Triple(VideoCodec.H264, side, fps))
            add(Triple(VideoCodec.H264, side, calm))
            SHORT_SIDES.filter { it < side }.forEach { add(Triple(VideoCodec.H264, it, calm)) }
        }.distinct()
        return levels.flatMap { (codec, shortSide, rate) ->
            val able = encoders.filter { it.codec == codec }.map { it to planFor(shortSide, rate, it.step) }
            fun make(encoder: EncoderInfo, plan: ExportPlan, turned: Boolean) = EncoderTry(
                encoder, codec, shortSide, plan, SizeEstimate.videoBitRate(profile, plan).coerceIn(encoder.bitRates), turned
            )
            able.sortedBy { (encoder, plan) ->
                when {
                    encoder.lists(plan.width, plan.height) -> 0
                    encoder.lists(plan.height, plan.width) -> 1
                    else -> 2
                }
            }.map { (encoder, plan) -> make(encoder, plan, false) } +
                able.filter { (encoder, plan) -> plan.height > plan.width && encoder.lists(plan.height, plan.width) }
                    .map { (encoder, plan) -> make(encoder, plan, true) }
        }
    }

    /** True if an encoder lists this size, in one direction or the other. For offering only what can work. */
    fun canSave(encoders: List<EncoderInfo>, codec: VideoCodec, plan: ExportPlan): Boolean =
        encoders.any { it.codec == codec && (it.lists(plan.width, plan.height) || it.lists(plan.height, plan.width)) }

    /** The encoders of this phone, best ones first. */
    fun onThisPhone(): List<EncoderInfo> = runCatching {
        val all = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }
        VideoCodec.entries.flatMap { codec ->
            all.filter { codec.mime in it.supportedTypes.map(String::lowercase) }.mapNotNull { info -> runCatching { read(info, codec) }.getOrNull() }
        }
    }.getOrDefault(emptyList())

    private fun read(info: MediaCodecInfo, codec: VideoCodec): EncoderInfo? {
        val abilities = info.getCapabilitiesForType(codec.mime)
        val video = abilities.videoCapabilities ?: return null
        return EncoderInfo(
            info.name, codec, maxOf(2, video.widthAlignment, video.heightAlignment), video.bitrateRange.let { it.lower..it.upper },
            abilities.encoderCapabilities?.isBitrateModeSupported(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR) == true
        ) { width, height -> video.isSizeSupported(width, height) }
    }

    fun format(way: EncoderTry): MediaFormat {
        val plan = way.plan
        val format = if (way.isTurned) MediaFormat.createVideoFormat(way.codec.mime, plan.height, plan.width)
        else MediaFormat.createVideoFormat(way.codec.mime, plan.width, plan.height)
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        format.setInteger(MediaFormat.KEY_BIT_RATE, way.bitRate)
        format.setInteger(MediaFormat.KEY_FRAME_RATE, plan.fps)
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        // Quiet scenes then leave room for busy ones. RateKeeper holds the average.
        if (way.encoder.hasVariableRate) {
            format.setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
        }
        return format
    }
}
