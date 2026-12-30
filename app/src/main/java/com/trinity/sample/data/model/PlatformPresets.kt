package com.trinity.sample.data.model

/*
 * Everything Trinity believes about the places videos go to. Only this file has to change when they do.
 *
 * Checked on 2026-12-30:
 * - TikTok, 60 minutes for uploads (10 when recorded in TikTok): https://blog.hootsuite.com/social-media-video-length/
 *   Not confirmed on a TikTok page; accounts can have less.
 * - Instagram Reels, 20 minutes, same page. Sources disagree: https://metricool.com/instagram-reels-length/ says 3.
 *   https://postfa.st/sizes/instagram/reels says that longer ones are not suggested to new viewers, so
 *   Trinity gives a hint at 3 minutes. Not confirmed on an Instagram page.
 * - YouTube Shorts, 3 minutes, square or taller: https://support.google.com/youtube/answer/15424877 (YouTube's own)
 * - YouTube, 15 minutes until the account is verified, then 12 hours: Hootsuite, as above.
 *   YouTube's page about it: https://support.google.com/youtube/answer/71673
 * - WhatsApp Status, 90 seconds: https://green-api.com/en/blog/2025/whatsapp-increases-status-length-to-90-seconds/
 *   Reported for a beta version in 2025; WhatsApp's own page could not be read. Older versions cut at 60 seconds.
 * - Bit rates: https://support.google.com/youtube/answer/1722171 (YouTube's own). The other places publish none
 *   and pack every video again, so the same values are used for them. 540p is between YouTube's 480p and 720p.
 * - Covered areas of ordinary videos: https://adaptlypost.com/blog/social-media-safe-zones-2027-complete-guide
 *   Third-party measurements; no place publishes them for ordinary videos. For adverts the covered areas are
 *   larger (bottom 660 to 672 of 1920): https://www.socialync.io/tools/safe-zones/tiktok
 * - App names of Android packages are those in Google Play.
 */

/** Edges of a 9:16 picture that an app covers with its buttons and words, as shares of its width and height. */
data class CoveredEdges(val top: Float, val bottom: Float, val left: Float, val right: Float)

/** Something the user should know before saving for a place. */
enum class PlaceHint(val isFixedByPart: Boolean = false, val isFixedByShape: Boolean = false) {
    /** The place does not take a video of this length. */
    TOO_LONG(isFixedByPart = true),
    /** It takes it, but shows it to fewer people. */
    LONG_FOR_REACH(isFixedByPart = true),
    /** Longer than new accounts may upload. */
    NEEDS_VERIFIED_ACCOUNT,
    /** It will have empty bands. */
    LEAVES_BANDS(isFixedByShape = true),
    /** YouTube makes an ordinary video of it. */
    NOT_A_SHORT(isFixedByShape = true),
    BECOMES_A_SHORT(isFixedByShape = true)
}

enum class Platform(
    /** Installed names, the usual one first. */
    val packages: List<String>,
    /** Longest video, or null for no limit. */
    val longestMs: Long?,
    /** The shape that fills the screen there, or null if any does. */
    val shape: AspectRatioPreset?,
    val resolution: VideoResolutionPreset = VideoResolutionPreset.FHD_1080P,
    val covered: CoveredEdges? = null
) {
    TIKTOK(
        listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), 60 * MINUTE, AspectRatioPreset.PORTRAIT_9_16,
        covered = CoveredEdges(108f / 1920, 320f / 1920, 60f / 1080, 120f / 1080)
    ),
    REELS(
        listOf("com.instagram.android"), 20 * MINUTE, AspectRatioPreset.PORTRAIT_9_16,
        covered = CoveredEdges(210f / 1920, 310f / 1920, 0f, 84f / 1080)
    ),
    SHORTS(
        listOf("com.google.android.youtube"), 3 * MINUTE, AspectRatioPreset.PORTRAIT_9_16,
        covered = CoveredEdges(120f / 1920, 300f / 1920, 0f, 96f / 1080)
    ),
    YOUTUBE(listOf("com.google.android.youtube"), 12 * 60 * MINUTE, AspectRatioPreset.LANDSCAPE_16_9),
    WHATSAPP(listOf("com.whatsapp", "com.whatsapp.w4b"), 90_000L, AspectRatioPreset.PORTRAIT_9_16, VideoResolutionPreset.HD_720P),
    GALLERY(emptyList(), null, null);

    /** Settings that suit this place. The user can still change them. */
    fun settings(profile: ExportProfile): ExportProfile =
        profile.copy(resolution = resolution, frameRate = 30, videoBitRateKbps = suitableKbps(resolution, 30), videoCodec = VideoCodec.H264)

    /** [aspect] is width divided by height. */
    fun hints(aspect: Float, lengthMs: Long): List<PlaceHint> = buildList {
        if (longestMs != null && lengthMs > longestMs) add(PlaceHint.TOO_LONG)
        else if (this@Platform == REELS && lengthMs > 3 * MINUTE) add(PlaceHint.LONG_FOR_REACH)
        else if (this@Platform == YOUTUBE && lengthMs > 15 * MINUTE) add(PlaceHint.NEEDS_VERIFIED_ACCOUNT)
        val wanted = shape?.ratio
        when {
            wanted == null -> Unit
            this@Platform == SHORTS && aspect > 1.01f -> add(PlaceHint.NOT_A_SHORT)
            this@Platform == YOUTUBE && aspect < 1.01f && lengthMs <= 3 * MINUTE -> add(PlaceHint.BECOMES_A_SHORT)
            aspect / wanted !in 0.95f..1.05f -> add(PlaceHint.LEAVES_BANDS)
        }
    }

    /** The longest part to offer when the video is too long here. */
    fun goodLengthMs(hint: PlaceHint): Long = if (hint == PlaceHint.LONG_FOR_REACH) 3 * MINUTE else longestMs ?: Long.MAX_VALUE

    companion object {
        /** Kilobits per second for a sharp picture without waste. */
        fun suitableKbps(resolution: VideoResolutionPreset, fps: Int): Int {
            val calm = when (resolution) {
                VideoResolutionPreset.SD_540P -> 3_000
                VideoResolutionPreset.HD_720P -> 5_000
                VideoResolutionPreset.FHD_1080P -> 8_000
                VideoResolutionPreset.UHD_2160P -> 40_000
            }
            return if (fps > 30) calm * 3 / 2 else calm
        }
    }
}

private const val MINUTE = 60_000L
