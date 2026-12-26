package com.bakemate.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

class ReadAloudController(context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var utterance: String? = null
    private var sequence = 0
    var playing by mutableStateOf(false)
        private set
    var status by mutableStateOf("Starting speech")
        private set
    private var ready = false
    private var closed = false

    init {
        engine = TextToSpeech(context.applicationContext) { result ->
            main.post {
                if (!closed) {
                    val tts = engine
                    val language = if (result == TextToSpeech.SUCCESS && tts != null)
                        tts.setLanguage(Locale.getDefault()) else TextToSpeech.ERROR
                    ready = language >= TextToSpeech.LANG_AVAILABLE
                    status = if (ready) "Ready to read" else "Speech unavailable. Check Android text-to-speech settings."
                    if (ready) tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) { finish(id, false) }
                        @Deprecated("Android callback")
                        override fun onError(id: String?) { finish(id, true) }
                    })
                }
            }
        }
    }

    private fun finish(id: String?, failed: Boolean) {
        main.post {
            if (id != null && id == utterance) {
                utterance = null
                playing = false
                status = if (failed) "Could not read this step" else "Ready to read"
            }
        }
    }

    fun toggle(text: String) {
        if (playing) { stop(); return }
        val tts = engine
        if (!ready || tts == null || text.isBlank()) return
        val id = "step_${++sequence}"
        utterance = id
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) {
            playing = true
            status = "Reading this step"
        } else {
            utterance = null
            status = "Could not read this step"
        }
    }

    fun stop() {
        if (playing) engine?.stop()
        utterance = null
        playing = false
        if (ready) status = "Ready to read"
    }

    fun close() {
        closed = true
        stop()
        engine?.shutdown()
        engine = null
    }
}
