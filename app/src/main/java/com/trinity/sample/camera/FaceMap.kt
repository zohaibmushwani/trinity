package com.trinity.sample.camera

/**
 * The points of a face that Trinity uses, taken from the 478 that the finder gives. "Left" and "right" are sides of
 * the picture, not of the person. A list of points holds x, y, z for each: x to the right and y down, both in widths of
 * the picture, z away from the camera on the same scale.
 */
internal object FaceMap {
    /** The edge of the face, clockwise from the top of the forehead. */
    val oval = 0 until 36
    val leftEye = 36 until 44
    val rightEye = 44 until 52
    val leftBrow = 52 until 62
    val rightBrow = 62 until 72
    /** Clockwise from the left corner of the mouth. */
    val lips = 72 until 84

    const val TOP = 0
    const val RIGHT_SIDE = 8
    const val CHIN = 18
    const val LEFT_SIDE = 28
    const val LEFT_EYE_OUTER = 36
    const val LEFT_EYE_INNER = 40
    const val RIGHT_EYE_OUTER = 44
    const val RIGHT_EYE_INNER = 48
    const val MOUTH_LEFT = 72
    const val MOUTH_RIGHT = 78
    const val LEFT_IRIS = 84
    const val RIGHT_IRIS = 85
    const val BRIDGE = 86
    const val NOSE_TIP = 87
    const val NOSE_BASE = 88
    const val LEFT_NOSTRIL = 89
    const val RIGHT_NOSTRIL = 90
    const val LIP_GROOVE = 91
    const val UPPER_LIP = 92
    const val LOWER_LIP = 93
    const val LEFT_CHEEK = 94
    const val RIGHT_CHEEK = 95
    const val FOREHEAD = 96

    // For makeup, closer together. The lips are clockwise from the left corner, and each point of the one has its
    // partner in the other; the rest goes from the outer corner of the eye to the inner one.
    val outerLips = 97 until 117
    val innerLips = 117 until 137
    val leftLid = 137 until 146
    val rightLid = 146 until 155
    /** Where the lid folds. */
    val leftFold = 155 until 162
    val rightFold = 162 until 169
    const val COUNT = 169

    /** Which of the finder's points these are, in the order used here. */
    val finderPoints = intArrayOf(
        10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365, 379, 378, 400, 377,
        152, 148, 176, 149, 150, 136, 172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109,
        33, 161, 159, 157, 133, 154, 145, 163, 263, 388, 386, 384, 362, 381, 374, 390, 70, 63,
        105, 66, 107, 55, 65, 52, 53, 46, 300, 293, 334, 296, 336, 285, 295, 282, 283, 276,
        61, 40, 37, 0, 267, 270, 291, 321, 314, 17, 84, 91, 468, 473, 168, 1, 2, 98,
        327, 164, 13, 14, 50, 280, 151, 61, 185, 40, 39, 37, 0, 267, 269, 270, 409, 291,
        375, 321, 405, 314, 17, 84, 181, 91, 146, 78, 191, 80, 81, 82, 13, 312, 311, 310,
        415, 308, 324, 318, 402, 317, 14, 87, 178, 88, 95, 33, 246, 161, 160, 159, 158, 157,
        173, 133, 263, 466, 388, 387, 386, 385, 384, 398, 362, 247, 30, 29, 27, 28, 56, 190,
        467, 260, 259, 257, 258, 286, 414
    )

