package dev.local.assistant.core

// An absolute retention bound, independent of both setup and approval.
// A late callback from a prior entry is inert.
class ComparisonLifetime(private val now: () -> Long) {
    private class Period(val start: Long) {
        var last = start
    }
    private var period: Period? = null

    fun clear() { period = null }

    fun live(): Boolean {
        val active = period ?: return false
        val time = now()
        if (time < active.last || time - active.start >= LIMIT_MS) {
            clear()
            return false
        }
        active.last = time
        return true
    }

    fun onInput(schedule: (Runnable, Long) -> Boolean, expire: () -> Unit): Boolean {
        if (period != null) return live()
        val start = now()
        if (start < 0) return false
        val active = Period(start)
        period = active
        val callback = Runnable {
            if (period === active) {
                clear()
                expire()
            }
        }
        if (!schedule(callback, LIMIT_MS)) {
            clear()
            return false
        }
        return period === active
    }

    companion object {
        const val LIMIT_MS = 5 * 60_000L
    }
}
