package com.dmteam.waselagent.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OrbStatus {
    IDLE,
    LISTENING,
    THINKING,
    ACTING,
    NEEDS_CONFIRMATION,
    ERROR
}

enum class AgentMode(val label: String) {
    WASEL_BACKEND("WASEL Backend"),
    DIRECT_KEY("Gemini Key مباشر"),
    LOCAL_ONLY("سريع أوفلاين")
}

data class RippleEvent(val x: Float, val y: Float)

data class PendingConfirmation(
    val title: String,
    val detail: String,
    val onApprove: () -> String,
    val onCancel: () -> Unit = {}
)

data class LogEntry(
    val time: String,
    val tag: String,
    val message: String
)

object AgentState {
    private val _status = MutableStateFlow(OrbStatus.IDLE)
    val status: StateFlow<OrbStatus> = _status.asStateFlow()

    private val _mode = MutableStateFlow(AgentMode.WASEL_BACKEND)
    val mode: StateFlow<AgentMode> = _mode.asStateFlow()

    private val _visionEnabled = MutableStateFlow(true)
    val visionEnabled: StateFlow<Boolean> = _visionEnabled.asStateFlow()

    private val _lastTranscript = MutableStateFlow("جاهز يا رودري — v2.0 شغال بأقصى سرعة")
    val lastTranscript: StateFlow<String> = _lastTranscript.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(false)
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _notificationEnabled = MutableStateFlow(false)
    val notificationEnabled: StateFlow<Boolean> = _notificationEnabled.asStateFlow()

    private val _overlayRunning = MutableStateFlow(false)
    val overlayRunning: StateFlow<Boolean> = _overlayRunning.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _rippleEvents = MutableSharedFlow<RippleEvent>(extraBufferCapacity = 8)
    val rippleEvents: SharedFlow<RippleEvent> = _rippleEvents.asSharedFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun setStatus(s: OrbStatus) { _status.value = s }
    fun setMode(m: AgentMode) { _mode.value = m }
    fun setVisionEnabled(enabled: Boolean) { _visionEnabled.value = enabled }
    fun setTranscript(text: String) { _lastTranscript.value = text }
    fun setAccessibility(enabled: Boolean) { _accessibilityEnabled.value = enabled }
    fun setNotification(enabled: Boolean) { _notificationEnabled.value = enabled }
    fun setOverlayRunning(running: Boolean) { _overlayRunning.value = running }

    fun emitRipple(x: Float, y: Float) {
        _rippleEvents.tryEmit(RippleEvent(x, y))
    }

    fun requestConfirmation(confirmation: PendingConfirmation) {
        _pendingConfirmation.value = confirmation
        _status.value = OrbStatus.NEEDS_CONFIRMATION
    }

    fun clearConfirmation() {
        _pendingConfirmation.value = null
        if (_status.value == OrbStatus.NEEDS_CONFIRMATION) {
            _status.value = OrbStatus.LISTENING
        }
    }

    fun addLog(tag: String, message: String) {
        val now = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        _logs.value = (listOf(LogEntry(now, tag, message)) + _logs.value).take(50)
    }
}