    /**
     * A calm face seen from the front, in face widths around its centre. It is MediaPipe's canonical face model
     * (Apache License 2.0), cut down to these points.
     */
    val calmFace = floatArrayOf(
        0.000f, -0.348f, -0.140f, 0.123f, -0.347f, -0.126f, 0.230f, -0.332f, -0.091f, 0.335f, -0.298f, -0.021f,
        0.410f, -0.241f, 0.060f, 0.462f, -0.164f, 0.146f, 0.493f, -0.077f, 0.217f, 0.505f, 0.036f, 0.283f,
        0.500f, 0.147f, 0.311f, 0.492f, 0.259f, 0.311f, 0.474f, 0.379f, 0.300f, 0.438f, 0.503f, 0.266f,
        0.388f, 0.597f, 0.194f, 0.332f, 0.659f, 0.106f, 0.265f, 0.712f, 0.027f, 0.209f, 0.747f, -0.030f,
        0.151f, 0.776f, -0.083f, 0.084f, 0.797f, -0.115f, 0.000f, 0.804f, -0.126f, -0.084f, 0.797f, -0.115f,
        -0.151f, 0.776f, -0.083f, -0.209f, 0.747f, -0.030f, -0.265f, 0.712f, 0.027f, -0.332f, 0.659f, 0.106f,
        -0.388f, 0.597f, 0.194f, -0.438f, 0.503f, 0.266f, -0.474f, 0.379f, 0.300f, -0.492f, 0.259f, 0.311f,
        -0.500f, 0.147f, 0.311f, -0.505f, 0.036f, 0.283f, -0.493f, -0.077f, 0.217f, -0.462f, -0.164f, 0.146f,
        -0.410f, -0.241f, 0.060f, -0.335f, -0.298f, -0.021f, -0.230f, -0.332f, -0.091f, -0.123f, -0.347f, -0.126f,
        -0.290f, 0.017f, -0.054f, -0.262f, 0.004f, -0.075f, -0.207f, -0.003f, -0.100f, -0.149f, 0.002f, -0.094f,
        -0.121f, 0.022f, -0.093f, -0.149f, 0.034f, -0.089f, -0.207f, 0.041f, -0.094f, -0.262f, 0.029f, -0.072f,
        0.290f, 0.017f, -0.054f, 0.262f, 0.004f, -0.075f, 0.207f, -0.003f, -0.100f, 0.149f, 0.002f, -0.094f,
        0.121f, 0.022f, -0.093f, 0.149f, 0.034f, -0.089f, 0.207f, 0.041f, -0.094f, 0.262f, 0.029f, -0.072f,
        -0.373f, -0.087f, -0.032f, -0.325f, -0.123f, -0.092f, -0.260f, -0.143f, -0.139f, -0.180f, -0.142f, -0.175f,
        -0.091f, -0.136f, -0.194f, -0.080f, -0.080f, -0.181f, -0.173f, -0.105f, -0.169f, -0.244f, -0.103f, -0.144f,
        -0.299f, -0.090f, -0.112f, -0.343f, -0.063f, -0.067f, 0.373f, -0.087f, -0.032f, 0.325f, -0.123f, -0.092f,
        0.260f, -0.143f, -0.139f, 0.180f, -0.142f, -0.175f, 0.091f, -0.136f, -0.194f, 0.080f, -0.080f, -0.181f,
        0.173f, -0.105f, -0.169f, 0.244f, -0.103f, -0.144f, 0.299f, -0.090f, -0.112f, 0.343f, -0.063f, -0.067f,
        -0.160f, 0.474f, -0.127f, -0.125f, 0.439f, -0.176f, -0.046f, 0.408f, -0.231f, 0.000f, 0.413f, -0.238f,
        0.046f, 0.408f, -0.231f, 0.125f, 0.439f, -0.176f, 0.160f, 0.474f, -0.127f, 0.120f, 0.506f, -0.162f,
        0.046f, 0.536f, -0.203f, 0.000f, 0.541f, -0.209f, -0.046f, 0.536f, -0.203f, -0.120f, 0.506f, -0.162f,
        -0.206f, 0.019f, -0.085f, 0.206f, 0.019f, -0.085f, 0.000f, -0.023f, -0.189f, 0.000f, 0.264f, -0.335f,
        0.000f, 0.327f, -0.243f, -0.092f, 0.302f, -0.189f, 0.092f, 0.302f, -0.189f, 0.000f, 0.355f, -0.234f,
        0.000f, 0.451f, -0.188f, 0.000f, 0.487f, -0.200f, -0.311f, 0.236f, -0.078f, 0.311f, 0.236f, -0.078f,
        0.000f, -0.236f, -0.175f, -0.160f, 0.474f, -0.127f, -0.149f, 0.455f, -0.146f, -0.125f, 0.439f, -0.176f,
        -0.093f, 0.419f, -0.206f, -0.046f, 0.408f, -0.231f, 0.000f, 0.413f, -0.238f, 0.046f, 0.408f, -0.231f,
        0.093f, 0.419f, -0.206f, 0.125f, 0.439f, -0.176f, 0.149f, 0.455f, -0.146f, 0.160f, 0.474f, -0.127f,
        0.143f, 0.491f, -0.140f, 0.120f, 0.506f, -0.162f, 0.086f, 0.524f, -0.187f, 0.046f, 0.536f, -0.203f,
        0.000f, 0.541f, -0.209f, -0.046f, 0.536f, -0.203f, -0.086f, 0.524f, -0.187f, -0.120f, 0.506f, -0.162f,
        -0.143f, 0.491f, -0.140f, -0.140f, 0.470f, -0.111f, -0.120f, 0.458f, -0.125f, -0.096f, 0.454f, -0.148f,
        -0.067f, 0.451f, -0.169f, -0.035f, 0.451f, -0.183f, 0.000f, 0.451f, -0.188f, 0.035f, 0.451f, -0.183f,
        0.067f, 0.451f, -0.169f, 0.096f, 0.454f, -0.148f, 0.120f, 0.458f, -0.125f, 0.140f, 0.470f, -0.111f,
        0.119f, 0.478f, -0.134f, 0.100f, 0.479f, -0.157f, 0.072f, 0.482f, -0.182f, 0.038f, 0.485f, -0.196f,
        0.000f, 0.487f, -0.200f, -0.038f, 0.485f, -0.196f, -0.072f, 0.482f, -0.182f, -0.100f, 0.479f, -0.157f,
        -0.119f, 0.478f, -0.134f, -0.290f, 0.017f, -0.054f, -0.277f, 0.010f, -0.064f, -0.262f, 0.004f, -0.075f,
        -0.239f, -0.000f, -0.090f, -0.207f, -0.003f, -0.100f, -0.178f, -0.003f, -0.100f, -0.149f, 0.002f, -0.094f,
        -0.130f, 0.012f, -0.092f, -0.121f, 0.022f, -0.093f, 0.290f, 0.017f, -0.054f, 0.277f, 0.010f, -0.064f,
        0.262f, 0.004f, -0.075f, 0.239f, -0.000f, -0.090f, 0.207f, -0.003f, -0.100f, 0.178f, -0.003f, -0.100f,
        0.149f, 0.002f, -0.094f, 0.130f, 0.012f, -0.092f, 0.121f, 0.022f, -0.093f, -0.296f, 0.001f, -0.065f,
        -0.271f, -0.009f, -0.090f, -0.244f, -0.016f, -0.107f, -0.209f, -0.020f, -0.116f, -0.174f, -0.018f, -0.114f,
        -0.143f, -0.012f, -0.108f, -0.116f, 0.004f, -0.101f, 0.296f, 0.001f, -0.065f, 0.271f, -0.009f, -0.090f,
        0.244f, -0.016f, -0.107f, 0.209f, -0.020f, -0.116f, 0.174f, -0.018f, -0.114f, 0.143f, -0.012f, -0.108f,
        0.116f, 0.004f, -0.101f
    )

    /** How far open the lips of [calmFace] are, in face widths. */
    val calmMouth = calmFace[LOWER_LIP * 3 + 1] - calmFace[UPPER_LIP * 3 + 1]
}
