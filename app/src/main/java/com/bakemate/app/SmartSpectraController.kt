package com.bakemate.app

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import androidx.lifecycle.lifecycleScope
import com.presagetech.smartspectra.CameraSelection
import com.presagetech.smartspectra.SmartSpectraConfig
import com.presagetech.smartspectra.SmartSpectraSdk
import com.presagetech.smartspectra.proto.MetricTypesProto.MetricType
import com.presagetech.smartspectra.proto.PointTypes.Point2dFloat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.sqrt

data class SensorState(
    val status: String = "Waiting for camera",
    val breathing: BreathingReading = BreathingReading(),
    val failed: Boolean = false,
    val calibrated: Boolean = false,
    val calibrating: Boolean = false,
    val eyeClosed: Boolean? = null,
    val detectedGesture: String? = null,
    val gestureHint: String = "Calibrate eyes before using gestures.",
    val tiltEnabled: Boolean = false,
    val tiltReady: Boolean = false,
    val tiltHint: String = "Head tilt is off",
    val voiceCommandTriggerCount: Int = 0,
    val voiceHint: String = "Voice commands are temporarily on hold."
)

/** Converts binary blink samples into deliberate commands. */
class BlinkRecognizer(
    private val command: (String) -> Unit,
    private val allowDoubleBlink: Boolean = true
) {
    private var downAt: Long? = null
    private var firstRelease: Long? = null
    private var lastCommand = Long.MIN_VALUE

    fun reset() {
        downAt = null
        firstRelease = null
        lastCommand = Long.MIN_VALUE
    }

    fun sample(closed: Boolean, now: Long) {
        if (closed && downAt == null) downAt = now
        if (!closed) {
            val start = downAt ?: return
            downAt = null
            val duration = now - start
            if (lastCommand != Long.MIN_VALUE && now - lastCommand < 1600) return
            if (duration >= 900) {
                firstRelease = null
                lastCommand = now
                command("timer")
            } else if (duration in 80..450 && allowDoubleBlink) {
                val previous = firstRelease
                if (previous != null && start - previous in 80..500) {
                    firstRelease = null
                    lastCommand = now
                    command("read")
                } else firstRelease = now
            } else firstRelease = null
        }
    }
}

/** Eye aspect ratios using the MediaPipe face mesh eyelid and corner indices. */
fun eyeAspectRatios(points: List<Point2dFloat>): Pair<Float, Float>? {
    if (points.size < 388) return null
    fun distance(a: Int, b: Int): Float {
        val dx = points[a].x - points[b].x
        val dy = points[a].y - points[b].y
        return sqrt(dx * dx + dy * dy)
    }
    fun eye(a: Int, b: Int, c: Int, d: Int, left: Int, right: Int): Float? {
        val width = distance(left, right)
        if (width < 0.00001f) return null
        return (distance(a, b) + distance(c, d)) / (2 * width)
    }
    val right = eye(160, 144, 158, 153, 33, 133) ?: return null
    val left = eye(387, 373, 385, 380, 263, 362) ?: return null
    if (!right.isFinite() || !left.isFinite() || right < 0f || left < 0f) return null
    return right to left
}

fun eyeAspectRatio(points: List<Point2dFloat>): Float? =
    eyeAspectRatios(points)?.let { ((it.first + it.second) / 2).takeIf { value -> value.isFinite() } }

/** A wink is unilateral closure held for 650 ms while the other eye stays open. */
class WinkRecognizer(private val onWink: () -> Unit) {
    private var closedAt: Long? = null
    private var releasedAt: Long? = null
    private var armed = true
    private var lastWinkAt = Long.MIN_VALUE

    fun reset() {
        closedAt = null
        releasedAt = null
        armed = true
        lastWinkAt = Long.MIN_VALUE
    }

    fun sample(right: Float, left: Float, baseline: Pair<Float, Float>, now: Long) {
        val rightClosed = right < baseline.first * 0.62f
        val leftClosed = left < baseline.second * 0.62f
        val rightOpen = right > baseline.first * 0.68f
        val leftOpen = left > baseline.second * 0.68f
        val unilateralWink = (rightClosed && leftOpen) || (leftClosed && rightOpen)
        if (!armed) {
            if (!rightClosed && !leftClosed) {
                if (releasedAt == null) releasedAt = now
                if (now - (releasedAt ?: now) >= 250) {
                    armed = true
                    releasedAt = null
                }
            } else releasedAt = null
            return
        }
        if (!unilateralWink) {
            closedAt = null
            return
        }
        if (closedAt == null) closedAt = now
        if (now - (closedAt ?: now) >= 500 &&
            (lastWinkAt == Long.MIN_VALUE || now - lastWinkAt >= 1200)) {
            armed = false
            lastWinkAt = now
            closedAt = null
            onWink()
        }
    }
}

