package com.bakemate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandControllerTest {
    @Test
    fun parsesFlexiblePageNavigationPhrases() {
        assertEquals(VoiceCommand(VoiceDestination.HOME), parseVoiceCommand(listOf("go to home")))
        assertEquals(VoiceCommand(VoiceDestination.HOME), parseVoiceCommand(listOf("home open home")))
        assertEquals(VoiceCommand(VoiceDestination.HOME), parseVoiceCommand(listOf("home page")))
        assertEquals(VoiceCommand(VoiceDestination.RECIPES), parseVoiceCommand(listOf("show me my recipes")))
        assertEquals(VoiceCommand(VoiceDestination.TIMERS), parseVoiceCommand(listOf("please open timers")))
        assertEquals(VoiceCommand(VoiceDestination.HELP), parseVoiceCommand(listOf("go to the help page")))
        assertEquals(VoiceCommand(VoiceDestination.UNWIND), parseVoiceCommand(listOf("please take a break")))
        assertEquals(VoiceCommand(VoiceDestination.RESUME_BAKING), parseVoiceCommand(listOf("resume baking")))
    }

    @Test
    fun recipeNavigationRequiresAnOpenCommand() {
        assertEquals(
            VoiceCommand(VoiceDestination.RECIPE, recipes.indexOfFirst { it.name == "Banana bread" }),
            parseVoiceCommand(listOf("please open Banana bread"))
        )
        assertNull(parseVoiceCommand(listOf("Banana bread")))
    }

    @Test
    fun ignoresNonNavigationVoiceActions() {
        assertNull(parseVoiceCommand(listOf("start baking")))
        assertNull(parseVoiceCommand(listOf("next step")))
        assertNull(parseVoiceCommand(listOf("read aloud")))
        assertNull(parseVoiceCommand(listOf("start timer")))
    }
}
