package com.bakemate.app

import com.presagetech.smartspectra.proto.PointTypes.Point2dFloat
import org.junit.Assert.*
import org.junit.Test

class HeadTiltRecognizerTest {
    private fun calibrate(recognizer: HeadTiltRecognizer, sign: Int = 1) {
        for (t in 0L..900L step 100) recognizer.sample(2f, t)
        assertEquals(TiltPhase.RIGHT, recognizer.phase)
        for (t in 1000L..1500L step 100) recognizer.sample(2f + sign * 20f, t)
        assertEquals(TiltPhase.RETURN, recognizer.phase)
        for (t in 1600L..2000L step 100) recognizer.sample(2f, t)
        assertEquals(TiltPhase.READY, recognizer.phase)
    }

    @Test fun directionsAreLearnedEvenWhenCameraIsMirrored() {
        for (sign in listOf(-1, 1)) {
            val commands = mutableListOf<Boolean>()
            val recognizer = HeadTiltRecognizer { commands.add(it) }
            calibrate(recognizer, sign)
            for (t in 2100L..2800L step 100) recognizer.sample(2f + sign * 22f, t)
            assertEquals(listOf(true), commands)
            for (t in 2900L..3300L step 100) recognizer.sample(2f, t)
            for (t in 3400L..3900L step 100) recognizer.sample(2f - sign * 22f, t)
            assertEquals(listOf(true, false), commands)
        }
    }

    @Test fun shortTiltsAndSignalLossDoNotNavigate() {
        val commands = mutableListOf<Boolean>()
        val recognizer = HeadTiltRecognizer { commands.add(it) }
        calibrate(recognizer)
        recognizer.sample(25f, 2100)
        recognizer.sample(2f, 2200)
        recognizer.sample(null, 2300)
        assertEquals(TiltPhase.CENTER, recognizer.phase)
        recognizer.sample(25f, 2400)
        assertTrue(commands.isEmpty())
    }

    @Test fun timestampGapRequiresCalibrationAgain() {
        val recognizer = HeadTiltRecognizer { fail("Unexpected navigation") }
        calibrate(recognizer)
        recognizer.sample(25f, 2500)
        assertEquals(TiltPhase.CENTER, recognizer.phase)
    }

    @Test fun eyeLineMeasuresRollAndRejectsTurnedFace() {
        val points = MutableList(264) { Point2dFloat.getDefaultInstance() }
        fun put(i: Int, x: Float, y: Float) {
            points[i] = Point2dFloat.newBuilder().setX(x).setY(y).build()
        }
        put(33, 0f, 0f)
        put(263, 10f, 10f)
        put(1, 5f, 5f)
        assertEquals(45f, headTiltAngle(points)!!, 0.001f)
        put(1, 20f, 20f)
        assertNull(headTiltAngle(points))
        assertNull(headTiltAngle(emptyList()))
    }
}
