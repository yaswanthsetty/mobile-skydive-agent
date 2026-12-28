package dev.local.mobileagent.core

import dev.local.mobileagent.actions.*
import dev.local.mobileagent.perception.*
import dev.local.mobileagent.reasoning.*
import dev.local.mobileagent.runtime.*

// Single UI-thread owner. Every injected call may synchronously revoke authority.
class AgentController(
    private val panel: OwnedSurfaceProvider,
    private val planner: ProposalProvider,
    private val dispatcher: ActionDispatcher,
    private val capabilities: CapabilityProbe,
    private val now: () -> Long
) {
    private var session: AgentSession? = null
    private val approval = ApprovalGate()
    private var busy = false
    private var epoch = Any()
    private var awaitingReturn: RunIdentity? = null
    val pending get() = approval.pending
    val active get() = session != null
    val reviewing get() = session?.review != null
    var result: ActionResult? = null
        private set

    private fun finish(value: ActionResult) {
        awaitingReturn = if (value == ActionResult.EXTERNAL_DISPATCHED) session?.id else null
        epoch = Any()
        session = null
        approval.clear()
        result = value
    }
    fun stop() {
        // The guard can observe a cancellation a second time as an adapter unwinds.
        if (!active && result == ActionResult.UNVERIFIED) return
        finish(if (session?.dispatched != null) ActionResult.UNVERIFIED else ActionResult.STOPPED)
    }

    private inline fun guarded(block: () -> Unit) {
        if (busy) return stop()
        busy = true
        try { block() } catch (_: Exception) { stop() } finally { busy = false }
    }

    private fun live(s: AgentSession): Capabilities {
        check(session === s && (s.review ?: s.setup).live() && session === s)
        check(SafetyGate.allows(panel.window()) && session === s)
        val available = capabilities.read()
        val mode = ResourceGovernor.decide(available).mode
        check(mode != RuntimeMode.DISABLED && session === s)
        if (planner is ModelProvider) check(mode == RuntimeMode.FULL || mode == RuntimeMode.REDUCED)
        check((s.review ?: s.setup).live() && session === s)
        return available
    }

    private fun observe(s: AgentSession): ScreenSnapshot {
        live(s)
        val observation = panel.observe()
        live(s)
        check(observation !== s.lastObservation && SafetyGate.allows(observation))
        s.lastObservation = observation
        return observation
    }

    private fun grant(select: (AgentSession) -> Unit) = guarded {
        check(!reviewing)
        val token = epoch
        val s = session ?: AgentSession(checkNotNull(ReviewDeadline.open(now)))
        check(token === epoch)
        session = s
        awaitingReturn = null
        result = null
        live(s)
        select(s)
    }
    fun consent() = grant { check(!it.consent); it.consent = true }
    fun allow(packages: Set<String>) = grant {
        check(!it.granted && packages == setOf(OWNER))
        it.granted = true
    }

    fun prepare(request: UserRequest) = guarded {
        val s = checkNotNull(session)
        check(s.consent && s.granted && !reviewing)
        s.consent = false
        s.granted = false
        val source = observe(s)
        val schema = when (source.screen) {
            Screen.TEST_PANEL -> {
                check(request == UserRequest.ENABLE_HIGHLIGHT && source.nodes.first().checked == false)
                TaskSchema.ONE_LOCAL_TOGGLE
            }
            Screen.TIME_BLOCK -> {
                check(request == UserRequest.CREATE_DRAFT && source.draft == null)
                TaskSchema.ONE_LOCAL_DRAFT
            }
            Screen.UNKNOWN -> error("Unknown source")
        }
        val available = live(s)
        val answer = planner.propose(request, source, schema, available)
        val action = checkNotNull(ProposalValidator.validate(request, answer, source))
        check(ResultVerifier.matches(source, observe(s), false))
        val deadline = checkNotNull(ReviewDeadline.open(now))
        live(s)
        s.review = deadline
        live(s)
        approval.issue(s.id, ActionProposal(action, source))
    }

    fun poll(run: RunIdentity? = currentRun) {
        val s = session ?: return
        if (s.id !== run) return
        guarded {
            live(s)
            pending?.let { check(ResultVerifier.matches(it.proposal.source, observe(s), false)) }
        }
    }
    val currentRun get() = session?.id

    fun approve(ticket: Ticket, visible: (ActionProposal) -> Boolean) {
        if (pending !== ticket) return
        guarded {
            val s = checkNotNull(session)
            check(approval.consume(ticket) && s.id === ticket.run)
            live(s)
            check(visible(ticket.proposal))
            check(ResultVerifier.matches(ticket.proposal.source, observe(s), false))
            check(visible(ticket.proposal))
            check(ResultVerifier.matches(ticket.proposal.source, observe(s), false))
            s.dispatched = ticket
            val effect = dispatcher.dispatch(ticket.proposal.action)
            check(session === s)
            when (effect) {
                ActionOutcome.LOCAL -> live(s)
                ActionOutcome.EXTERNAL_DISPATCHED -> finish(if (ticket.proposal.action is Action.CreateDraft)
                    ActionResult.UNVERIFIED else ActionResult.EXTERNAL_DISPATCHED)
                ActionOutcome.UNCERTAIN -> finish(ActionResult.UNVERIFIED)
            }
        }
    }

    // Called only by a one-shot frame listener, after the new controls are laid out.
    fun afterLayout(ticket: Ticket) {
        val s = session ?: return
        if (s.dispatched !== ticket) return
        guarded {
            check(ResultVerifier.matches(ticket.proposal.source, observe(s), true))
            live(s)
            finish(ActionResult.VERIFIED_LOCAL)
        }
    }

    fun returned(run: RunIdentity) {
        if (awaitingReturn === run && !active && result == ActionResult.EXTERNAL_DISPATCHED)
            finish(ActionResult.EXTERNAL_RESULT_UNVERIFIED)
    }
}
