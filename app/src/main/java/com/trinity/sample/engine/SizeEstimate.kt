package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile

/** How large a saved video will be. The encoder is asked for the same bit rates, so the two agree. */
object SizeEstimate {
    /** More bits than this for each pixel change nothing one can see, and encoders do not use them. */
    private const val MOST_BITS_PER_PIXEL = 0.35
    /** What the MP4 file itself needs for each picture and each packet of sound, and once. */
    private const val BYTES_PER_PICTURE = 16
    private const val BYTES_PER_PACKET = 12
    private const val BYTES_ONCE = 4_096
    private const val PACKET_FRAMES = 1024

    /** Android writes MP4 files with 32 bit positions, so a file cannot be larger than 4 GB. */
    const val LARGEST_FILE = 4_000_000_000L
    /** Always left free, so that the phone and the projects stay healthy. */
    const val RESERVE = 60_000_000L

    /** Bits per second for the picture. When [plan] is smaller or calmer than the wish, it needs less. */
    fun videoBitRate(profile: ExportProfile, plan: ExportPlan): Int {
        val wished = profile.videoBitRateKbps * 1000.0
        val side = minOf(plan.width, plan.height).toDouble() / profile.resolution.shortSide
        val smaller = (side * side).coerceAtMost(1.0)
        // 30 frames need about two thirds of the bits of 60, because neighbours are less alike.
        val calmer = if (plan.fps < profile.frameRate) (1 + 2.0 * plan.fps / profile.frameRate) / 3 else 1.0
        val useful = MOST_BITS_PER_PIXEL * plan.width * plan.height * plan.fps
        return minOf(wished * smaller * calmer, useful).toInt()
    }

    fun soundBitRate(profile: ExportProfile): Int = profile.audioBitRateKbps.coerceIn(96, 320) * 1000

    fun bytes(profile: ExportProfile, plan: ExportPlan): Long {
        if (plan.durationMs <= 0) return 0L
        val seconds = plan.durationMs / 1000.0
        val media = (videoBitRate(profile, plan) + soundBitRate(profile)) * seconds / 8
        val table = plan.videoFrames * BYTES_PER_PICTURE + plan.soundFrames / PACKET_FRAMES * BYTES_PER_PACKET + BYTES_ONCE
        return media.toLong() + table
    }

    fun bytes(project: EditorSnapshot, profile: ExportProfile, part: SavePart? = null): Long =
        bytes(profile, ExportPlan.of(project, profile.resolution.shortSide, profile.frameRate, part = part))

    /**
     * Free space that saving files of [sizes] needs: the files, the gallery's own copies, and [soundMs] of
     * decoded sound. A tenth more, because an estimate is not exact.
     */
    fun spaceNeeded(sizes: List<Long>, inGallery: Boolean, soundMs: Long): Long {
        val files = sizes.sum() * if (inGallery) 2 else 1
        return files + files / 10 + decodedSound(soundMs) + RESERVE
    }

    /** Bytes in [PcmCache] for a sound of this length. */
    fun decodedSound(ms: Long): Long = ms * SoundMixer.FRAMES_PER_MS * SoundMixer.CHANNELS * 2
}

/**
 * Holds the average bit rate of a file. Encoders in variable mode drift by a third or more, so the size
 * would be a guess. Once a second this compares what was written with what was promised and asks for a
 * little more or less.
 */
class RateKeeper(private val bitRate: Int) {
    private var askedAtUs = 0L
    private var asked = bitRate
    private var bytesBefore = 0L

    /** The bit rate to ask for now, or null to leave it. [bytes] were written for the time up to [atUs]. */
    fun next(bytes: Long, atUs: Long): Int? {
        if (atUs - askedAtUs < STEP_US) return null
        // How much more it makes than it is asked for. Some encoders do that all the time, and without
        // this a short video would be over before the average is right.
        val excess = ((bytes - bytesBefore) * 8e6 / (atUs - askedAtUs) / asked).coerceIn(1.0, 2.5)
        askedAtUs = atUs
        bytesBefore = bytes
        val seconds = atUs / 1e6
        // A long quiet scene must not be paid back all at once.
        val behind = (bitRate * seconds - bytes * 8.0).coerceIn(-3.0 * bitRate, 3.0 * bitRate)
        val wanted = ((bitRate + behind / CATCH_UP_S) / excess).coerceIn(bitRate * 0.4, bitRate * 1.8).toInt()
        if (kotlin.math.abs(wanted - asked) < bitRate / 33) return null
        asked = wanted
        return wanted
    }

    private companion object {
        const val STEP_US = 1_000_000L
        const val CATCH_UP_S = 3.0
    }
}
