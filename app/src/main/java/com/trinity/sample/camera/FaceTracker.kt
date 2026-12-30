package com.trinity.sample.camera

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln

/** The faces found in one picture. It is filled again and again, so that looking for faces leaves no garbage. */
internal class FoundFaces {
    var count = 0
    /** When the picture was taken, on the clock of the camera's frames. */
    var timeNs = 0L
    val points = Array(MAX) { FloatArray(FaceMap.COUNT * 3) }
    /** The colour of each face's skin and then of its lips: red, green, blue, 0..1. */
    val colors = Array(MAX) { FloatArray(6) }
    /** How bright the whole picture is, 0..1. */
    var light = 0.5f

    companion object {
        const val MAX = 3
    }
}

/**
 * The one euro filter (Casiez, Roussel and Vogel, 2012): smooths a lot while something rests and little while it moves, so
 * that it neither shakes nor lags. [unit] is what counts as one step of the thing that is measured.
 */
internal class Steady(private val restHz: Float, private val follow: Float) {
    var value = 0f
        private set
    /** Per second. */
    var speed = 0f
        private set
    /** How far behind the smoothing leaves a thing that moves evenly, in seconds. */
    var lag = 0f
        private set

    fun start(at: Float) {
        value = at
        speed = 0f
        lag = 0f
    }

    fun add(measured: Float, seconds: Float, unit: Float) {
        val before = value
        speed += share(SPEED_HZ, seconds) * ((measured - before) / (seconds + lag) - speed)
        val part = share(restHz + follow * abs(speed) / unit, seconds)
        value = before + part * (measured - before)
        lag = seconds * (1 - part) / part
    }

    private companion object {
        const val SPEED_HZ = 7f

        fun share(hz: Float, seconds: Float): Float {
            val x = (2 * PI).toFloat() * hz * seconds
            return x / (x + 1)
        }
    }
}

/** One face that is followed from picture to picture. [pose] and [head] are for the moment that was last asked for. */
internal class TrackedFace {
    /** Stays the same as long as the face is in the picture. 0 is nobody. */
    var id = 0
        internal set
    /** 0..1. A face fades in and out. */
    var alpha = 0f
        private set
    val pose = FacePose()
    /** The points of the [FaceMap] in the head's own axes and face widths. They change only when the face itself moves. */
    val head = FloatArray(FaceMap.COUNT * 3)
    /** Of the skin and then of the lips. */
    val colors = FloatArray(6)

    /** How far the mouth is open, 0 closed to 1 wide open. */
    val mouth: Float
        get() = ((head[FaceMap.LOWER_LIP * 3 + 1] - head[FaceMap.UPPER_LIP * 3 + 1] - FaceMap.calmMouth) / 0.2f).coerceIn(0f, 1f)

    private val measured = FacePose()
    private val moves = Array(7) { if (it < 4) Steady(restHz = 1.6f, follow = 6f) else Steady(restHz = 1.2f, follow = 5f) }
    private var foundNs = 0L
    private var shownNs = 0L
    private var misses = 0
    private var finds = 0
    /**
     * A face that is far away, blurred or in profile is often found in one picture and not in the next. It has to stay
     * before it is shown, or things would flash.
     */
    private var isSure = false

    val isFree: Boolean get() = id == 0

    fun start(newId: Int, points: FloatArray, color: FloatArray, timeNs: Long, nowNs: Long) {
        if (!measured.measure(points)) return
        id = newId
        alpha = 0f
        misses = 0
        finds = 1
        isSure = false
        foundNs = timeNs
        shownNs = nowNs
        for (i in moves.indices) moves[i].start(measured.part(i))
        for (i in 0 until FaceMap.COUNT) measured.toHead(points, i * 3, head, i * 3)
        color.copyInto(colors)
    }

    fun found(points: FloatArray, color: FloatArray, timeNs: Long) {
        val seconds = (timeNs - foundNs) / 1e9f
        if (seconds <= 0f || !measured.measure(points)) return
        foundNs = timeNs
        misses = 0
        finds++
        if (finds >= if (abs(measured.yaw) < SIDEWAYS) 2 else ENOUGH_FINDS) isSure = true
        // The short way round, also for a head that is upside down.
        val roll = moves[4].value
        while (measured.roll - roll > PI) measured.roll -= (2 * PI).toFloat()
        while (measured.roll - roll < -PI) measured.roll += (2 * PI).toFloat()
        for (i in moves.indices) moves[i].add(measured.part(i), seconds, if (i < 4) measured.size else 1f)
        for (i in 0 until FaceMap.COUNT) {
            measured.toHead(points, i * 3, local, 0)
            // A blink or a word is followed at once, the finder's shaking is not. Makeup would show it.
            val away = abs(local[0] - head[i * 3]) + abs(local[1] - head[i * 3 + 1])
            val quick = ((away - 0.004f) / 0.02f).coerceIn(0f, 1f)
            val part = seconds / (seconds + REST_SECONDS + quick * (FACE_SECONDS - REST_SECONDS))
            for (axis in 0..2) head[i * 3 + axis] += part * (local[axis] - head[i * 3 + axis])
        }
        val slow = seconds / (seconds + 0.5f)
        for (i in colors.indices) colors[i] += slow * (color[i] - colors[i])
    }

