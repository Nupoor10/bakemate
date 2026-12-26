package com.bakemate.app

import com.presagetech.smartspectra.proto.PointTypes.Point2dFloat
import kotlin.math.abs
import kotlin.math.sqrt

/** Nose position along the face's vertical axis, in units of eye-corner distance.
 * This is an experimental pitch proxy. Reject strongly turned faces.
 */
fun headNodSignal(points: List<Point2dFloat>): Float? {
    if (points.size <= 263) return null
    val left = points[33]
    val right = points[263]
    val nose = points[1]
    val chin = points[152]
    val dx = right.x - left.x
    val dy = right.y - left.y
    val width = sqrt(dx * dx + dy * dy)
    if (!width.isFinite() || width < 0.00001f) return null
    val ex = (left.x + right.x) / 2
    val ey = (left.y + right.y) / 2
    val horizontal = ((nose.x - ex) * dx + (nose.y - ey) * dy) / (width * width)
    var vertical = (-(nose.x - ex) * dy + (nose.y - ey) * dx) / (width * width)
    val chinSide = (-(chin.x - ex) * dy + (chin.y - ey) * dx) / (width * width)
    if (chinSide < 0) vertical = -vertical
    return vertical.takeIf { it.isFinite() && abs(horizontal) < 0.22f && abs(chinSide) > 0.3f }
}

/** Calibrate at rest, then require two excursions in the same direction with a return to center. */
class HeadNodRecognizer(private val onNod: () -> Unit) {
    private var baseline: Float? = null
    private var calibrationAt: Long? = null
    private val samples = mutableListOf<Float>()
    private var lastTime: Long? = null
    private var excursionAt: Long? = null
    private var direction = 0
    private var firstAt: Long? = null
    private var firstDirection = 0
    private var lastCommand: Long? = null
    val ready get() = baseline != null

    fun reset() {
        baseline = null
        calibrationAt = null
        samples.clear()
        lastTime = null
        clearMotion()
        lastCommand = null
    }

    fun signalLost() {
        lastTime = null
        clearMotion()
        if (baseline == null) {
            calibrationAt = null
            samples.clear()
        }
    }

    private fun clearMotion() {
        excursionAt = null
        direction = 0
        firstAt = null
        firstDirection = 0
    }

    fun sample(value: Float?, now: Long) {
        val previous = lastTime
        if (value == null || !value.isFinite() || (previous != null && (now <= previous || now - previous > 400))) {
            signalLost()
            if (value == null || !value.isFinite()) return
        }
        lastTime = now
        val center = baseline
        if (center == null) {
            if (calibrationAt == null) calibrationAt = now
            samples.add(value)
            if (now - (calibrationAt ?: now) >= 800 && samples.size >= 6) {
                val sorted = samples.sorted()
                if (sorted.last() - sorted.first() <= 0.04f) {
                    baseline = sorted[sorted.size / 2]
                } else {
                    calibrationAt = now
                }
                samples.clear()
            }
            return
        }
        if (lastCommand?.let { now - it < 1500 } == true) return
        val delta = value - center
        val start = excursionAt
        if (start != null) {
            if (now - start > 700) {
                clearMotion()
            } else if (abs(delta) < 0.025f) {
                excursionAt = null
                if (now - start >= 100) {
                    val first = firstAt
                    if (first != null && now - first in 150..900 && firstDirection == direction) {
                        clearMotion()
                        lastCommand = now
                        onNod()
                    } else {
                        firstAt = now
                        firstDirection = direction
                    }
                }
                direction = 0
            }
            return
        }
        if (firstAt?.let { now - it > 900 } == true) firstAt = null
        if (abs(delta) >= 0.04f) {
            excursionAt = now
            direction = if (delta > 0) 1 else -1
        } else if (abs(delta) < 0.025f && firstAt == null) {
            baseline = center + 0.015f * delta
        }
    }
}
