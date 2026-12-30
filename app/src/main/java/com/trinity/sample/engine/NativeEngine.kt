package com.trinity.sample.engine

/** Calls into the C++ engine. Use [SoundMixer] and [FrameRenderer] instead of this. */
internal object NativeEngine {
    init {
        System.loadLibrary("trinity_engine")
        check(clipStride() == SoundMixer.CLIP_STRIDE && layerStride() == Layer.STRIDE) {
            "The C++ and Kotlin halves of the engine do not match"
        }
    }

    private external fun clipStride(): Int
    private external fun layerStride(): Int

    external fun mixerCreate(): Long
    external fun mixerDestroy(handle: Long)
    external fun mixerSetClips(
        handle: Long, ids: Array<String>, paths: Array<String>, numbers: DoubleArray, speeds: Array<FloatArray>,
        envelopes: Array<FloatArray>
    ): Int
    external fun mixerRender(handle: Long, position: Long, out: ShortArray, frames: Int)

    external fun mixerLevels(handle: Long, out: FloatArray)

    external fun compositorCreate(): Long
    external fun compositorInit(handle: Long, external: Boolean): String?
    external fun compositorDraw(handle: Long, layers: FloatArray, count: Int, width: Int, height: Int)
    external fun compositorDestroy(handle: Long)
}
