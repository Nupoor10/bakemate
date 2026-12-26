package com.bakemate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathingSignalTest {
    @Test fun waitsForStableRateAndClearsStaleSignal() {
        val tracker = BreathingSignalTracker()
        val samples = listOf(TraceSample(1000, 0.2f, false), TraceSample(2000, 0.4f, false))
        assertEquals(BreathingQuality.COLLECTING, tracker.accept(samples, emptyList(), 100).quality)
        val ready = tracker.accept(
            listOf(TraceSample(3000, 0.5f, true), TraceSample(4000, 0.7f, true)),
            listOf(RateSample(4000, 14f, true)), 200
        )
        assertEquals(BreathingQuality.READY, ready.quality)
        assertEquals(14, ready.rate)
        assertEquals(2, ready.trace.size)
        val lost = tracker.snapshot(4301)
        assertEquals(BreathingQuality.LOST, lost.quality)
        assertNull(lost.rate)
        assertTrue(lost.trace.isEmpty())
    }

    @Test fun unstableRateAndDuplicateSamplesDoNotProduceReadings() {
        val tracker = BreathingSignalTracker()
        val samples = listOf(TraceSample(1000, 1f, true), TraceSample(2000, 2f, true))
        val reading = tracker.accept(samples + samples, listOf(RateSample(2000, 12f, false)), 100)
        assertEquals(BreathingQuality.COLLECTING, reading.quality)
        assertNull(reading.rate)
    }

    @Test fun guideFollowsFourSecondInhaleAndSixSecondExhale() {
        assertTrue(breathingGuide(2000).inhaling)
        assertEquals(0.5f, breathingGuide(2000).expansion, 0.001f)
        assertFalse(breathingGuide(4000).inhaling)
        assertEquals(1f, breathingGuide(4000).expansion, 0.001f)
        assertEquals(0.5f, breathingGuide(7000).expansion, 0.001f)
        assertTrue(breathingGuide(10000).inhaling)
    }
}
