package dev.redfox.alarmzy.presentation.timer

sealed interface TimerIntent {
    data class SetDuration(val durationMs: Long) : TimerIntent
    /** Starts a timer of [durationMs], the duration on the wheels at the moment of the tap. */
    data class Start(val durationMs: Long) : TimerIntent
    data object Pause : TimerIntent
    data object Resume : TimerIntent
    /** "+1 min" on a finished timer. */
    data object AddMinute : TimerIntent
    /** Cancels a running/paused timer, or stops a ringing one. */
    data object Cancel : TimerIntent
}
