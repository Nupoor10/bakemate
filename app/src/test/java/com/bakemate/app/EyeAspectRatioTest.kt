package com.bakemate.app

import com.presagetech.smartspectra.proto.PointTypes.Point2dFloat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EyeAspectRatioTest {
    @Test fun measuresBothEyesAndAllowsClosedEyes() {
        val points = MutableList(388) { Point2dFloat.getDefaultInstance() }
        fun point(index: Int, x: Float, y: Float) {
            points[index] = Point2dFloat.newBuilder().setX(x).setY(y).build()
        }
        for (indices in listOf(listOf(160, 144, 158, 153, 33, 133), listOf(387, 373, 385, 380, 263, 362))) {
            point(indices[0], 3f, 1f)
            point(indices[1], 3f, -1f)
            point(indices[2], 7f, 1f)
            point(indices[3], 7f, -1f)
            point(indices[4], 0f, 0f)
            point(indices[5], 10f, 0f)
        }
        assertEquals(0.2f, eyeAspectRatio(points)!!, 0.0001f)
        for (index in listOf(160, 144, 158, 153, 387, 373, 385, 380)) point(index, 5f, 0f)
        assertEquals(0f, eyeAspectRatio(points)!!, 0.0001f)
        assertNull(eyeAspectRatio(points.take(20)))
    }
}
