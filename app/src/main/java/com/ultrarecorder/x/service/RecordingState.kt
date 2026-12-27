package com.ultrarecorder.x.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RecordStatus {
    IDLE,
    RECORDING
}

data class RecordingUiState(
    val status: RecordStatus = RecordStatus.IDLE,
    val elapsedSeconds: Long = 0L,
    val lastSavedPath: String? = null,
    val lastError: String? = null,
    val floatingServiceRunning: Boolean = false
)

object RecordingStateHolder {
    private val _state = MutableStateFlow(RecordingUiState())
    val state: StateFlow<RecordingUiState> = _state.asStateFlow()

    fun setRecording(recording: Boolean) {
        _state.value = _state.value.copy(
            status = if (recording) RecordStatus.RECORDING else RecordStatus.IDLE,
            elapsedSeconds = if (recording) _state.value.elapsedSeconds else 0L,
            lastError = if (recording) null else _state.value.lastError
        )
    }

    fun updateElapsed(seconds: Long) {
        _state.value = _state.value.copy(elapsedSeconds = seconds)
    }

    fun setLastSaved(path: String) {
        _state.value = _state.value.copy(lastSavedPath = path)
    }

    fun setError(message: String?) {
        _state.value = _state.value.copy(lastError = message)
    }

    fun setFloatingRunning(running: Boolean) {
        _state.value = _state.value.copy(floatingServiceRunning = running)
    }
}
