package dev.local.packlist

// Setup authority belongs to one pair of controls. Only their click handlers
// may select a grant. A checked widget alone is never evidence of consent.
class GrantWindow(private val now: () -> Long) {
    enum class Grant { CONSENT, APP }
    private val selected = mutableSetOf<Grant>()
    private var opened = 0L
    val active get() = selected.isNotEmpty()

    fun clear() = selected.clear()

    fun live(): Boolean {
        if (!active) return false
        val time = now()
        return time >= opened && time - opened in 0 until TIME_LIMIT_MS
    }

    fun select(grant: Grant): Boolean {
        if (active && !live()) {
            clear()
            return false
        }
        if (!active) opened = now()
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
