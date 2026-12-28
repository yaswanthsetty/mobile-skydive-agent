package dev.local.mobileagent.core

import dev.local.mobileagent.actions.Action
import dev.local.mobileagent.perception.*

class RunIdentity internal constructor()
class ActionProposal internal constructor(val action: Action, val source: ScreenSnapshot) {
    val disclosure = when (action) {
        is Action.CreateDraft -> action.block.disclosure
        Action.Click(NodeId.HIGHLIGHT) -> "Turn on Highlight · Local test panel\n$OWNER"
        else -> error("Unsupported operation")
    }
}
class Ticket internal constructor(val run: RunIdentity, val proposal: ActionProposal)
internal class ApprovalGate {
    var pending: Ticket? = null
        private set
    fun issue(run: RunIdentity, proposal: ActionProposal): Ticket {
        check(pending == null)
        return Ticket(run, proposal).also { pending = it }
    }
    fun consume(ticket: Ticket): Boolean {
        if (pending !== ticket) return false
        clear()
        return true
    }
    fun clear() { pending = null }
}
enum class ActionResult { VERIFIED_LOCAL, EXTERNAL_DISPATCHED, EXTERNAL_RESULT_UNVERIFIED, STOPPED, UNVERIFIED }

internal class AgentSession(val setup: ReviewDeadline) {
    val id = RunIdentity()
    var consent = false
    var granted = false
    var review: ReviewDeadline? = null
    var dispatched: Ticket? = null
    var lastObservation: ScreenSnapshot? = null
}
