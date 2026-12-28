package dev.local.assistant.core

import dev.local.packlist.ReviewDeadline

// An absolute retention bound, independent of both setup and approval.
// A late callback from a prior entry is inert.
class EntryLifetime(private val now: () -> Long) {
    private var period: ReviewDeadline? = null

    fun clear() { period = null }

    fun live(): Boolean {
        val active = period ?: return false
        if (active.live()) return period === active
        if (period === active) clear()
        return false
    }

    fun onInput(schedule: (Runnable, Long) -> Boolean, expire: () -> Unit): Boolean {
        if (period != null) return live()
        val active = ReviewDeadline.open(LIMIT_MS, now) ?: return false
        period = active
        val callback = Runnable {
            if (period === active) {
                clear()
                expire()
            }
        }
        val scheduled = try { schedule(callback, LIMIT_MS) } catch (_: Exception) { false }
        if (!scheduled) {
            if (period === active) clear()
            return false
        }
        return period === active
    }

    companion object {
        const val LIMIT_MS = 5 * 60_000L
    }
}
