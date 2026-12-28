package dev.local.mobileagent.actions

import dev.local.mobileagent.core.TimeBlock
import dev.local.mobileagent.perception.NodeId

enum class Direction { FORWARD, BACKWARD }
enum class AdapterId { OWNED }
sealed interface Action {
    data class CreateDraft(val block: TimeBlock) : Action
    data class Read(val node: NodeId) : Action
    data class Click(val node: NodeId) : Action
    data class Scroll(val direction: Direction) : Action
    object Back : Action
    data class Open(val adapter: AdapterId) : Action
    data class Registered(val operation: Operation) : Action
}
enum class Operation { ENABLE_HIGHLIGHT }
enum class ActionOutcome { LOCAL, EXTERNAL_DISPATCHED, UNCERTAIN }
fun interface ActionAdapter { fun execute(): ActionOutcome }
fun interface DraftAdapter { fun create(block: TimeBlock): ActionOutcome }
class ActionRegistry private constructor(private val highlight: ActionAdapter?, private val draft: DraftAdapter?) {
    constructor(highlight: ActionAdapter) : this(highlight, null)
    companion object {
        fun forDraft(adapter: DraftAdapter) = ActionRegistry(null, adapter)
    }

    fun resolve(action: Action): ActionAdapter? = when {
        action == Action.Click(NodeId.HIGHLIGHT) -> highlight
        action is Action.CreateDraft && draft != null -> ActionAdapter { draft.create(action.block) }
        else -> null
    }
}
class ActionDispatcher(private val registry: ActionRegistry) {
    internal fun dispatch(action: Action) = checkNotNull(registry.resolve(action)).execute()
}
