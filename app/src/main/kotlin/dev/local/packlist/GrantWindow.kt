package dev.local.packlist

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

// Setup authority belongs to one pair of controls. Only their click handlers
// may select a grant. A checked widget alone is never evidence of consent.
class GrantWindow(private val now: () -> Long) {
    enum class Grant { CONSENT, APP }
    private val selected = mutableSetOf<Grant>()
    private var deadline: ReviewDeadline? = null
    val active get() = selected.isNotEmpty()

    fun clear() {
        selected.clear()
        deadline = null
    }

    fun live(): Boolean {
        if (!active) return false
        if (deadline?.live() == true) return true
        clear()
        return false
    }

    fun select(grant: Grant): Boolean {
        if (active && !live()) return false
        if (!active) deadline = ReviewDeadline.open(now) ?: return false
        selected.add(grant)
        return true
    }

    fun uncheck(grant: Grant) { selected.remove(grant) }

    fun consume(): Boolean {
        val accepted = selected.size == Grant.entries.size && live()
        clear()
        return accepted
    }
}
