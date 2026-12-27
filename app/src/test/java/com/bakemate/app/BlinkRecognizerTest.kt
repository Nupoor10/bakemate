package com.bakemate.app

import org.junit.Assert.assertEquals
import org.junit.Test

class BlinkRecognizerTest {
    @Test fun doubleBlinkReadsOnce() {
        val commands = mutableListOf<String>()
        val recognizer = BlinkRecognizer(command = { commands.add(it) })
        recognizer.sample(true, 1000)
        recognizer.sample(false, 1150)
        recognizer.sample(true, 1400)
        recognizer.sample(false, 1550)
        recognizer.sample(true, 1700)
        recognizer.sample(false, 1850)
        assertEquals(listOf("read"), commands)
    }

    @Test fun sustainedBlinkTogglesTimer() {
        val commands = mutableListOf<String>()
        val recognizer = BlinkRecognizer(command = { commands.add(it) })
        recognizer.sample(true, 1000)
        recognizer.sample(false, 2100)
        assertEquals(listOf("timer"), commands)
    }

    @Test fun isolatedBlinkAndResetDoNotTrigger() {
        val commands = mutableListOf<String>()
        val recognizer = BlinkRecognizer(command = { commands.add(it) })
        recognizer.sample(true, 1000)
        recognizer.sample(false, 1150)
        recognizer.reset()
        recognizer.sample(true, 1400)
        recognizer.sample(false, 1550)
        assertEquals(emptyList<String>(), commands)
    }

    @Test fun shortDetectedPulsesAreIgnored() {
        val commands = mutableListOf<String>()
        val recognizer = BlinkRecognizer(command = { commands.add(it) })
        recognizer.sample(true, 1000)
        recognizer.sample(false, 1033)
        recognizer.sample(true, 1250)
        recognizer.sample(false, 1283)
        assertEquals(emptyList<String>(), commands)
    }

    @Test fun deliberateDoubleBlinkStillReads() {
        val commands = mutableListOf<String>()
        val recognizer = BlinkRecognizer(command = { commands.add(it) })
        recognizer.sample(true, 1000)
        recognizer.sample(false, 1100)
        recognizer.sample(true, 1300)
        recognizer.sample(false, 1400)
        assertEquals(listOf("read"), commands)
    }
}
