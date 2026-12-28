package dev.local.mobileagent.actions

import dev.local.mobileagent.perception.NodeId

enum class Direction { FORWARD, BACKWARD }
enum class AdapterId { OWNED }
sealed interface Action {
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
class ActionRegistry(private val highlight: ActionAdapter) {
    // There is exactly one installed adapter. Unregistered typed operations fail closed.
    fun resolve(action: Action): ActionAdapter? =
        if (action == Action.Click(NodeId.HIGHLIGHT)) highlight else null
}
class ActionDispatcher(private val registry: ActionRegistry) {
    internal fun dispatch(action: Action) = checkNotNull(registry.resolve(action)).execute()
}
