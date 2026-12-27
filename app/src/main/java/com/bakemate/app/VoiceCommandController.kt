package com.bakemate.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.util.Locale

enum class VoiceDestination(val spokenLabel: String) {
    HOME("home"), RECIPES("recipes"), TIMERS("timers"), HELP("help"), UNWIND("unwind"),
    RESUME_BAKING("resume baking"), RECIPE("recipe")
}

data class VoiceCommand(val destination: VoiceDestination, val recipeIndex: Int? = null)

private fun normalizedSpeech(text: String): String = text.lowercase(Locale.ROOT)
    .replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")

private fun String.hasPhrase(vararg phrases: String): Boolean {
    val padded = " $this "
    return phrases.any { " ${normalizedSpeech(it)} " in padded }
}

private fun String.hasOpenRecipe(recipeName: String): Boolean {
    val words = split(" ")
    val openIndex = words.indexOf("open")
    return openIndex >= 0 && words.drop(openIndex + 1).joinToString(" ").hasPhrase(recipeName)
}

fun parseVoiceCommand(phrases: List<String>): VoiceCommand? {
    for (raw in phrases) {
        val text = normalizedSpeech(raw)
        if (text.isBlank()) continue

        val recipeIndex = recipes.indexOfFirst { text.hasOpenRecipe(it.name) }
        if (recipeIndex >= 0) return VoiceCommand(VoiceDestination.RECIPE, recipeIndex)

        when {
            text.hasPhrase("resume baking", "continue baking", "back to baking", "resume bake mode") ->
                return VoiceCommand(VoiceDestination.RESUME_BAKING)
            text.hasPhrase("unwind", "take a break", "breathing break", "open unwind") ->
                return VoiceCommand(VoiceDestination.UNWIND)
            text.hasPhrase("my recipes", "recipes", "recipe list", "browse recipes", "open recipe library") ->
                return VoiceCommand(VoiceDestination.RECIPES)
            text.hasPhrase("timers", "open timer", "timer page", "timer screen", "show timer") ->
                return VoiceCommand(VoiceDestination.TIMERS)
            text.hasPhrase("help", "help page", "open help") ->
                return VoiceCommand(VoiceDestination.HELP)
            text.hasPhrase("home", "home page", "homepage", "main page", "start page") ->
                return VoiceCommand(VoiceDestination.HOME)
        }
    }
    return null
}

class VoiceCommandController(
    private val context: Context,
    private val onCommand: (VoiceCommand) -> Boolean
) {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var deadline = 0L
    private var active = false
    private var segmentRunning = false
    private var commandHandledInSegment = false
    private val timeout = Runnable { endWindow("The 15-second listening window ended.") }
    var status by mutableStateOf("Double blink to start listening.")
        private set
    var listening by mutableStateOf(false)
        private set

    fun beginWindow() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED) {
            status = "Microphone permission is needed for voice commands."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            status = "Speech recognition is unavailable on this device."
            return
        }
        try {
            val service = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
            }.also { recognizer = it }
            active = true
            listening = true
            deadline = SystemClock.elapsedRealtime() + WINDOW_MS
            status = "Listening for page commands…"
            main.removeCallbacks(timeout)
            main.postDelayed(timeout, WINDOW_MS)
            startSegment(service)
        } catch (_: Exception) {
            endWindow("Could not start speech recognition.")
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: android.os.Bundle?) {
            status = "Listening for page commands…"
        }
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onError(error: Int) {
            segmentRunning = false
            if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) restartIfNeeded()
            else if (active) endWindow("Speech recognition stopped. Double blink to try again.")
        }
        override fun onResults(results: android.os.Bundle?) {
            segmentRunning = false
            val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val command = parseVoiceCommand(phrases)
            if (command != null && active && !commandHandledInSegment) dispatch(command)
            restartIfNeeded()
        }
        override fun onPartialResults(partialResults: android.os.Bundle?) {
            val phrases = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val command = parseVoiceCommand(phrases)
            if (command != null && active && !commandHandledInSegment) dispatch(command)
        }
        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
    }

    private fun startSegment(service: SpeechRecognizer) {
        if (!active || segmentRunning || SystemClock.elapsedRealtime() >= deadline) return
        segmentRunning = true
        commandHandledInSegment = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
        }
        try {
            service.startListening(intent)
        } catch (_: Exception) {
            segmentRunning = false
            endWindow("Could not start speech recognition.")
        }
    }

    private fun dispatch(command: VoiceCommand) {
        commandHandledInSegment = true
        status = if (onCommand(command)) {
            "Opening ${command.destination.spokenLabel}. Still listening…"
        } else {
            when (command.destination) {
                VoiceDestination.RESUME_BAKING -> "No active baking session to resume. Still listening…"
                else -> "Could not open ${command.destination.spokenLabel}. Still listening…"
            }
        }
    }

    private fun restartIfNeeded() {
        if (!active) return
        if (SystemClock.elapsedRealtime() >= deadline) endWindow("The 15-second listening window ended.")
        else main.postDelayed({ recognizer?.let(::startSegment) }, 120)
    }

    fun stop(message: String = "Voice command stopped.") {
        endWindow(message)
    }

    fun toggleWindow() {
        if (listening) stop("Voice listening stopped.")
        else beginWindow()
    }

    fun permissionDenied() {
        endWindow("Microphone permission was declined. Voice commands are off.")
    }

    private fun endWindow(message: String) {
        if (active) recognizer?.cancel()
        active = false
        segmentRunning = false
        listening = false
        main.removeCallbacks(timeout)
        status = message
    }

    fun close() {
        endWindow("Voice commands closed.")
        recognizer?.destroy()
        recognizer = null
    }

    companion object { private const val WINDOW_MS = 15_000L }
}
