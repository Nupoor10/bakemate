package com.bakemate.app

enum class BreathingQuality { WAITING, COLLECTING, READY, LOST }
data class TraceSample(val timestampUs: Long, val value: Float, val stable: Boolean)
data class RateSample(val timestampUs: Long, val breathsPerMinute: Float, val stable: Boolean)

data class BreathingReading(
    val quality: BreathingQuality = BreathingQuality.WAITING,
    val trace: List<Float> = emptyList(),
    val rate: Int? = null,
    val collectedSeconds: Int = 0
)

/** Keeps a short, timestamped trace and removes stale readings when capture is interrupted. */
class BreathingSignalTracker {
    private val trace = ArrayDeque<TraceSample>()
    private var lastTraceUs = Long.MIN_VALUE
    private var lastRateUs = Long.MIN_VALUE
    private var firstSampleAt: Long? = null
    private var lastSampleAt: Long? = null
    private var rateAt: Long? = null
    private var rate: Int? = null
    private var traceStable = false
    private var lost = false

    fun reset(signalLost: Boolean = false): BreathingReading {
        trace.clear()
        lastTraceUs = Long.MIN_VALUE
        lastRateUs = Long.MIN_VALUE
        firstSampleAt = null
        lastSampleAt = null
        rateAt = null
        rate = null
        traceStable = false
        lost = signalLost
        return BreathingReading(quality = if (lost) BreathingQuality.LOST else BreathingQuality.WAITING)
    }

    fun accept(samples: List<TraceSample>, rates: List<RateSample>, nowMs: Long): BreathingReading {
        samples.forEach { sample ->
            if (sample.timestampUs > lastTraceUs && sample.value.isFinite()) {
                lastTraceUs = sample.timestampUs
                if (firstSampleAt == null) firstSampleAt = nowMs
                lastSampleAt = nowMs
                lost = false
                traceStable = sample.stable
                trace.addLast(sample)
                while (trace.size > 600 || (trace.isNotEmpty() && lastTraceUs - trace.first().timestampUs > 12_000_000L)) {
                    trace.removeFirst()
                }
            }
        }
        rates.forEach { sample ->
            if (sample.timestampUs > lastRateUs) {
                lastRateUs = sample.timestampUs
                if (sample.stable && sample.breathsPerMinute.isFinite() && sample.breathsPerMinute > 0f) {
                    rate = kotlin.math.round(sample.breathsPerMinute).toInt()
                    rateAt = nowMs
                } else {
                    rate = null
                    rateAt = null
                }
            }
        }
        return snapshot(nowMs)
    }

    fun snapshot(nowMs: Long): BreathingReading {
        val last = lastSampleAt
        if (last != null && nowMs - last > 4000) return reset(signalLost = true)
        if (rateAt?.let { nowMs - it > 45000 } == true) {
            rate = null
            rateAt = null
        }
        val ready = traceStable && rate != null && trace.size >= 2
        val quality = when {
            ready -> BreathingQuality.READY
            last != null -> BreathingQuality.COLLECTING
            lost -> BreathingQuality.LOST
            else -> BreathingQuality.WAITING
        }
        val visibleTrace = if (ready) trace.filter { it.stable }.map { it.value } else trace.map { it.value }
        return BreathingReading(quality, visibleTrace,
            if (ready) rate else null, firstSampleAt?.let { ((nowMs - it) / 1000).toInt().coerceAtLeast(0) } ?: 0)
    }
}

data class GuidePhase(val inhaling: Boolean, val progress: Float, val expansion: Float, val secondsLeft: Int)

fun breathingGuide(elapsedMs: Long): GuidePhase {
    val phase = (elapsedMs.coerceAtLeast(0) % 10000).toFloat() / 1000f
    val inhale = phase < 4f
    val progress = if (inhale) phase / 4f else (phase - 4f) / 6f
    val left = kotlin.math.ceil(if (inhale) 4f - phase else 10f - phase).toInt()
    return GuidePhase(inhale, progress, if (inhale) progress else 1f - progress, left)
}
