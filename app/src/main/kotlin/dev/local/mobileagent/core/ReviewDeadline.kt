package dev.local.mobileagent.core

const val TIME_LIMIT_MS = 60_000L

// One absolute, non-renewable window. A failed reading is terminal even
// if a subsequent clock value looks plausible again.
internal class ReviewDeadline private constructor(
    private val now: () -> Long, private val start: Long, private val limit: Long
) {
    private var last = start
    private var valid = true

    fun live(): Boolean {
        if (!valid) return false
        val time = read(now)
        valid = time >= last && time - start < limit
        last = time
        return valid
    }

    companion object {
        private fun read(now: () -> Long) = try { now() } catch (_: Exception) { -1L }

        fun open(now: () -> Long) = open(TIME_LIMIT_MS, now)

        fun open(limit: Long, now: () -> Long): ReviewDeadline? {
            if (limit <= 0) return null
            val start = read(now)
            return if (start < 0) null else ReviewDeadline(now, start, limit)
        }
    }
}
