package dev.local.assistant

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import dev.local.assistant.core.*
import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.GuardedActivity
import dev.local.packlist.TIME_LIMIT_MS

class ReviewActivity : GuardedActivity(), LocalSurface {
    private val session = TaskSession(this, SystemClock::elapsedRealtime)
    private lateinit var facts: Facts
    private lateinit var page: LinearLayout
    private lateinit var source: TextView
    private lateinit var operation: TextView
    private lateinit var preview: TextView
    private lateinit var grants: RunGrants
    private lateinit var review: Button
    private lateinit var result: TextView
    private var frame: ViewTreeObserver.OnPreDrawListener? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val sample = Sample.entries.singleOrNull { it.name == intent.getStringExtra("sample") }
            ?: return finish()
        facts = sample.facts()
        val draft = LocalPlanner.propose(facts) ?: return finish()
        page = installPage("Task review")
        source = label(draft.source, 16)
        operation = label(draft.operation.label, 19, true)
        preview = label(draft.body, 16)
        grants = RunGrants(CONSENT, ALLOW) { exposed(it) && exposed(stop) }
        review = action(REVIEW, ink) { begin() }
        result = label("", 17)
        showSetup(READY)
    }

    override fun running() = session.current != null
    override fun allowedControl() = approve.takeIf { session.pending != null && it.isEnabled }
    override fun environment() = environmentFor(page)

    private fun exposed(v: View): Boolean {
        if (v.contentDescription != null || v.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO)
            return false
        var ancestor: View? = v
        while (ancestor != null) {
            if (ancestor.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
                return false
            ancestor = ancestor.parent as? View
        }
        return true
    }

    private fun show(vararg controls: View) {
        page.removeAllViews()
        controls.forEach { page.addView(it) }
        scroll.scrollTo(0, 0)
    }

    private fun resetControls() {
        handler.removeCallbacksAndMessages(null)
        frame?.let { if (page.viewTreeObserver.isAlive) page.viewTreeObserver.removeOnPreDrawListener(it) }
        frame = null
        backStop.watch(false)
        grants.clear()
        approve.isEnabled = false
        approve.setOnClickListener(null)
        approve.visibility = View.GONE
    }

    private fun showSetup(message: String) {
        resetControls()
        status.text = message
        result.text = ""
        show(operation, source, preview, grants.consent, grants.allow, review)
    }

    override fun cancel() {
        if (!::review.isInitialized) return
        session.stop()
        showSetup(if (session.outcome == Outcome.UNVERIFIED) UNCERTAIN else STOPPED)
    }

    override fun matches(ticket: Ticket, stage: Stage): Boolean {
        val draft = ticket.draft
        if (ticket.facts != facts || scroll.childCount != 1 || scroll.getChildAt(0) !== page) return false
        val controls = when (stage) {
            Stage.SETUP -> listOf(operation, source, preview, grants.consent, grants.allow, review)
            Stage.REVIEW -> listOf(operation, source, preview)
            Stage.RESULT -> listOf(operation, source, result)
        }
        if (page.childCount != controls.size || controls.indices.any { page.getChildAt(it) !== controls[it] })
            return false
        if (!(controls + stop + status).all { exposed(it) && fullyVisible(it) }) return false
        if (operation.text != draft.operation.label || source.text != draft.source ||
            listOf(operation, source, preview, result).any { it.isClickable || it.isLongClickable }) return false
        if (grants.consent.isChecked || grants.allow.isChecked) return false
        return when (stage) {
            Stage.SETUP -> preview.text == draft.body && grants.consent.text == CONSENT &&
                grants.allow.text == ALLOW && review.text == REVIEW && approve.visibility == View.GONE
            Stage.REVIEW -> preview.text == draft.body && status.text == DISCLOSURE &&
                exposed(approve) && visibleApproval(APPROVE) && approve.isEnabled &&
                approve.isClickable && approve.hasOnClickListeners()
            Stage.RESULT -> !preview.isAttachedToWindow && result.text == draft.body &&
                status.text == CHECKING && approve.visibility == View.GONE
        }
    }

    private fun begin() {
        if (running()) return cancel()
        val consent = grants.consume()
        session.begin(facts, consent, if (consent) setOf(AGENT_PACKAGE) else emptySet())
        val ticket = session.pending ?: return cancel()
        backStop.watch(true)
        show(operation, source, preview)
        status.text = DISCLOSURE
        approve.text = APPROVE
        approve.isEnabled = false
        approve.visibility = View.VISIBLE
        approve.setOnClickListener {
            if (session.pending !== ticket || !approve.isEnabled) return@setOnClickListener
            session.approve(ticket)
            if (session.current !== ticket) cancel()
        }
        fun poll() {
            if (session.pending !== ticket) return
            session.poll(ticket)
            if (session.pending !== ticket) return cancel()
            handler.postDelayed({ poll() }, 250)
        }
        handler.postDelayed({
            if (session.pending === ticket) {
                approve.isEnabled = true
                poll()
            }
        }, 700)
        handler.postDelayed({ if (session.current === ticket) cancel() }, TIME_LIMIT_MS)
    }

    override fun render(draft: Draft) {
        val ticket = checkNotNull(session.current)
        check(ticket.draft === draft && session.pending == null)
        approve.isEnabled = false
        approve.visibility = View.GONE
        status.text = CHECKING
        result.text = draft.body
        show(operation, source, result)
        frame = ViewTreeObserver.OnPreDrawListener {
            if (session.current === ticket) {
                session.verify(ticket)
                if (session.outcome == Outcome.VERIFIED_LOCAL) {
                    resetControls()
                    status.text = VERIFIED
                } else cancel()
            }
            true
        }.also { page.viewTreeObserver.addOnPreDrawListener(it) }
        page.invalidate()
    }

    private companion object {
        const val READY = "Synthetic data · Local draft only"
        const val CONSENT = "I consent to one local draft"
        const val ALLOW = "Allow only $AGENT_PACKAGE"
        const val REVIEW = "Review local draft"
        const val DISCLOSURE = "Local draft in $AGENT_PACKAGE · 60 seconds · Nothing sent or scheduled"
        const val APPROVE = "Approve once · Create local draft"
        const val CHECKING = "Checking local draft…"
        const val VERIFIED = "Verified local draft · Nothing sent or scheduled"
        const val STOPPED = "Stopped · Choose both grants again"
        const val UNCERTAIN = "Unverified · No automatic retry"
    }
}
