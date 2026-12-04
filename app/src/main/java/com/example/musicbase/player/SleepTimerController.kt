package com.example.musicbase.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Timer tidur satu tempat: hitung mundur, publikasi sisa waktu, dan aksi saat habis.
 */
class SleepTimerController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PlayerUiState>,
    private val onExpire: () -> Unit,
) {

    private var job: Job? = null

    fun setMinutes(minutes: Int) {
        cancel()
        if (minutes <= 0) {
            state.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val targetEndMs = System.currentTimeMillis() + minutes * 60_000L
        state.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L) }
        job = scope.launch {
            while (isActive) {
                val remaining = (targetEndMs - System.currentTimeMillis()).coerceAtLeast(0L)
                state.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining <= 0L) {
                    onExpire()
                    state.update { it.copy(sleepTimerRemainingMs = null) }
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}
