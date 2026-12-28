package dev.local.packlist

const val DEMO_PACKAGE = AGENT_PACKAGE
const val TIME_LIMIT_MS = 60_000L

enum class Item(val label: String) { WATER("Water"), MAP("Map"), TORCH("Torch") }
enum class Goal { PACK, CLEAR, GUIDE }

data class Row(val item: Item, val checked: Boolean)
data class Environment(
    val owner: String,
    val foreground: Boolean,
    val unlocked: Boolean,
    val protectedWindow: Boolean,
    val safePanel: Boolean
) {
    fun allowsAgent() = owner == AGENT_PACKAGE && foreground && unlocked && !protectedWindow && safePanel
}

// All calls, including user cancellation, are serialized on the UI thread.
// No general text, coordinates, intents or arbitrary actions cross this boundary.
interface Panel {
    fun environment(): Environment
    fun read(): List<Row>
    fun click(item: Item): Boolean
}

sealed interface Status {
    data class Done(val message: String) : Status
    // Object identity is a single-use ticket, including between identical runs.
    class Pending(val item: Item, val goal: Goal) : Status
}

class Session(private val panel: Panel, private val now: () -> Long) {
    var status: Status = Status.Done("Ready")
        private set

    private var deadline: ReviewDeadline? = null
    private var expected = emptyList<Row>()
    private var busy = false

    fun start(goal: Goal, consent: Boolean, approvedApps: Set<String>) {
        if (busy || status is Status.Pending || !consent || approvedApps != setOf(DEMO_PACKAGE)) {
            stop("Stopped. Consent and the Dayplan grant are both required.")
            return
        }
        guarded {
            val before = status
            val window = checkNotNull(ReviewDeadline.open(now))
            check(status === before)
            deadline = window
            expected = inspect()
            plan(goal)
        }
    }

    fun stop(message: String = "Stopped. You have control.") {
        status = Status.Done(message)
        deadline = null
        expected = emptyList()
    }

    fun tick(ticket: Status.Pending) {
        if (busy || status !== ticket) return
        val live = deadline?.live() == true
        if (status !== ticket) return
        if (!live) return stop("Session expired.")
        when (ticket.goal) {
            Goal.PACK -> execute(ticket)
            Goal.CLEAR, Goal.GUIDE -> guarded { check(inspect() == expected) }
        }
    }

    // Event-driven read-back. The guide has no dispatch path. A timer can detect
    // an unexpected edit, but only an explicit matching user event advances it.
    fun observeManualCheck(ticket: Status.Pending, item: Item) {
        if (status !== ticket || ticket.goal != Goal.GUIDE) return
        guarded {
            check(item == ticket.item)
            val updated = inspect()
            check(updated == expected.map { if (it.item == item) it.copy(checked = true) else it })
            requireSafe()
            check(status === ticket)
            expected = updated
            plan(Goal.GUIDE)
        }
    }

    fun approveClear(ticket: Status.Pending) {
        if (status === ticket && ticket.goal == Goal.CLEAR) execute(ticket)
    }

    private fun plan(goal: Goal) {
        val next = expected.firstOrNull { it.checked != (goal != Goal.CLEAR) }
        if (next == null) stop("Verified. " + if (goal != Goal.CLEAR) "All packed." else "All clear.")
        else status = Status.Pending(next.item, goal)
    }

    private fun requireSafe() {
        val window = checkNotNull(deadline)
        check(window.live() && deadline === window && panel.environment().allowsAgent() &&
            deadline === window && window.live() && deadline === window)
    }

    private fun inspect(): List<Row> {
        requireSafe()
        val rows = panel.read().toList()
        // Stop clears the deadline synchronously. Do not publish an observation
        // after cancellation, a surface change or expiry inside the adapter.
        requireSafe()
        check(rows.map { it.item } == Item.entries)
        return rows
    }

    private fun execute(ticket: Status.Pending) = guarded {
        // Never retry a failed or uncertain click.
        check(inspect() == expected && status === ticket)
        val after = expected.map {
            if (it.item == ticket.item) it.copy(checked = !it.checked) else it
        }
        requireSafe()
        check(status === ticket && panel.click(ticket.item))
        check(status === ticket && inspect() == after && status === ticket)
        expected = after
        plan(ticket.goal)
    }

    private inline fun guarded(block: () -> Unit) {
        // Adapter callbacks can be synchronous, including during preflight.
        // Ignore nested work while leaving stop() available at every stage.
        if (busy) return
        busy = true
        try {
            block()
        } catch (_: Exception) {
            stop("Stopped. Unsafe or unexpected state. Check the list.")
        } finally {
            busy = false
        }
    }
}
