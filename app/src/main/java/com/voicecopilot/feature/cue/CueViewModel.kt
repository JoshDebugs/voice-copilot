package com.voicecopilot.feature.cue

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voicecopilot.core.datastore.SettingsRepository
import com.voicecopilot.domain.reasoning.Cue
import com.voicecopilot.reasoning.ReasoningEngine
import com.voicecopilot.service.RecordingService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ButtonMap(val label: String) { SIDE("Side button"), ACTION("Action button") }

/** Local coaching toggles (handoff: local boolean state; persistence is a TODO). */
data class CueSettings(
    val haptics: Boolean = true,
    val whisper: Boolean = true,
    val oneCue: Boolean = true,
)

data class CueUiState(
    val screen: CueScreen = CueScreen.ONBOARDING,
    val cue: Cue? = null,
    val cueVisible: Boolean = true,
    val sessionSecs: Int = 0,
    val cues: List<Cue> = emptyList(),
    val mapTo: ButtonMap = ButtonMap.SIDE,
    val recapMeta: String = "",
    val settings: CueSettings = CueSettings(),
) {
    val timer: String get() = "${sessionSecs / 60}:${(sessionSecs % 60).toString().padStart(2, '0')}"
}

/**
 * Drives the Cue state machine and the live session. The live cue stream is sourced
 * behind one switch:
 *  - [USE_SCRIPTED_DEMO] = true → the prototype's scripted [DEMO_CUES] with the exact
 *    `_showCue` timing (no mic needed; matches the handoff prototype).
 *  - false → the REAL pipeline: starts [RecordingService] (audio → STT → reasoning) and
 *    renders live [ReasoningEngine] cues. Flip this one line to go live.
 *
 * Stubbed for production (clear TODOs): hardware-button binding, earbud whisper TTS,
 * and history persistence.
 */
@HiltViewModel
class CueViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val reasoningEngine: ReasoningEngine,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(CueUiState())
    val ui = _ui.asStateFlow()

    private var timerJob: Job? = null
    private var cueJob: Job? = null
    private var revealJob: Job? = null

    init {
        viewModelScope.launch {
            if (settings.onboarded.first()) _ui.update { it.copy(screen = CueScreen.IDLE) }
        }
    }

    fun go(screen: CueScreen) = _ui.update { it.copy(screen = screen) }

    fun setMapTo(map: ButtonMap) = _ui.update { it.copy(mapTo = map) }

    fun completeOnboarding() {
        viewModelScope.launch { settings.setOnboarded(true) }
        _ui.update { it.copy(screen = CueScreen.IDLE) }
    }

    fun toggleHaptics() = _ui.update { it.copy(settings = it.settings.copy(haptics = !it.settings.haptics)) }
    fun toggleWhisper() = _ui.update { it.copy(settings = it.settings.copy(whisper = !it.settings.whisper)) }
    fun toggleOneCue() = _ui.update { it.copy(settings = it.settings.copy(oneCue = !it.settings.oneCue)) }

    // --- AI provider (OpenRouter) key entry ---
    val openRouterKey: StateFlow<String> =
        settings.openRouterApiKey.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    val openRouterModel: StateFlow<String> =
        settings.openRouterModel.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun saveOpenRouter(key: String, model: String) {
        viewModelScope.launch {
            settings.setOpenRouterApiKey(key)
            settings.setOpenRouterModel(model)
        }
    }

    /** Idle → Live. In production this is triggered by the hardware button (TODO binding). */
    fun startSession() {
        clearTimers()
        _ui.update { it.copy(screen = CueScreen.LIVE, sessionSecs = 0, cue = null, cueVisible = true, cues = emptyList()) }

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _ui.update { it.copy(sessionSecs = it.sessionSecs + 1) }
            }
        }

        cueJob = if (USE_SCRIPTED_DEMO) {
            viewModelScope.launch {
                delay(600)
                DEMO_CUES.forEach { cue ->
                    showCue(cue)
                    delay(CUE_DWELL_MS)
                } // the last cue stays on screen
            }
        } else {
            // Real pipeline: RecordingService starts audio → STT → reasoning; we render
            // live ReasoningEngine cues as they arrive. (TODO: hardware button + whisper TTS.)
            // Skip the previous session's cue so it can't flash before the engine resets.
            val stale = reasoningEngine.state.value.cue
            RecordingService.start(appContext)
            viewModelScope.launch {
                reasoningEngine.state
                    .map { it.cue }
                    .distinctUntilChanged()
                    .filterNotNull()
                    .filter { it != stale }
                    .collect { showCue(it) }
            }
        }
    }

    /** Cross-fade a new cue in: show hidden, then reveal ~60ms later (opacity+translateY). */
    private fun showCue(cue: Cue) {
        revealJob?.cancel()
        _ui.update {
            it.copy(
                cue = cue,
                cueVisible = false,
                cues = if (it.cues.lastOrNull() == cue) it.cues else it.cues + cue,
            )
        }
        revealJob = viewModelScope.launch {
            delay(60)
            _ui.update { it.copy(cueVisible = true) }
        }
    }

    /** Live → Recap. Elapsed time + cues given are preserved for the recap. */
    fun stopSession() {
        clearTimers()
        if (!USE_SCRIPTED_DEMO) RecordingService.stop(appContext)
        _ui.update {
            it.copy(
                screen = CueScreen.RECAP,
                recapMeta = "Check-in with Dana · ${it.timer} · ${it.cues.size} cues",
            )
        }
    }

    fun finishRecap() = _ui.update { it.copy(screen = CueScreen.IDLE) }

    /** History row tap → open that session's recap (real persistence is a TODO). */
    fun openHistory(item: HistoryItem) = _ui.update {
        it.copy(screen = CueScreen.RECAP, cues = DEMO_CUES, recapMeta = "${item.title} · ${item.meta}")
    }

    private fun clearTimers() {
        timerJob?.cancel(); timerJob = null
        cueJob?.cancel(); cueJob = null
        revealJob?.cancel(); revealJob = null
    }

    override fun onCleared() {
        clearTimers()
    }

    private companion object {
        // false = drive the Live screen from the real ReasoningEngine pipeline (audio →
        // STT → reasoning). true = the scripted DEMO_CUES (no mic; matches the prototype).
        const val USE_SCRIPTED_DEMO = false
        const val CUE_DWELL_MS = 3760L // 60ms reveal + 3700ms hold, per the handoff
    }
}
