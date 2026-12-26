package com.bakemate.app

import com.presagetech.smartspectra.proto.PointTypes.Point2dFloat
import org.junit.Assert.*
import org.junit.Test

class HeadNodRecognizerTest {
    private fun calibrate(recognizer: HeadNodRecognizer) {
        for (time in 0L..1000L step 100) recognizer.sample(0.45f, time)
        assertTrue(recognizer.ready)
    }

    @Test fun twoReturnsTriggerOnceAndCooldownBlocksRepeats() {
        var count = 0
        val recognizer = HeadNodRecognizer { count++ }
        calibrate(recognizer)
        recognizer.sample(0.53f, 1100)
        recognizer.sample(0.45f, 1300)
        recognizer.sample(0.53f, 1500)
        recognizer.sample(0.45f, 1700)
        assertEquals(1, count)
        recognizer.sample(0.53f, 1800)
        recognizer.sample(0.45f, 2000)
        recognizer.sample(0.53f, 2200)
        recognizer.sample(0.45f, 2400)
        assertEquals(1, count)
    }

    @Test fun missingSignalAndOppositeDirectionsDoNotTrigger() {
        var count = 0
        val recognizer = HeadNodRecognizer { count++ }
        calibrate(recognizer)
        recognizer.sample(0.53f, 1100)
        recognizer.sample(0.45f, 1300)
        recognizer.sample(0.37f, 1500)
        recognizer.sample(0.45f, 1700)
        assertEquals(0, count)
        recognizer.sample(null, 1800)
        assertFalse(recognizer.ready)
        recognizer.sample(0.53f, 1900)
        recognizer.sample(0.45f, 2100)
        assertEquals(0, count)
    }

    @Test fun slowMotionAndJitterDoNotTrigger() {
        var count = 0
        val recognizer = HeadNodRecognizer { count++ }
        calibrate(recognizer)
        recognizer.sample(0.46f, 1100)
        recognizer.sample(0.53f, 1200)
        for (time in 1400L..2200L step 200) recognizer.sample(0.53f, time)
        recognizer.sample(0.45f, 2400)
        assertEquals(0, count)
    }

    @Test fun signalIsScaleAndTranslationInvariantAndRejectsTurnedFace() {
        fun mesh(scale: Float, offset: Float, noseX: Float): List<Point2dFloat> {
            val points = MutableList(264) { Point2dFloat.getDefaultInstance() }
            fun put(index: Int, x: Float, y: Float) {
                points[index] = Point2dFloat.newBuilder().setX(offset + x * scale)
                    .setY(offset + y * scale).build()
            }
            put(33, 0f, 0f)
            put(263, 10f, 0f)
            put(1, noseX, 4f)
            put(152, 5f, 12f)
            return points
        }
        assertEquals(0.4f, headNodSignal(mesh(3f, 20f, 5f))!!, 0.0001f)
        assertNull(headNodSignal(mesh(1f, 0f, 9f)))
        assertNull(headNodSignal(emptyList()))
    }
}
