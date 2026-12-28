package dev.local.mobileagent.reasoning

import dev.local.mobileagent.actions.Action
import dev.local.mobileagent.perception.*
import dev.local.mobileagent.runtime.Capabilities

enum class UserRequest { ENABLE_HIGHLIGHT, CREATE_DRAFT, UNSPECIFIED }
enum class TaskSchema { ONE_LOCAL_TOGGLE, ONE_LOCAL_DRAFT }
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
        request == UserRequest.CREATE_DRAFT && schema == TaskSchema.ONE_LOCAL_DRAFT &&
            snapshot.screen == Screen.TIME_BLOCK && snapshot.fields != null && snapshot.draft == null ->
            Proposal.Step(Action.CreateDraft(snapshot.fields))
        request == UserRequest.ENABLE_HIGHLIGHT && schema == TaskSchema.ONE_LOCAL_TOGGLE &&
            snapshot.screen == Screen.TEST_PANEL -> Proposal.Step(Action.Click(NodeId.HIGHLIGHT))
        else -> Proposal.Refused
    }
}

object ProposalValidator {
    // Closed adapter input. Never deserialize arbitrary target, routing or approval fields.
    fun decode(fields: Map<String, String>?): Proposal =
        if (fields == mapOf("operation" to "enable_highlight"))
            Proposal.Step(Action.Click(NodeId.HIGHLIGHT)) else Proposal.Refused

    fun validate(request: UserRequest, proposal: Proposal, source: ScreenSnapshot): Action? {
        val action = (proposal as? Proposal.Step)?.action ?: return null
        return when (request) {
            UserRequest.ENABLE_HIGHLIGHT -> action.takeIf {
                source.screen == Screen.TEST_PANEL && it == Action.Click(NodeId.HIGHLIGHT)
            }
            UserRequest.CREATE_DRAFT -> action.takeIf {
                source.screen == Screen.TIME_BLOCK && source.draft == null &&
                    it is Action.CreateDraft && it.block == source.fields
            }
            UserRequest.UNSPECIFIED -> null
        }
    }
}
