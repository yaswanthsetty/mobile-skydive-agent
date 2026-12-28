package dev.local.assistant.core

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.ReviewDeadline

enum class Outcome { STOPPED, UNVERIFIED, VERIFIED_LOCAL }

class Ticket internal constructor(val facts: Facts, val draft: Draft, internal val deadline: ReviewDeadline)

// The adapter must refuse any unsafe, clipped or ambiguous observation.
// Every stage must read the actual controls, including the label on the approval.
interface LocalSurface {
    fun environment(): Environment
    fun matches(ticket: Ticket, stage: Stage): Boolean
    fun render(draft: Draft)
}
enum class Stage { SETUP, REVIEW, RESULT }

// Only the UI thread enters this controller. Adapter calls can synchronously cancel.
class TaskSession(private val surface: LocalSurface, private val now: () -> Long) {
    var current: Ticket? = null
        private set
    var outcome: Outcome? = null
        private set
    private var dispatched = false
    private var busy = false
    val pending get() = current.takeUnless { dispatched }

    fun stop() {
        if (current != null) finish(if (dispatched) Outcome.UNVERIFIED else Outcome.STOPPED)
    }

    private fun finish(result: Outcome) {
        current = null
        dispatched = false
        outcome = result
    }

    private inline fun guarded(block: () -> Unit) {
        if (busy) return stop()
        busy = true
        try {
            block()
        } catch (_: Exception) {
            stop()
        } finally {
            busy = false
        }
    }

    private fun valid(ticket: Ticket, stage: Stage): Boolean {
        fun live() = surface.environment().allowsAgent() &&
            ticket.deadline.live() && current === ticket
        return live() && surface.matches(ticket, stage) && live()
    }

    fun begin(facts: Facts, consent: Boolean, apps: Set<String>) = guarded {
        if (current != null) return@guarded stop()
        outcome = Outcome.STOPPED
        if (!consent || apps != setOf(AGENT_PACKAGE)) return@guarded
        val draft = LocalPlanner.propose(facts) ?: return@guarded
        val ticket = Ticket(facts, draft, ReviewDeadline.open(now) ?: return@guarded)
        current = ticket
        outcome = null
        if (!valid(ticket, Stage.SETUP)) stop()
    }

    fun poll(ticket: Ticket) {
        if (pending !== ticket) return
        guarded { if (!valid(ticket, Stage.REVIEW)) stop() }
    }

    fun approve(ticket: Ticket) {
        if (pending !== ticket) return
        guarded {
            if (!valid(ticket, Stage.REVIEW)) return@guarded stop()
            dispatched = true
            surface.render(ticket.draft)
        }
    }

    // Called only by the activity's next layout callback.
    fun verify(ticket: Ticket) {
        if (current !== ticket || !dispatched) return
        guarded {
            if (valid(ticket, Stage.RESULT)) finish(Outcome.VERIFIED_LOCAL) else stop()
        }
    }
}
