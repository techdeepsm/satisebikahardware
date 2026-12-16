package com.satisebika.hardware.core.common

import java.time.Instant

/** Wraps "now" so time-based logic (open/closed, notice windows) is testable. */
fun interface AppClock {
    fun now(): Instant

    companion object {
        val System = AppClock { Instant.now() }
    }
}
