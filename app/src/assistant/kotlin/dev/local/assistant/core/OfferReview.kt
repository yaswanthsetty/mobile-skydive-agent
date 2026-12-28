package dev.local.assistant.core

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.ReviewDeadline

// For an owned, typed panel only. Identity, eligibility and a non-reused
// revision must be supplied by trusted local code, never by screen text.
interface OfferPanel {
    fun environment(): Environment
    fun revision(): Long
    fun read(): Offer
}

// Synchronous, foreground-only boundary. No Android source is connected yet.
// Each panel gets a separate grant. Neither grant authorizes a draft.
class OfferReview(private val surface: LocalSurface, private val now: () -> Long) {
    private class Sample(val panel: OfferPanel, val revision: Long, val value: Offer)
    private val samples = mutableMapOf<Product, Sample>()
    private var deadline: ReviewDeadline? = null
    private var proposal: Facts.Compare? = null
    private var reading = false
    private var cancelled = false
    private val task = TaskSession(object : LocalSurface by surface {
        override fun matches(ticket: Ticket, stage: Stage): Boolean =
            ticket.facts === proposal && fresh() && surface.matches(ticket, stage) &&
                ticket.facts === proposal && fresh()
    }, now)

    val ticket get() = task.current
    val outcome get() = task.outcome

    fun stop() {
        cancelled = true
        deadline = null
        samples.clear()
        proposal = null
        task.stop()
    }

    // A panel revision must change even if the visible values revert.
    // Validate both sides of each read. A Stop during a callback wins.
    private fun safe(window: ReviewDeadline, panel: OfferPanel) =
        !cancelled && deadline === window && window.live() && surface.environment().allowsAgent() &&
            panel.environment().allowsAgent() && window.live() && deadline === window

    private fun sample(window: ReviewDeadline, panel: OfferPanel, expected: Long? = null): Sample? {
        if (!safe(window, panel)) return null
        val revision = panel.revision()
        if (revision < 0 || (expected != null && revision != expected) || !safe(window, panel)) return null
        val value = panel.read()
        if (!safe(window, panel) || panel.revision() != revision || !safe(window, panel)) return null
        if (value.grams == null || value.grams !in 1..50000 ||
            value.dollars == null || value.dollars !in 1..100000) return null
        return Sample(panel, revision, value)
    }

    private fun fresh(): Boolean {
        val window = deadline ?: return false
        val selected = samples.values.toList()
        fun eligible() = selected.all { old ->
            safe(window, old.panel) && old.panel.revision() == old.revision && safe(window, old.panel)
        }
        return eligible() && selected.all { old ->
            sample(window, old.panel, old.revision)?.value == old.value
        } && eligible() && deadline === window
    }

    private inline fun <T : Any> checked(block: () -> T?): T? {
        if (reading) {
            stop()
            return null
        }
        reading = true
        cancelled = false
        return try {
            block().also { if (it == null) stop() }
        } catch (_: Exception) {
            stop()
            null
        } finally {
            reading = false
        }
    }

    fun select(product: Product, panel: OfferPanel, consent: Boolean, apps: Set<String>): Boolean =
        checked {
            if (!consent || apps != setOf(AGENT_PACKAGE) || proposal != null ||
                product in samples || samples.values.any { it.panel === panel }) return@checked null
            if (deadline == null) {
                val started = ReviewDeadline.open(now) ?: return@checked null
                if (cancelled) return@checked null
                deadline = started
            }
            val window = deadline ?: return@checked null
            if (!fresh()) return@checked null
            val selected = sample(window, panel) ?: return@checked null
            if (selected.value.product != product) return@checked null
            samples[product] = selected
            true
        } == true

    fun propose(priority: Priority): Draft? = checked {
        if (proposal != null || samples.size != 2 || !fresh()) return@checked null
        val input = Facts.Compare(samples.getValue(Product.A).value, samples.getValue(Product.B).value, priority)
        proposal = input
        LocalPlanner.propose(input)
    }

    fun begin(consent: Boolean, apps: Set<String>): Ticket? = checked {
        val facts = proposal ?: return@checked null
        task.begin(facts, consent, apps)
        task.pending
    }

    // The owner forwards updates and polls while observing. A replacement
    // or revocation can also call stop() directly without reading either panel.
    fun poll() {
        checked {
            val current = task.pending
            if (current == null) fresh().takeIf { it }
            else {
                task.poll(current)
                task.pending
            }
        }
    }

    fun approve(ticket: Ticket) {
        if (task.pending !== ticket) return
        checked {
            task.approve(ticket)
            task.current
        }
    }

    fun verify(ticket: Ticket) {
        if (task.current !== ticket || task.pending != null) return
        checked {
            task.verify(ticket)
            stop()
        }
    }
}
