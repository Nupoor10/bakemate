package com.bakemate.app

import com.presagetech.smartspectra.proto.PointTypes.Point2dFloat
import kotlin.math.abs
import kotlin.math.atan2

/** Roll of the line between the outer eye corners, in image coordinates. */
fun headTiltAngle(points: List<Point2dFloat>): Float? {
    if (points.size <= 263) return null
    val a = points[33]
    val b = points[263]
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lengthSquared = dx * dx + dy * dy
    if (!lengthSquared.isFinite() || lengthSquared < 1e-10f) return null
    val nose = points[1]
    val offset = ((nose.x - (a.x + b.x) / 2) * dx +
        (nose.y - (a.y + b.y) / 2) * dy) / lengthSquared
    if (!offset.isFinite() || abs(offset) > 0.22f) return null
    return rollDifference(atan2(dy, dx) * 180f / Math.PI.toFloat(), 0f)
}

private fun rollDifference(angle: Float, reference: Float): Float {
    var difference = (angle - reference) % 180f
    if (difference > 90f) difference -= 180f
    if (difference < -90f) difference += 180f
    return difference
}

enum class TiltPhase { CENTER, RIGHT, RETURN, READY }

/** Calibrate the user's own right direction to handle mirrored camera coordinates. */
class HeadTiltRecognizer(private val onTilt: (Boolean) -> Unit) {
    var phase = TiltPhase.CENTER
        private set
    private var center = 0f
    private var rightSign = 0
    private var lastTime: Long? = null
    private var since: Long? = null
    private var candidate = 0
    private val centerSamples = mutableListOf<Float>()
    private var latched = false
    private var lastCommand: Long? = null

    fun reset() {
        phase = TiltPhase.CENTER
        centerSamples.clear()
        lastTime = null
        since = null
        candidate = 0
        rightSign = 0
        latched = false
        lastCommand = null
    }

    /** Clear an in-flight gesture while retaining completed user calibration. */
    fun signalLost() {
        lastTime = null
        since = null
        candidate = 0
        latched = false
        if (phase != TiltPhase.READY) {
            phase = TiltPhase.CENTER
            centerSamples.clear()
        }
    }

    private fun held(key: Int, now: Long, duration: Long): Boolean {
        if (key == 0) { since = null; candidate = 0; return false }
        if (candidate != key || since == null) { candidate = key; since = now }
        return now - (since ?: now) >= duration
    }

    fun sample(angle: Float?, now: Long) {
        val previous = lastTime
        if (angle == null || !angle.isFinite() ||
            (previous != null && (now <= previous || now - previous > 400))) {
            signalLost()
            if (angle == null || !angle.isFinite()) return
        }
        lastTime = now
        when (phase) {
            TiltPhase.CENTER -> {
                if (centerSamples.isNotEmpty() && abs(rollDifference(angle, centerSamples.first())) > 4f) {
                    centerSamples.clear()
                    since = null
                }
                if (since == null) since = now
                centerSamples.add(angle)
                if (now - (since ?: now) >= 800 && centerSamples.size >= 6) {
                    center = centerSamples.first() + centerSamples.map {
                        rollDifference(it, centerSamples.first())
                    }.sorted()[centerSamples.size / 2]
                    centerSamples.clear()
                    since = null
                    phase = TiltPhase.RIGHT
                }
            }
            TiltPhase.RIGHT -> {
                val delta = rollDifference(angle, center)
                val sign = if (abs(delta) >= 12f) if (delta > 0) 1 else -1 else 0
                if (held(sign, now, 450)) {
                    rightSign = sign
                    since = null
                    candidate = 0
                    phase = TiltPhase.RETURN
                }
            }
            TiltPhase.RETURN -> {
                if (held(if (abs(rollDifference(angle, center)) <= 7f) 1 else 0, now, 350)) {
                    since = null
                    candidate = 0
                    phase = TiltPhase.READY
                }
            }
            TiltPhase.READY -> {
                val delta = rollDifference(angle, center)
                if (latched) {
                    if (held(if (abs(delta) <= 7f) 1 else 0, now, 350)) {
                        latched = false
                        since = null
                        candidate = 0
                    }
                    return
                }
                val sign = if (abs(delta) >= 18f) if (delta > 0) 1 else -1 else 0
                if (held(sign, now, 350)) {
                    latched = true
                    since = null
                    candidate = 0
                    if (lastCommand?.let { now - it < 1200 } != true) {
                        lastCommand = now
                        onTilt(sign == rightSign)
                    }
                }
            }
        }
    }
}
