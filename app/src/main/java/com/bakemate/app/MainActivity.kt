package com.bakemate.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model by viewModels<BakeViewModel>()
    private lateinit var sensors: SmartSpectraController
    private lateinit var speech: ReadAloudController
    private lateinit var voiceCommands: VoiceCommandController

    private fun toggleReadAloud() {
        val state = model.state.value
        if (state.screen == Screen.BAKE) {
            speech.toggle("Step ${state.stepIndex + 1}. ${state.step.title}. ${state.step.instruction}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TimerAlarmReceiver.createChannel(this)
        speech = ReadAloudController(this)
        voiceCommands = VoiceCommandController(this) { command ->
            when (command.destination) {
                VoiceDestination.HOME -> { model.home(); true }
                VoiceDestination.RECIPES -> { model.recipes(); true }
                VoiceDestination.TIMERS -> { model.openTimers(false); true }
                VoiceDestination.HELP -> { model.help(); true }
                VoiceDestination.UNWIND -> { model.standaloneUnwind(); true }
                VoiceDestination.RECIPE -> command.recipeIndex?.let {
                    model.openRecipe(it)
                    true
                } ?: false
                VoiceDestination.RESUME_BAKING -> {
                    if (model.state.value.sessionPhase == null) false
                    else {
                        val sensor = sensors.state.value
                        model.resumeSession(sensor.calibrated && sensor.tiltReady && !sensor.failed)
                        true
                    }
                }
            }
        }
        sensors = SmartSpectraController(this) { command ->
            when (command) {
                "next" -> model.next()
                "previous" -> model.previous()
                "timer" -> model.toggleCurrentStepTimer()
                "read" -> toggleReadAloud()
                "toggleBakeUnwind" -> model.toggleBakeUnwind()
                "voice" -> voiceCommands.toggleWindow()
            }
        }
        lifecycleScope.launch {
            model.state.map { Triple(it.screen, it.recipeIndex, it.stepIndex) }
                .distinctUntilChanged().collect {
                    speech.stop()
                }
        }
        lifecycleScope.launch {
            model.timerAlarmCommands.collect { command ->
                when (command) {
                    is TimerAlarmCommand.Schedule -> TimerAlarmReceiver.schedule(
                        this@MainActivity, command.id, command.label, command.endsAtEpochMs)
                    is TimerAlarmCommand.Cancel -> TimerAlarmReceiver.cancel(this@MainActivity, command.id)
                }
            }
        }
        lifecycleScope.launch {
            model.state.map { it.timers }.distinctUntilChanged().collect { timers ->
                val now = System.currentTimeMillis()
                timers.filter { !it.completed && (it.endsAtEpochMs ?: Long.MIN_VALUE) > now }.forEach { timer ->
                    TimerAlarmReceiver.schedule(this@MainActivity, timer.id, timer.label, timer.endsAtEpochMs!!)
                }
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            val state by model.state.collectAsState()
            val sensor by sensors.state.collectAsState()
            BackHandler(enabled = state.screen != Screen.HOME) { model.back() }
            BakeMateApp(state, sensor, model, sensors, speech, ::toggleReadAloud, voiceCommands)
        }
    }

    override fun onResume() { super.onResume(); sensors.resume() }
    override fun onPause() {
        speech.stop()
        voiceCommands.stop("Listening stopped.")
        model.pauseBreathing()
        sensors.pause()
        super.onPause()
    }
    override fun onDestroy() { voiceCommands.close(); speech.close(); super.onDestroy() }
}
