package com.trinity.sample.engine

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/** Coded sound, kept in memory: about 1 MB a minute. */
internal class CodedSound(val format: MediaFormat, val packets: List<Packet>) {
    class Packet(val bytes: ByteArray, val timeUs: Long)

    companion object {
        private const val BIT_RATE = 192_000
        private const val BLOCK = 1024
        private const val PACKET_US = BLOCK * 1_000_000L / SoundMixer.SAMPLE_RATE

        private fun encoder(): MediaCodec {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SoundMixer.SAMPLE_RATE, SoundMixer.CHANNELS)
            format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            format.setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            try {
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            } catch (e: Exception) {
                encoder.release()
                throw e
            }
            return encoder
        }

        /** [read] gives the samples for a number of frames from a frame on. */
        suspend fun of(frames: Long, read: (at: Long, count: Int) -> ShortArray): CodedSound {
            // Coding makes sound late, so its times are moved back by as much. See [SoundShift].
            val shift = SoundDelay.measure(::encoder) ?: SoundShift.of(SoundShift.PACKET)
            val earlierUs = shift.earlier * 1_000_000L / SoundMixer.SAMPLE_RATE
            val silence = shift.silence.toLong()
            val packets = mutableListOf<Packet>()
            val info = MediaCodec.BufferInfo()
            val encoder = encoder()
            try {
                encoder.start()
                var at = 0L
                var isFed = false
                var idle = 0
                while (true) {
                    coroutineContext.ensureActive()
                    if (!isFed) {
                        val index = encoder.dequeueInputBuffer(5_000)
                        if (index >= 0) {
                            val buffer = encoder.getInputBuffer(index)!!.order(ByteOrder.nativeOrder())
                            // Never across the start of the sound, so that a block is all silence or all sound.
                            val until = if (at < silence) silence else silence + frames
                            val count = minOf(until - at, BLOCK.toLong(), buffer.remaining() / (SoundMixer.CHANNELS * 2L)).toInt()
                            if (count > 0) buffer.asShortBuffer().put(if (at < silence) ShortArray(count * SoundMixer.CHANNELS) else read(at - silence, count))
                            isFed = count == 0
                            val flags = if (isFed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                            encoder.queueInputBuffer(index, 0, count * SoundMixer.CHANNELS * 2, at * 1_000_000 / SoundMixer.SAMPLE_RATE, flags)
                            at += count
                        }
                    }
                    val index = encoder.dequeueOutputBuffer(info, if (isFed) 10_000 else 0)
                    if (index < 0) {
                        if (isFed && ++idle > 500) throw IOException("The sound encoder did not finish")
                        continue
                    }
                    idle = 0
                    val timeUs = info.presentationTimeUs - earlierUs
                    val isSetup = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    // Packets from before the start hold only the encoder's run-up.
                    if (info.size > 0 && !isSetup && timeUs >= -PACKET_US / 2) {
                        val buffer = encoder.getOutputBuffer(index)!!
                        buffer.position(info.offset).limit(info.offset + info.size)
                        packets += Packet(ByteArray(info.size).also { buffer.get(it) }, timeUs.coerceAtLeast(0))
                    }
                    encoder.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return CodedSound(encoder.outputFormat, packets)
                }
            } finally {
                encoder.release()
            }
        }
    }
}

/** An H.264 encoder that takes its pictures from [EglCore]. */
internal class PictureEncoder private constructor(val codec: MediaCodec, val width: Int, val height: Int) {
    companion object {
        /** Tries every encoder at the full size, and then smaller ones of the same shape. */
        fun create(width: Int, height: Int, fps: Int, bitRate: Int): PictureEncoder {
            val mime = MediaFormat.MIMETYPE_VIDEO_AVC
            val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { it.isEncoder && mime in it.supportedTypes.map(String::lowercase) }
            for (longest in listOf(maxOf(width, height), 1920, 1280, 640).filter { it <= maxOf(width, height) }.distinct()) {
                for (info in encoders) {
                    val video = info.getCapabilitiesForType(mime).videoCapabilities ?: continue
                    fun fit(side: Int, step: Int) = maxOf(step, (side.toLong() * longest / maxOf(width, height) / step * step).toInt())
                    val w = fit(width, maxOf(2, video.widthAlignment))
                    val h = fit(height, maxOf(2, video.heightAlignment))
                    // Some encoders list only wide sizes but take the same size upright.
                    if (!video.isSizeSupported(w, h) && !video.isSizeSupported(h, w)) continue
                    val format = MediaFormat.createVideoFormat(mime, w, h)
                    format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    format.setInteger(MediaFormat.KEY_BIT_RATE, video.bitrateRange.clamp(bitRate))
                    format.setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    // Many key pictures, because the file is edited further.
                    format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    var codec: MediaCodec? = null
                    try {
                        codec = MediaCodec.createByCodecName(info.name)
                        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                        return PictureEncoder(codec, w, h)
                    } catch (_: Exception) {
                        codec?.release()
                    }
                }
            }
            throw IOException("This phone cannot write a video of $width x $height")
        }
    }
}

/** Writes the pictures of an encoder and sound that is ready, next to each other. */
internal class SmallMp4(file: File, private val sound: CodedSound?) : AutoCloseable {
    private val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = MediaCodec.BufferInfo()
    private var video = -1
    private var audio = -1
    private var nextPacket = 0
    private var isStarted = false

    /** Takes what [encoder] has ready, or everything up to its end. */
    suspend fun drain(encoder: MediaCodec, untilEnd: Boolean) {
        var idle = 0
        while (true) {
            coroutineContext.ensureActive()
            val index = encoder.dequeueOutputBuffer(info, if (untilEnd) 10_000 else 0)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                video = muxer.addTrack(encoder.outputFormat)
                sound?.let { audio = muxer.addTrack(it.format) }
                muxer.start()
                isStarted = true
            } else if (index < 0) {
                if (!untilEnd) return
                if (++idle > 500) throw IOException("The video encoder did not finish")
            } else {
                idle = 0
                val isEnd = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    writeSound(info.presentationTimeUs)
                    val data = encoder.getOutputBuffer(index)!!
                    data.position(info.offset).limit(info.offset + info.size)
                    muxer.writeSampleData(video, data, info)
                }
                encoder.releaseOutputBuffer(index, false)
                if (isEnd) return
            }
        }
    }

    private fun writeSound(untilUs: Long) {
        val packets = sound?.packets ?: return
        val about = MediaCodec.BufferInfo()
        while (nextPacket < packets.size && packets[nextPacket].timeUs <= untilUs) {
            val packet = packets[nextPacket++]
            about.set(0, packet.bytes.size, packet.timeUs, MediaCodec.BUFFER_FLAG_KEY_FRAME)
            muxer.writeSampleData(audio, ByteBuffer.wrap(packet.bytes), about)
        }
    }

    fun finish() {
        if (!isStarted) throw IOException("The encoder made no video")
        writeSound(Long.MAX_VALUE)
        isStarted = false
        muxer.stop()
    }

    override fun close() = muxer.release()
}