class SmartSpectraController(
    private val activity: ComponentActivity,
    private val onCommand: (String) -> Unit
) {
    private val sdk by lazy { SmartSpectraSdk.shared }
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(SensorState())
    val state = mutable.asStateFlow()
    private var preview: PreviewView? = null
    private var sharedPreview: PreviewView? = null
    private var requested: Screen? = null
    private var active: Screen? = null
    private var activePreview: PreviewView? = null
    private var resumed = false
    private var validFrame = false
    private val breathingTracker = BreathingSignalTracker()
    private var lastLandmarkTimestamp = Long.MIN_VALUE
    private var openEyeRatio: Float? = null
    private var openEyeRatios: Pair<Float, Float>? = null
    private var calibrationStart: Long? = null
    private val calibrationSamples = mutableListOf<Pair<Float, Float>>()
    private var tiltEnabled = false
    private val tiltRecognizer = HeadTiltRecognizer { right ->
        mutable.update { it.copy(
            tiltHint = if (right) "Right tilt recognized" else "Left tilt recognized",
            detectedGesture = if (right) "Tilt right detected" else "Tilt left detected"
        ) }
        onCommand(if (right) "next" else "previous")
    }
    private val recognizer = BlinkRecognizer(command = { command ->
        mutable.update { it.copy(
            detectedGesture = if (command == "timer") "Blink hold detected" else "Double blink detected",
            gestureHint = if (command == "timer") "Blink hold detected" else "Double blink detected"
        ) }
        onCommand(command)
    }, allowDoubleBlink = true)
    private val winkRecognizer = WinkRecognizer {
        mutable.update { it.copy(detectedGesture = "Long wink detected.") }
        onCommand("toggleBakeUnwind")
    }

    init {
        if (BuildConfig.SMARTSPECTRA_API_KEY.isNotBlank()) {
            sdk.validationStatus.observe(activity) { status ->
                if (active != null && status != null) {
                    validFrame = status.code.name == "OK"
                    if (!validFrame) {
                        recognizer.reset()
                        tiltRecognizer.signalLost()
                        winkRecognizer.reset()
                        val reading = if (active == Screen.UNWIND)
                            breathingTracker.reset(signalLost = mutable.value.breathing.quality != BreathingQuality.WAITING)
                        else BreathingReading()
                        mutable.update { it.copy(status = status.hint, detectedGesture = null,
                            breathing = reading, gestureHint = "Waiting for a clear face signal",
                            tiltReady = tiltEnabled && tiltRecognizer.phase == TiltPhase.READY,
                            tiltHint = if (tiltEnabled) "${status.hint} Gesture calibration is kept." else "Head tilt is off",
                            voiceHint = "Waiting for a clear face signal.") }
                    } else mutable.update { it.copy(status = "Signal positioned correctly") }
                }
            }
            sdk.error.observe(activity) { error ->
                if (error != null && active != null) {
                    mutable.update { SensorState(status = "Camera error: ${error.message ?: "Unknown"}", failed = true) }
                }
            }
            sdk.metrics.observe(activity) { metrics ->
                if (metrics == null || active == null || !validFrame) return@observe
                if (active == Screen.BAKE) {
                    if (tiltEnabled) {
                        metrics.face.landmarksList.forEach { sample ->
                            if (sample.timestamp > lastTiltTimestamp) {
                                lastTiltTimestamp = sample.timestamp
                                val oldPhase = tiltRecognizer.phase
                                tiltRecognizer.sample(if (sample.reset) null else headTiltAngle(sample.valueList),
                                    sample.timestamp / 1000)
                                if (oldPhase != tiltRecognizer.phase) mutable.update {
                                    it.copy(tiltReady = tiltRecognizer.phase == TiltPhase.READY,
                                        tiltHint = tiltHint(tiltRecognizer.phase))
                                }
                            }
                        }
                    }
                    if (openEyeRatio != null || mutable.value.calibrating) {
                        metrics.face.landmarksList.forEach { sample ->
                            if (sample.timestamp > lastLandmarkTimestamp) {
                                lastLandmarkTimestamp = sample.timestamp
                                if (sample.reset) {
                                    recognizer.reset()
                                    winkRecognizer.reset()
                                    mutable.update { it.copy(detectedGesture = null) }
                                } else eyeAspectRatios(sample.valueList)?.let { ratios ->
                                    val now = sample.timestamp / 1000
                                    if (mutable.value.calibrating) {
                                        if (calibrationStart == null) calibrationStart = now
                                        calibrationSamples.add(ratios)
                                        if (now - (calibrationStart ?: now) >= 2000) {
                                            val sortedRight = calibrationSamples.map { it.first }.sorted()
                                            val sortedLeft = calibrationSamples.map { it.second }.sorted()
                                            val medianRight = sortedRight.getOrNull(sortedRight.size / 2)
                                            val medianLeft = sortedLeft.getOrNull(sortedLeft.size / 2)
                                            if (sortedRight.size >= 10 && medianRight != null && medianLeft != null &&
                                                medianRight in 0.1f..0.7f && medianLeft in 0.1f..0.7f) {
                                                openEyeRatios = medianRight to medianLeft
                                                openEyeRatio = (medianRight + medianLeft) / 2f
                                                mutable.update { it.copy(calibrated = true, calibrating = false,
                                                    gestureHint = "Eyes ready. Continue with the head tilt check. Double blink reads or stops reading; long wink switches to Unwind.") }
                                            } else {
                                                mutable.update { it.copy(calibrating = false,
                                                    gestureHint = "Calibration failed. Face the camera and try again.") }
                                            }
                                            calibrationStart = null
                                            calibrationSamples.clear()
                                            recognizer.reset()
                                        }
                                    } else {
                                        val baseline = openEyeRatio ?: return@let
                                        val ratio = (ratios.first + ratios.second) / 2f
                                        val wasClosed = mutable.value.eyeClosed == true
                                        val closed = if (wasClosed) ratio < baseline * 0.82f else ratio < baseline * 0.55f
                                        recordEye(closed, now)
                                        openEyeRatios?.let { winkRecognizer.sample(ratios.first, ratios.second, it, now) }
                                    }
                                }
                            }
                        }
                    } else mutable.update {
                        it.copy(gestureHint = "Calibrate eyes before using gestures.")
                    }
                } else if (active == Screen.UNWIND) {
                    metrics.face.landmarksList.forEach { sample ->
                        if (sample.timestamp > lastLandmarkTimestamp) {
                            lastLandmarkTimestamp = sample.timestamp
                            if (sample.reset) winkRecognizer.reset()
                            else eyeAspectRatios(sample.valueList)?.let { ratios ->
                                openEyeRatios?.let { winkRecognizer.sample(ratios.first, ratios.second, it, sample.timestamp / 1000) }
                            }
                        }
                    }
                    val samples = metrics.breathing.upperTraceList.map { TraceSample(it.timestamp, it.value, it.stable) }
                    val rates = metrics.breathing.rateList.map {
                        RateSample(it.timestamp, it.value, it.stable && it.confidence > 0f)
                    }
                    val reading = breathingTracker.accept(samples, rates, SystemClock.elapsedRealtime())
                    mutable.update { it.copy(breathing = reading) }
                }
            }
            activity.lifecycleScope.launch {
                while (isActive) {
                    delay(1000)
                    if (active == Screen.UNWIND) {
                        val reading = breathingTracker.snapshot(SystemClock.elapsedRealtime())
                        mutable.update { if (it.breathing != reading) it.copy(breathing = reading) else it }
                    }
                }
            }
        }
    }

    private fun recordEye(closed: Boolean, timeMs: Long, recognize: Boolean = true) {
        val old = mutable.value.eyeClosed
        if (old != closed) mutable.update { it.copy(eyeClosed = closed) }
        if (recognize) recognizer.sample(closed, timeMs)
    }

    private var lastTiltTimestamp = Long.MIN_VALUE

    private fun tiltHint(phase: TiltPhase) = when (phase) {
        TiltPhase.CENTER -> "Face the camera and hold still."
        TiltPhase.RIGHT -> "Tilt toward your right shoulder and hold briefly."
        TiltPhase.RETURN -> "Return to center and hold briefly."
        TiltPhase.READY -> "Ready. Tilt right for next or left for previous, then return to center."
    }

    fun setTiltEnabled(enabled: Boolean) {
        tiltEnabled = enabled
        tiltRecognizer.reset()
        lastTiltTimestamp = Long.MIN_VALUE
        mutable.update { it.copy(tiltEnabled = enabled, tiltReady = false,
            tiltHint = if (enabled) tiltHint(TiltPhase.CENTER) else "Head tilt is off") }
    }

    fun calibrate() {
        openEyeRatio = null
        openEyeRatios = null
        calibrationStart = null
        calibrationSamples.clear()
        recognizer.reset()
        mutable.update { it.copy(calibrated = false, calibrating = true, eyeClosed = null,
            gestureHint = "Look at the camera with eyes open for two seconds.") }
    }

    fun resume() { resumed = true; reconcile() }
    fun pause() { resumed = false; reconcile() }
    fun attach(view: PreviewView, screen: Screen) {
        preview = view
        requested = screen
        reconcile()
    }
    fun previewView(context: android.content.Context): PreviewView {
        val current = sharedPreview
        if (current != null) return current
        return PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }.also { sharedPreview = it }
    }
    fun detach(view: PreviewView) {
        if (preview === view) {
            preview = null
            requested = null
            reconcile()
        }
    }

    fun retry() {
        activity.lifecycleScope.launch {
            mutex.withLock {
                active = null
                activePreview = null
                validFrame = false
                breathingTracker.reset()
                recognizer.reset()
                tiltRecognizer.reset()
                lastTiltTimestamp = Long.MIN_VALUE
                runCatching { sdk.stop() }
            }
            reconcile()
        }
    }

    private fun reconcile() {
        if (BuildConfig.SMARTSPECTRA_API_KEY.isBlank()) return
        activity.lifecycleScope.launch {
            mutex.withLock {
                val desired = if (resumed) requested else null
                val view = if (desired != null) preview else null
                if (active != null && (active != desired || activePreview !== view)) {
                    active = null
                    activePreview = null
                    validFrame = false
                    lastLandmarkTimestamp = Long.MIN_VALUE
                    winkRecognizer.reset()
                    calibrationStart = null
                    calibrationSamples.clear()
                    breathingTracker.reset()
                    runCatching { sdk.stop() }
                    recognizer.reset()
                    mutable.value = SensorState(calibrated = openEyeRatio != null, tiltEnabled = tiltEnabled,
                        tiltReady = tiltRecognizer.phase == TiltPhase.READY,
                        tiltHint = if (tiltEnabled) tiltHint(tiltRecognizer.phase) else "Head tilt is off",
                        voiceHint = "Voice commands are temporarily on hold.")
                }
                if (desired != null && view != null && active == null) {
                    mutable.value = SensorState(status = "Starting camera", calibrated = openEyeRatio != null,
                        tiltEnabled = tiltEnabled, tiltReady = tiltRecognizer.phase == TiltPhase.READY,
                        tiltHint = if (tiltEnabled) tiltHint(tiltRecognizer.phase) else "Head tilt is off",
                        voiceHint = "Voice commands are temporarily on hold.")
                    try {
                        sdk.config.apiKey = BuildConfig.SMARTSPECTRA_API_KEY
                        sdk.config.imageOutputEnabled = false
                        sdk.config.enableTelemetry = false
                        sdk.useCamera(CameraSelection.Front)
                        sdk.config.previewSurfaceProvider = view.surfaceProvider
                        sdk.config.requestedMetrics = if (desired == Screen.BAKE)
                            listOf(MetricType.FACE_LANDMARKS)
                        else SmartSpectraConfig.breathingMetrics + MetricType.FACE_LANDMARKS
                        active = desired
                        activePreview = view
                        sdk.start()
                        mutable.update { if (it.status == "Starting camera") it.copy(status = "Camera running") else it }
                    } catch (e: Exception) {
                        active = null
                        activePreview = null
                        mutable.value = SensorState(status = "Camera unavailable: ${e.message ?: "Unknown error"}", failed = true)
                        runCatching { sdk.stop() }
                    }
                }
            }
        }
    }
}
