package dev.local.packlist.agent

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.ReviewDeadline

enum class Target(val label: String) { PASS("Day pass"), BAG("Travel bag") }
data class Node(val target: Target, val identity: Any, val checked: Boolean, val usable: Boolean)
enum class Page { CHECKLIST, TRIP_SUMMARY }
data class Screen(val root: Any, val nodes: List<Node>, val page: Page = Page.CHECKLIST)

// No coordinates, supplied strings, arbitrary packages or executable callbacks in a proposal.
enum class Operation { CHECK_DAY_PASS, OPEN_TRIP_SUMMARY }
class ActionProposal internal constructor(val operation: Operation, source: Screen) {
    val owner = AGENT_PACKAGE
    // Copy only the two typed fields, never views or instructions. Dispatch
    // cannot silently substitute newer widget values for the approved pair.
    private val fields = source.nodes.associate { it.target to it.checked }
    fun checked(target: Target) = fields.getValue(target)
}

enum class ActionResult { VERIFIED, UNVERIFIED, STOPPED }

interface PerceptionProvider {
    fun environment(): Environment
    fun read(): Screen
}

fun interface ActionDispatcher {
    fun dispatch(action: ActionProposal): Boolean
}

object SafetyGate {
    fun permits(screen: Screen): Boolean =
        screen.nodes.map { it.target } == Target.entries &&
            screen.nodes.all { it.usable && it.identity !== screen.root } &&
            screen.nodes[0].identity !== screen.nodes[1].identity
}

// Compare object identities too. Replacing a row with a lookalike breaks the review.
object ResultVerifier {
    fun matches(before: Screen, after: Screen, clicked: Boolean): Boolean =
        before.page == Page.CHECKLIST && after.page == before.page && before.root === after.root &&
            SafetyGate.permits(before) && SafetyGate.permits(after) &&
            before.nodes.zip(after.nodes).all { (a, b) ->
                a.identity === b.identity && b.checked == (a.checked || (clicked && a.target == Target.PASS))
            }

    // Only this action may replace the checklist. Both values must survive
    // the move to distinct, read-only summary fields in the original order.
    fun summary(before: Screen, after: Screen): Boolean =
        before.page == Page.CHECKLIST && after.page == Page.TRIP_SUMMARY &&
            after.root !== before.root && SafetyGate.permits(before) && SafetyGate.permits(after) &&
            before.nodes.none { it.identity === after.root } &&
            after.nodes.none { field ->
                field.identity === before.root || before.nodes.any { it.identity === field.identity }
            } &&
            before.nodes.map { it.checked } == after.nodes.map { it.checked }
}

class ApprovalGate {
    var pending: ActionProposal? = null
        private set
    fun propose(operation: Operation, source: Screen) { pending = ActionProposal(operation, source) }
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
    private var deadline: ReviewDeadline? = null
    private var baseline: Screen? = null
    // In-memory evidence, never an approval. Manual edits invalidate it.
    private var verifiedChecklist: Screen? = null
    val hasVerifiedPass get() = verifiedChecklist != null
    private var dispatched: ActionProposal? = null
    private var busy = false
    var result: ActionResult? = null
        private set

    private fun end(outcome: ActionResult) {
        active = null
        deadline = null
        approval.clear()
        dispatched = null
        baseline = null
        result = outcome
    }

    fun stop() {
        if (running) end(if (dispatched == null) ActionResult.STOPPED else ActionResult.UNVERIFIED)
    }

    fun edited() {
        verifiedChecklist = null
        stop()
    }

    private inline fun guarded(block: () -> Unit) {
        if (busy) return
        busy = true
        try { block() } catch (_: Exception) { stop() } finally { busy = false }
    }

    private fun live(token: Any) {
        check(active === token && deadline?.live() == true)
        check(provider.environment().allowsAgent() && deadline?.live() == true && active === token)
    }

    private fun inspect(token: Any): Screen {
        live(token)
        val tree = provider.read()
        val copy = tree.copy(nodes = tree.nodes.toList())
        live(token)
        check(SafetyGate.permits(copy))
        return copy
    }

    fun start(consent: Boolean, allowed: Set<String>, operation: Operation = Operation.CHECK_DAY_PASS) = guarded {
        if (running || !consent || allowed != setOf(AGENT_PACKAGE)) {
            if (running) stop() else end(ActionResult.STOPPED)
            return@guarded
        }
        val token = Any()
        active = token
        result = null
        val window = checkNotNull(ReviewDeadline.open(now))
        check(active === token)
        deadline = window
        val tree = inspect(token)
        check(tree.page == Page.CHECKLIST)
        when (operation) {
            Operation.CHECK_DAY_PASS -> {
                check(tree.nodes.none { it.checked })
                verifiedChecklist = null
            }
            Operation.OPEN_TRIP_SUMMARY ->
                check(ResultVerifier.matches(checkNotNull(verifiedChecklist), tree, false))
        }
        baseline = tree
        approval.propose(operation, tree)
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
        check(dispatcher.dispatch(ticket))
        live(token)
    }

    // The view adapter invokes this once on the next pre-draw, after layout.
    fun verify(ticket: ActionProposal) = guarded {
        if (dispatched !== ticket) return@guarded
        val token = checkNotNull(active)
        val before = checkNotNull(baseline)
        val after = inspect(token)
        when (ticket.operation) {
            Operation.CHECK_DAY_PASS -> check(ResultVerifier.matches(before, after, true))
            Operation.OPEN_TRIP_SUMMARY -> check(ResultVerifier.summary(before, after))
        }
        live(token)
        if (ticket.operation == Operation.CHECK_DAY_PASS) verifiedChecklist = after
        end(ActionResult.VERIFIED)
    }

    fun expire(ticket: ActionProposal) = guarded {
        if (pending === ticket || dispatched === ticket) stop()
    }
}
