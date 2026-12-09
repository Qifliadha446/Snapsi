package com.snapsi.booth.data.repo

import com.snapsi.booth.core.pin.PinAttemptPolicy
import com.snapsi.booth.core.pin.PinHasher
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.settings.DeviceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PIN set/verify, lock state and wrong-attempt handling (F28, D20–D24). */
class LockManager(private val settings: DeviceSettings) {

    sealed interface Result {
        data object Ok : Result
        data class Wrong(val warn: Boolean) : Result
        data class Blocked(val remainingMs: Long) : Result
        data object NoPin : Result
    }

    /** Quick-confirm window for payment "Paid" (F42): until this time the PIN isn't asked again. */
    @Volatile var quickConfirmUntil: Long = 0L

    /** Sets a new PIN and returns the one-time recovery code to show to staff. */
    suspend fun setPin(pin: String): String = withContext(Dispatchers.Default) {
        require(PinHasher.isValidPin(pin))
        val code = PinHasher.newRecoveryCode()
        settings.setPin(PinHasher.hash(pin).encode(), PinHasher.hash(code).encode())
        AppLog.i("Lock", "PIN set")
        code
    }

    suspend fun verify(pin: String, now: Long = System.currentTimeMillis()): Result {
        val s = settings.current()
        val stored = PinHasher.Hashed.decode(s.pinHash) ?: return Result.NoPin
        if (PinAttemptPolicy.isBlocked(s.pinAttempts, now)) {
            return Result.Blocked(PinAttemptPolicy.remainingBlockMs(s.pinAttempts, now))
        }
        val ok = withContext(Dispatchers.Default) { PinHasher.verify(pin, stored) }
        return if (ok) {
            settings.setPinAttempts(PinAttemptPolicy.onSuccess())
            Result.Ok
        } else {
            val next = PinAttemptPolicy.onFailure(s.pinAttempts, now)
            settings.setPinAttempts(next)
            AppLog.w("Lock", "Wrong PIN (failures=${next.failures}, blocks=${next.blocks})")
            if (PinAttemptPolicy.isBlocked(next, now)) Result.Blocked(PinAttemptPolicy.remainingBlockMs(next, now))
            else Result.Wrong(PinAttemptPolicy.shouldWarn(next))
        }
    }

    suspend fun verifyRecovery(code: String, now: Long = System.currentTimeMillis()): Result {
        val s = settings.current()
        val stored = PinHasher.Hashed.decode(s.recoveryHash) ?: return Result.NoPin
        if (PinAttemptPolicy.isBlocked(s.pinAttempts, now)) {
            return Result.Blocked(PinAttemptPolicy.remainingBlockMs(s.pinAttempts, now))
        }
        val ok = withContext(Dispatchers.Default) { PinHasher.verify(PinHasher.normaliseRecoveryCode(code), stored) }
        return if (ok) {
            settings.setPinAttempts(PinAttemptPolicy.onSuccess())
            AppLog.i("Lock", "Recovery code used")
            Result.Ok
        } else {
            val next = PinAttemptPolicy.onFailure(s.pinAttempts, now)
            settings.setPinAttempts(next)
            if (PinAttemptPolicy.isBlocked(next, now)) Result.Blocked(PinAttemptPolicy.remainingBlockMs(next, now))
            else Result.Wrong(PinAttemptPolicy.shouldWarn(next))
        }
    }

    suspend fun lock() = settings.setLocked(true)
    suspend fun unlock() = settings.setLocked(false)
}
