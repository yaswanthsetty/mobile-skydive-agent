package dev.local.packlist.agent

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.TIME_LIMIT_MS

enum class Target(val label: String) { PASS("Day pass"), BAG("Travel bag") }
data class Node(val target: Target, val identity: Any, val checked: Boolean, val usable: Boolean)
data class Screen(val root: Any, val nodes: List<Node>)

// No coordinates, supplied strings, arbitrary packages or executable callbacks in a proposal.
class ActionProposal internal constructor() {
    val owner = AGENT_PACKAGE
    val target = Target.PASS
}

enum class ActionResult { VERIFIED, UNVERIFIED, STOPPED }

interface PerceptionProvider {
    fun environment(): Environment
    fun read(): Screen
}

fun interface ActionDispatcher {
    fun click(action: ActionProposal): Boolean
}

object SafetyGate {
    fun permits(screen: Screen, root: Any): Boolean =
        screen.root === root && screen.nodes.map { it.target } == Target.entries &&
            screen.nodes.all { it.usable } && screen.nodes[0].identity !== screen.nodes[1].identity
}

// Compare object identities too. Replacing a row with a lookalike breaks the review.
object ResultVerifier {
    fun matches(before: Screen, after: Screen, clicked: Boolean): Boolean =
        SafetyGate.permits(after, before.root) && before.nodes.zip(after.nodes).all { (a, b) ->
            a.identity === b.identity && b.checked == (a.checked || (clicked && a.target == Target.PASS))
        }
}

class ApprovalGate {
    var pending: ActionProposal? = null
        private set
    fun propose() { pending = ActionProposal() }
    fun clear() { pending = null }
    fun consume(ticket: ActionProposal): Boolean {
        if (pending !== ticket) return false
        clear()
        return true
    }
}

// Single main-thread owner. A ticket never authorizes a second operation.
// Reentrant Stop is allowed from every adapter, including the final read.
class SessionController(
    private val provider: PerceptionProvider,
    private val dispatcher: ActionDispatcher,
    private val now: () -> Long
) {
    private val approval = ApprovalGate()
    val pending get() = approval.pending
    private var active: Any? = null
    val running get() = active != null
    private var started = 0L
    private var baseline: Screen? = null
    private var dispatched: ActionProposal? = null
    private var busy = false
    var result: ActionResult? = null
        private set

    private fun end(outcome: ActionResult) {
        active = null
        approval.clear()
        dispatched = null
        baseline = null
        result = outcome
    }

    fun stop() {
        if (running) end(if (dispatched == null) ActionResult.STOPPED else ActionResult.UNVERIFIED)
    }

    private inline fun guarded(block: () -> Unit) {
        if (busy) return
        busy = true
        try { block() } catch (_: Exception) { stop() } finally { busy = false }
    }

    private fun live(token: Any) {
        check(active === token && now() - started in 0 until TIME_LIMIT_MS)
        check(provider.environment().allowsAgent() && now() - started in 0 until TIME_LIMIT_MS && active === token)
    }

    private fun inspect(token: Any): Screen {
        live(token)
        val tree = provider.read()
        val copy = tree.copy(nodes = tree.nodes.toList())
        live(token)
        check(SafetyGate.permits(copy, copy.root))
        return copy
    }

    fun start(consent: Boolean, allowed: Set<String>) = guarded {
        if (running || !consent || allowed != setOf(AGENT_PACKAGE)) {
            if (running) stop() else end(ActionResult.STOPPED)
            return@guarded
        }
        val token = Any()
        active = token
        result = null
        started = now()
        val tree = inspect(token)
        check(tree.nodes.none { it.checked })
        baseline = tree
        approval.propose()
    }

    fun poll(ticket: ActionProposal) = guarded {
        if (pending !== ticket) return@guarded
        val token = checkNotNull(active)
        check(ResultVerifier.matches(checkNotNull(baseline), inspect(token), false))
        live(token)
    }

    fun approve(ticket: ActionProposal, reviewVisible: () -> Boolean) = guarded {
        if (!approval.consume(ticket)) return@guarded
        val token = checkNotNull(active)
        live(token)
        check(reviewVisible())
        check(ResultVerifier.matches(checkNotNull(baseline), inspect(token), false))
        live(token)
        dispatched = ticket
        check(dispatcher.click(ticket))
        live(token)
    }

    // The view adapter invokes this once on the next pre-draw, after layout.
    fun verify(ticket: ActionProposal) = guarded {
        if (dispatched !== ticket) return@guarded
        val token = checkNotNull(active)
        check(ResultVerifier.matches(checkNotNull(baseline), inspect(token), true))
        live(token)
        end(ActionResult.VERIFIED)
    }

    fun expire(ticket: ActionProposal) = guarded {
        if (pending === ticket || dispatched === ticket) stop()
    }
}
