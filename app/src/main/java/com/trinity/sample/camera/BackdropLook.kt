package com.trinity.sample.camera

/**
 * What the person has chosen for the room behind them. [id] is [BLUR], [PHOTO] or one of [Backdrops]; null leaves the room as it
 * is. [blur] is 0..1. [photo] is the path of the person's own picture.
 */
data class BackdropLook(val id: String? = null, val blur: Float = 0.5f, val photo: String? = null) {
    val isOn: Boolean get() = id != null

    companion object {
        const val BLUR = "blur"
        const val PHOTO = "photo"
    }
}

/** What the backdrop stage can say to the person. */
enum class BackdropStatus {
    /** Nothing is chosen, so nobody looks for people. */
    OFF,
    GETTING_READY,
    /** The backdrop is there, but nobody is in front of it. */
    NOBODY,
    PERSON,
    /** The photo is gone or cannot be read. The room is blurred instead. */
    PHOTO_GONE,
    /** It cannot be done on this phone. The camera goes on without. */
    NOT_ON_THIS_PHONE
}

/**
 * Changes the room behind the person, between the camera and what is drawn on faces, so that the live picture and the
 * recording both get it. All of it is called on the camera's GL thread, with an OpenGL ES 2 context current.
 */
interface BackdropStage : AutoCloseable {
    /**
     * Draws [texture] (GL_TEXTURE_2D, upright, unmirrored, row 0 = bottom of the picture, [width] x [height]) with [look] into
     * [framebuffer]. [isMirrored] says that the result is shown like a mirror. Does not wait for the finder and does not fail.
     * False when nothing was drawn: use [texture] as it is.
     *
     * Afterwards, whatever the answer: [framebuffer] is bound, the viewport is the whole picture, blending, scissor, depth
     * and face culling are off, and no program, buffer or texture is bound.
     */
    fun draw(texture: Int, width: Int, height: Int, timeNs: Long, isMirrored: Boolean, look: BackdropLook, framebuffer: Int): Boolean

    /** Nothing is chosen any more. Called on the same thread as [draw]. */
    fun rest()
}