    fun missed() {
        misses++
        finds = 0
    }

    /** Moves on to [nowNs]: a finder's answer is always about a picture that is a little old. */
    fun moveTo(nowNs: Long) {
        val behind = ((nowNs - foundNs) / 1e9f).coerceIn(0f, MOST_AHEAD)
        for (i in moves.indices) {
            val move = moves[i]
            val unit = if (i < 4) moves[3].value else 1f
            // What hardly moves is left alone, because its speed is only noise.
            val sure = ((abs(move.speed) / unit - 0.04f) / 0.25f).coerceIn(0f, 1f)
            set(i, move.value + move.speed * (behind + move.lag) * sure)
        }
        pose.size = pose.size.coerceIn(moves[3].value * 0.7f, moves[3].value * 1.4f)
        pose.turn()

        val away = (nowNs - foundNs) / 1e9f
        val isGone = misses >= 2 || misses == 1 && (away > 0.12f || !isSure) || away > 1f
        val step = ((nowNs - shownNs) / 1e9f).coerceIn(0f, 0.1f)
        shownNs = nowNs
        alpha = (alpha + if (isGone || !isSure) -step / 0.1f else step / 0.1f).coerceIn(0f, 1f)
        if (isGone && alpha == 0f) id = 0
    }

    /** How unlike [found] this face is; under 1 it can be the same one. */
    fun distance(found: FacePose): Float {
        val size = moves[3].value
        return hypot(found.x - pose.x, found.y - pose.y) / maxOf(size, found.size) / 0.8f + abs(ln(found.size / size)) / 1.2f
    }

    fun drop() {
        id = 0
        alpha = 0f
    }

    private fun set(i: Int, value: Float) = when (i) {
        0 -> pose.x = value
        1 -> pose.y = value
        2 -> pose.z = value
        3 -> pose.size = value
        4 -> pose.roll = value
        5 -> pose.yaw = value
        else -> pose.pitch = value
    }

    private fun FacePose.part(i: Int) = when (i) {
        0 -> x
        1 -> y
        2 -> z
        3 -> size
        4 -> roll
        5 -> yaw
        else -> pitch
    }

    private val local = FloatArray(3)

    private companion object {
        /** The furthest that a movement is thought on, in seconds. */
        const val MOST_AHEAD = 0.16f
        /** How slowly the face's own movements are followed, and how slowly points that hardly move. */
        const val FACE_SECONDS = 0.02f
        const val REST_SECONDS = 0.12f
        /** Radians. */
        const val SIDEWAYS = 0.85f
        /** For a face in profile. */
        const val ENOUGH_FINDS = 5
    }
}

/** Follows up to three faces: gives each its id, smooths it, and says where it is at the time of a frame. */
internal class FaceTracker {
    val faces = Array(FoundFaces.MAX) { TrackedFace() }
    var light = 0.5f
        private set
    private var lastId = 0
    private val pose = Array(FoundFaces.MAX) { FacePose() }
    private val isTaken = BooleanArray(FoundFaces.MAX)
    private val isMatched = BooleanArray(FoundFaces.MAX)

    val hasFace: Boolean get() = faces.any { !it.isFree }

    /** Takes in what was found. [nowNs] is the time of the frame that is drawn next. */
    fun add(found: FoundFaces, nowNs: Long) {
        light = found.light
        for (i in 0 until FoundFaces.MAX) {
            isTaken[i] = i >= found.count || !pose[i].measure(found.points[i])
            isMatched[i] = false
        }
        // The two that fit best first.
        while (true) {
            var best = 1f
            var bestFace = -1
            var bestFound = -1
            for (f in faces.indices) if (!faces[f].isFree && !isMatched[f]) for (i in isTaken.indices) if (!isTaken[i]) {
                val distance = faces[f].distance(pose[i])
                if (distance < best) { best = distance; bestFace = f; bestFound = i }
            }
            if (bestFace < 0) break
            faces[bestFace].found(found.points[bestFound], found.colors[bestFound], found.timeNs)
            isMatched[bestFace] = true
            isTaken[bestFound] = true
        }
        for (f in faces.indices) if (!faces[f].isFree && !isMatched[f]) faces[f].missed()
        for (i in isTaken.indices) if (!isTaken[i]) {
            val free = faces.firstOrNull { it.isFree } ?: break
            free.start(++lastId, found.points[i], found.colors[i], found.timeNs, nowNs)
        }
    }

    fun moveTo(nowNs: Long) {
        for (face in faces) if (!face.isFree) face.moveTo(nowNs)
    }

    fun clear() {
        for (face in faces) face.drop()
    }
}
