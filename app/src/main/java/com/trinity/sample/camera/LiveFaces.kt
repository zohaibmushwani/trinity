package com.trinity.sample.camera

/**
 * What the person has chosen for faces. [effectId] is a sticker, [makeupId] a makeup look that is worn with
 * [makeupStrength]; null is none. [smooth] and [bright] are for the skin. All strengths are 0..1.
 */
data class FaceLook(
    val effectId: String? = null,
    val smooth: Float = 0f,
    val bright: Float = 0f,
    val makeupId: String? = null,
    val makeupStrength: Float = 0.7f
) {
    val isOn: Boolean get() = effectId != null || smooth > 0f || bright > 0f || makeupId != null && makeupStrength > 0f
}

/** What the face stage can say to the person. */
enum class FaceStatus {
    /** Nothing is chosen, so nobody looks for faces. */
    OFF,
    GETTING_READY,
    NO_FACE,
    FACE,
    /** Faces cannot be found on this phone. The camera goes on without. */
    NOT_ON_THIS_PHONE
}

/**
 * Draws on faces between the camera and the filter, so that the live picture and the recording both get it.
 * [draw] and [close] are called on the camera's GL thread, with an OpenGL ES 2 context current.
 */
interface FaceStage : AutoCloseable {
    /**
     * Finds faces in [texture] (GL_TEXTURE_2D, upright, unmirrored, row 0 = bottom of the picture, [width] x [height]) and draws
     * the picture with [look] into [framebuffer]. Does not wait for the finder. False when nothing was drawn: use [texture] as it is.
     *
     * Afterwards, whatever the answer: [framebuffer] is bound, the viewport is the whole picture, blending, scissor, depth
     * and face culling are off, and no program, buffer or texture is bound.
     */
    fun draw(texture: Int, width: Int, height: Int, timeNs: Long, look: FaceLook, framebuffer: Int): Boolean
}
