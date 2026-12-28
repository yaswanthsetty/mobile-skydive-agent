package dev.local.assistant.core

// A keypad keeps values in this activity. No keyboard, free-form text or saved state.
class ComparisonEntry : KeypadEntry {
    override val prompt = "Whole grams and USD · 5 min total"
    private val fields = IntArray(4)
    private var cursor = 0
    private val names = listOf("Laptop A weight (g)", "Laptop A price (USD)",
        "Laptop B weight (g)", "Laptop B price (USD)")
    override val active get() = names[cursor]
    override val summary: String get() {
        fun value(i: Int) = when (val n = fields[i]) {
            -1 -> "Invalid"
            0 -> "—"
            else -> n.toString()
        }
        return "A · ${value(0)} g · USD ${value(1)}\nB · ${value(2)} g · USD ${value(3)}"
    }

    override fun clear() {
        fields.fill(0)
        cursor = 0
    }

    override fun digit(number: Int): Boolean {
        val limit = if (cursor % 2 == 0) 50000 else 100000
        if (number !in 0..9 || fields[cursor] < 0) return false
        val next = fields[cursor] * 10 + number
        if (next !in 1..limit) {
            // Never silently use a truncated number after an invalid keystroke.
            fields[cursor] = -1
            return false
        }
        fields[cursor] = next
        return true
    }

    override fun erase() { fields[cursor] /= 10 }

    override fun next(): Boolean {
        if (fields[cursor] <= 0) return false
        cursor = (cursor + 1) % fields.size
        return true
    }

    fun comparison(priority: Priority): Facts.Compare? {
        if (fields.any { it <= 0 }) return null
        return Facts.Compare(Offer(Product.A, fields[0], fields[1]),
            Offer(Product.B, fields[2], fields[3]), priority).takeIf { LocalPlanner.propose(it) != null }
    }
}
