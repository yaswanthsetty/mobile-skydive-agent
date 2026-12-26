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
    private lateinit var page: LinearLayout
    private lateinit var grants: RunGrants
    private lateinit var review: Button
    private val rows by lazy { Target.entries.map { option(it.label) } }
    private val explanation by lazy { label(DISCLOSURE, 16) }
    private val adapter = OwnedTree()
    private val session = SessionController(adapter, adapter, SystemClock::elapsedRealtime)
    private var frame: ReadBackFrame? = null
    private var dispatching = false
    private var changes = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        page = installPage("Agent Preview")
        stop.setOnClickListener { cancel() }
        page.addView(explanation)
        grants = RunGrants(CONSENT, ALLOW)
        rows.forEach { box ->
            page.addView(box)
            box.setOnClickListener { if (!dispatching) cancel() }
            box.setOnCheckedChangeListener { _, _ ->
                if (dispatching) changes++ else cancel()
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
        review.isEnabled = true
        grants.allow.isEnabled = true
        grants.consent.isEnabled = true
        approve.isEnabled = false
        approve.setOnClickListener(null)
        approve.visibility = View.GONE
        status.text = when (session.result) {
            ActionResult.VERIFIED -> "Verified · Only Day pass changed"
            ActionResult.UNVERIFIED -> "Unverified · Check both rows. No retry."
            else -> "Stopped · No action approved"
        }
    }

    private inner class OwnedTree : PerceptionProvider, ActionDispatcher {
        override fun environment() = environmentFor(page)
        private fun exposed(view: View): Boolean {
            if (view.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO) return false
            var parent: View? = view
            while (parent != null) {
                if (parent.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
                    return false
                parent = parent.parent as? View
            }
            return true
        }

        override fun read(): Screen {
            check(environment().allowsAgent() && safeHierarchy(page))
            val expected = listOf(explanation) + rows + listOf(grants.consent, grants.allow, review)
            check(scroll.childCount == 1 && scroll.getChildAt(0) === page &&
                page.childCount == expected.size && expected.indices.all { page.getChildAt(it) === expected[it] })
            check(expected.all { safeHierarchy(it) && exposed(it) } && exposed(stop))
            check(expected.all { fullyVisible(it, requireEnabled = false) })
            check(explanation.text == DISCLOSURE && review.text == REVIEW &&
                grants.consent.text == CONSENT && grants.allow.text == ALLOW)
            return Screen(page, rows.mapIndexed { i, row ->
                val target = Target.entries[i]
                check(row.text == target.label && row.isEnabled && row.isClickable && row.hasOnClickListeners())
                Node(target, row, row.isChecked, true)
            })
        }

        override fun click(action: ActionProposal): Boolean {
            check(action.owner == packageName && action.target == Target.PASS && !dispatching)
            changes = 0
            dispatching = true
            return try { rows.first().performClick() && changes == 1 } finally { dispatching = false }
        }
    }

    private fun begin() {
        if (running()) return cancel()
        val consent = grants.consume()
        session.start(consent, if (consent) setOf(AGENT_PACKAGE) else emptySet())
        val ticket = session.pending ?: return settle()
        backStop.watch(true)
        grants.consent.isEnabled = false
        grants.allow.isEnabled = false
        review.isEnabled = false
        status.text = SUMMARY
        approve.text = APPROVE
        approve.isEnabled = false
        approve.visibility = View.VISIBLE
        fun intact() = runCatching {
            environmentFor(page).allowsAgent() && fullyVisible(status) && status.text == SUMMARY &&
                visibleApproval(APPROVE)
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
    }
}
