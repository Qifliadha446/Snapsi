package com.snapsi.booth.core.pin

/**
 * Wrong-PIN handling (F28 + D21): warn from the 4th wrong attempt; after 5 wrong attempts block 30 s,
 * each further block doubles, capped at 5 minutes. A correct PIN resets everything.
 */
object PinAttemptPolicy {
    const val WARN_FROM = 4
    const val BLOCK_AFTER = 5
    const val FIRST_BLOCK_MS = 30_000L
    const val MAX_BLOCK_MS = 5 * 60_000L

    data class State(val failures: Int = 0, val blocks: Int = 0, val blockedUntil: Long = 0L)

    fun isBlocked(state: State, now: Long): Boolean = now < state.blockedUntil

    fun remainingBlockMs(state: State, now: Long): Long = (state.blockedUntil - now).coerceAtLeast(0)

    fun shouldWarn(state: State): Boolean = state.failures >= WARN_FROM

    fun onFailure(state: State, now: Long): State {
        val failures = state.failures + 1
        if (failures < BLOCK_AFTER) return state.copy(failures = failures)
        return State(failures = 0, blocks = state.blocks + 1, blockedUntil = now + blockDuration(state.blocks))
    }

    fun onSuccess(): State = State()

    fun blockDuration(previousBlocks: Int): Long {
        var d = FIRST_BLOCK_MS
        repeat(previousBlocks) { d = (d * 2).coerceAtMost(MAX_BLOCK_MS) }
        return d
    }
}
