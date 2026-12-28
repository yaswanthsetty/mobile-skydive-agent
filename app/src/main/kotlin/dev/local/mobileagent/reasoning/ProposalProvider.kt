package dev.local.mobileagent.reasoning

import dev.local.mobileagent.actions.Action
import dev.local.mobileagent.perception.*
import dev.local.mobileagent.runtime.Capabilities

enum class UserRequest { ENABLE_HIGHLIGHT, UNSPECIFIED }
enum class TaskSchema { ONE_LOCAL_TOGGLE }
sealed interface Proposal {
    data class Step(val action: Action) : Proposal
    object ClarifyTarget : Proposal
    object Refused : Proposal
}
fun interface ProposalProvider {
    fun propose(request: UserRequest, snapshot: ScreenSnapshot, schema: TaskSchema,
                capabilities: Capabilities): Proposal
}
interface ModelProvider : ProposalProvider
object LocalProposalProvider : ProposalProvider {
    override fun propose(request: UserRequest, snapshot: ScreenSnapshot, schema: TaskSchema,
                         capabilities: Capabilities): Proposal = when {
        !capabilities.source || capabilities.interrupted -> Proposal.Refused
        request == UserRequest.UNSPECIFIED -> Proposal.ClarifyTarget
        else -> Proposal.Step(Action.Click(NodeId.HIGHLIGHT))
    }
}

object ProposalValidator {
    // Closed adapter input. Never deserialize arbitrary target, routing or approval fields.
    fun decode(fields: Map<String, String>?): Proposal =
        if (fields == mapOf("operation" to "enable_highlight"))
            Proposal.Step(Action.Click(NodeId.HIGHLIGHT)) else Proposal.Refused

    fun validate(request: UserRequest, proposal: Proposal): Action.Click? {
        if (request != UserRequest.ENABLE_HIGHLIGHT) return null
        val click = (proposal as? Proposal.Step)?.action as? Action.Click ?: return null
        return click.takeIf { it.node == NodeId.HIGHLIGHT }
    }
}
