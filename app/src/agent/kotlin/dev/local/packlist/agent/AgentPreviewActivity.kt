package dev.local.packlist.agent

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.GuardedActivity
import dev.local.packlist.TIME_LIMIT_MS

// The only exported component has no action or parameter forwarding.
class PreviewLauncher : GuardedActivity() {
    override fun running() = false
    override fun cancel() = Unit
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val page = installPage("Agent Preview")
        stop.setOnClickListener { finish() }
        status.text = "Local demonstration"
        page.addView(label("Try one approved click on a sample trip checklist. No other apps, accounts or network access.", 17))
        page.addView(action("Enter preview", green) {
            if (runCatching { environmentFor(page).allowsAgent() }.getOrDefault(false))
                startActivity(Intent(this, AgentPreviewActivity::class.java))
        })
    }
}

class AgentPreviewActivity : GuardedActivity() {
    private lateinit var checklist: LinearLayout
    private var summary: TripSummary? = null
    private val page get() = summary?.panel ?: checklist
    private lateinit var grants: RunGrants
    private lateinit var review: Button
    private val rows by lazy { Target.entries.map { option(it.label) } }
    private val explanation by lazy { label(DISCLOSURE, 16) }
    private val adapter = OwnedTree()
    private val session = SessionController(adapter, adapter, SystemClock::elapsedRealtime)
    private var frame: ReadBackFrame? = null
    private var dispatching = false
    private var changes = 0
    private val operation get() = if (session.hasVerifiedPass) Operation.OPEN_TRIP_SUMMARY else Operation.CHECK_DAY_PASS
    private val disclosure get() = if (session.hasVerifiedPass) TRIP_DISCLOSURE else DISCLOSURE
    private val reviewLabel get() = if (session.hasVerifiedPass) TRIP_REVIEW else REVIEW

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        checklist = installPage("Agent Preview")
        stop.setOnClickListener { cancel() }
        page.addView(explanation)
        grants = RunGrants(CONSENT, ALLOW) { adapter.exposed(it) && adapter.exposed(stop) }
        rows.forEach { box ->
            page.addView(box)
            box.setOnClickListener { if (!dispatching) cancel() }
            box.setOnCheckedChangeListener { _, _ ->
                if (dispatching) changes++ else {
                    session.edited()
                    cancel()
                }
            }
        }
        page.addView(grants.consent)
        page.addView(grants.allow)
        review = action(REVIEW, green) { begin() }
        page.addView(review)
        status.text = "Ready · Both rows must start empty"
    }

    override fun running() = session.running
    override fun allowedControl() = approve.takeIf { session.pending != null && it.isEnabled }

    override fun cancel() {
        val idle = !running() && !dispatching
        session.stop()
        if (::review.isInitialized) {
            settle()
            // Pause can follow focus loss. A second cancellation must not
            // erase a warning about a click whose effect is still uncertain.
            if (idle && session.result != ActionResult.UNVERIFIED) status.text = "Stopped · No action pending"
        }
    }

    private fun settle() {
        handler.removeCallbacksAndMessages(null)
        frame?.let {
            it.cancel()
            if (page.viewTreeObserver.isAlive) page.viewTreeObserver.removeOnPreDrawListener(it)
        }
        frame = null
        backStop.watch(false)
        grants.clear()
        explanation.text = disclosure
        review.text = reviewLabel
        review.isEnabled = true
        grants.allow.isEnabled = true
        grants.consent.isEnabled = true
        approve.isEnabled = false
        approve.setOnClickListener(null)
        approve.visibility = View.GONE
        status.text = when (session.result) {
            ActionResult.VERIFIED -> if (summary == null) "Verified · Only Day pass changed"
                else "Verified · Trip summary matches"
            ActionResult.UNVERIFIED -> if (summary == null) "Unverified · Check both rows. No retry."
                else "Unverified · Check the summary. No retry."
            else -> "Stopped · No action approved"
        }
    }

    // This local transition reuses the guarded window and its fixed Stop.
    // The destination has a new tree and no grant or approval controls.
    private inner class TripSummary(proposal: ActionProposal) {
        val panel = column()
        val title = label(TRIP_TITLE, 21, true)
        val fields = Target.entries.map { target ->
            label(fieldText(target, proposal.checked(target)), 18)
        }
        val back = action(RETURN, ink) {
            if (running()) cancel()
            else if (summary === this) {
                summary = null
                showPanel(checklist)
                cancel()
            }
        }
        init {
            panel.addView(title)
            fields.forEach { panel.addView(it) }
            panel.addView(back)
        }
    }

    private fun fieldText(target: Target, checked: Boolean) =
        target.label + if (checked) " · Ready" else " · Still needed"

    private fun showPanel(next: LinearLayout) {
        scroll.removeAllViews()
        scroll.addView(next)
        scroll.scrollTo(0, 0)
    }

    private inner class OwnedTree : PerceptionProvider, ActionDispatcher {
        override fun environment() = environmentFor(page)
        // These synthetic controls have complete, visible text. Reject a
        // second label that could present a different action or result.
        fun exposed(view: View): Boolean {
            if (view.contentDescription != null) return false
            if (view.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO) return false
            var parent: View? = view
            while (parent != null) {
                if (parent.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
                    return false
                parent = parent.parent as? View
            }
            return true
        }

        private fun checkPanel(expected: List<View>) {
            check(environment().allowsAgent() && safeHierarchy(page))
            check(scroll.childCount == 1 && scroll.getChildAt(0) === page &&
                page.childCount == expected.size && expected.indices.all { page.getChildAt(it) === expected[it] })
            check(expected.all { safeHierarchy(it) && exposed(it) } && exposed(stop))
            check(expected.all { fullyVisible(it, requireEnabled = false) })
        }

        override fun read(): Screen {
            summary?.let { trip ->
                checkPanel(listOf(trip.title) + trip.fields + trip.back)
                check(!checklist.isAttachedToWindow && trip.title.text == TRIP_TITLE &&
                    trip.back.text == RETURN && trip.back.isEnabled && trip.back.hasOnClickListeners())
                return Screen(trip.panel, trip.fields.mapIndexed { i, field ->
                    val target = Target.entries[i]
                    check(field.isEnabled && !field.isClickable && !field.isLongClickable)
                    val checked = when (field.text.toString()) {
                        fieldText(target, true) -> true
                        fieldText(target, false) -> false
                        else -> error("Unrecognized trip field")
                    }
                    Node(target, field, checked, true)
                }, Page.TRIP_SUMMARY)
            }
            checkPanel(listOf(explanation) + rows + listOf(grants.consent, grants.allow, review))
            check(explanation.text == disclosure && review.text == reviewLabel &&
                grants.consent.text == CONSENT && grants.allow.text == ALLOW)
            return Screen(page, rows.mapIndexed { i, row ->
                val target = Target.entries[i]
                check(row.text == target.label && row.isEnabled && row.isClickable && row.hasOnClickListeners())
                Node(target, row, row.isChecked, true)
            })
        }

        override fun dispatch(action: ActionProposal): Boolean {
            check(action.owner == packageName && action.operation == operation && summary == null && !dispatching)
            return when (action.operation) {
                Operation.CHECK_DAY_PASS -> {
                    changes = 0
                    dispatching = true
                    try { rows.first().performClick() && changes == 1 } finally { dispatching = false }
                }
                Operation.OPEN_TRIP_SUMMARY -> {
                    val trip = TripSummary(action)
                    summary = trip
                    showPanel(trip.panel)
                    true
                }
            }
        }
    }

    private fun begin() {
        if (running() || summary != null) return cancel()
        val consent = grants.consume()
        session.start(consent, if (consent) setOf(AGENT_PACKAGE) else emptySet(), operation)
        val ticket = session.pending ?: return settle()
        val opening = ticket.operation == Operation.OPEN_TRIP_SUMMARY
        val message = if (opening) TRIP_MESSAGE else SUMMARY
        val approval = if (opening) TRIP_APPROVE else APPROVE
        backStop.watch(true)
        grants.consent.isEnabled = false
        grants.allow.isEnabled = false
        review.isEnabled = false
        status.text = message
        approve.text = approval
        approve.isEnabled = false
        approve.visibility = View.VISIBLE
        fun intact() = runCatching {
            environmentFor(page).allowsAgent() && fullyVisible(status) && adapter.exposed(status) &&
                status.text == message && visibleApproval(approval) && adapter.exposed(approve)
        }.getOrDefault(false)
        fun poll() {
            if (session.pending !== ticket) return
            session.poll(ticket)
            if (session.pending !== ticket || !intact()) return cancel()
            handler.postDelayed({ poll() }, 250)
        }
        handler.postDelayed({
            if (session.pending !== ticket) return@postDelayed
            poll()
            if (session.pending !== ticket) return@postDelayed
            approve.isEnabled = true
            approve.setOnClickListener {
                if (session.pending !== ticket) return@setOnClickListener
                session.approve(ticket) { approve.isEnabled && intact() }
                if (!running()) return@setOnClickListener settle()
                approve.isEnabled = false
                approve.setOnClickListener(null)
                frame = ReadBackFrame {
                    session.verify(ticket)
                    settle()
                }.also { page.viewTreeObserver.addOnPreDrawListener(it) }
                page.invalidate()
            }
        }, 700)
        handler.postDelayed({
            session.expire(ticket)
            if (!running()) settle()
        }, TIME_LIMIT_MS)
    }

    private companion object {
        const val DISCLOSURE = "Sample trip · Read both rows and check Day pass once. Travel bag must stay empty. Nothing leaves this app."
        const val CONSENT = "I consent to one local review"
        const val ALLOW = "Allow only Dayplan ($AGENT_PACKAGE)"
        const val REVIEW = "Review one click"
        const val APPROVE = "Approve · Check Day pass"
        const val SUMMARY = "Check Day pass once · 60 seconds"
        const val TRIP_TITLE = "Trip summary"
        const val TRIP_DISCLOSURE = "Open Trip summary in Dayplan. It will show Day pass as ready and Travel bag as still needed. No rows change and nothing is sent."
        const val TRIP_REVIEW = "Review trip summary"
        const val TRIP_MESSAGE = "Open local summary · 60 seconds"
        const val TRIP_APPROVE = "Approve · Open trip summary"
        const val RETURN = "Back to checklist"
    }
}
