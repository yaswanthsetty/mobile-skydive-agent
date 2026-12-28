package dev.local.mobileagent.ui

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Switch
import dev.local.mobileagent.actions.*
import dev.local.mobileagent.core.*
import dev.local.mobileagent.perception.*
import dev.local.mobileagent.reasoning.*
import dev.local.mobileagent.runtime.*

class ReviewActivity : SafetyActivity() {
    private lateinit var controller: AgentController
    private lateinit var reset: () -> Unit
    private var frame: ReadBackFrame? = null
    override fun running() = ::controller.isInitialized && controller.reviewing
    override fun allowedControl() = approve.takeIf { controller.pending != null && it.isEnabled }
    override fun cancel() {
        if (::reset.isInitialized) {
            controller.stop()
            reset()
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setRecentsScreenshotEnabled(false)
        val page = installPage("One action")
        val panel = column()
        val target = Switch(this).apply {
            text = NodeId.HIGHLIGHT.label
            minHeight = dp(52)
            isSaveEnabled = false
        }
        val reference = label(NodeId.REFERENCE.label, 16)
        panel.addView(target)
        panel.addView(reference)
        val details = label(DISCLOSURE, 16, true)
        val consent = option(CONSENT)
        val grant = option(GRANT)
        val review = action(REVIEW, ink) {}
        val controls = listOf(details, panel, consent, grant, review)
        controls.forEach { page.addView(it) }
        val owned = OwnedPanel(panel, target, reference, { windowState(panel) },
            { fullyVisible(it) && exposed(it) }, ::cancel)
        controller = AgentController(owned, LocalProposalProvider, ActionDispatcher(ActionRegistry(owned)),
            CapabilityProbe { Capabilities(source = true) }, SystemClock::elapsedRealtime)

        fun intact(): Boolean = runCatching {
            page.childCount == controls.size && controls.indices.all { page.getChildAt(it) === controls[it] } &&
                SafetyGate.allows(owned.window()) &&
                listOf(details, status, consent, grant, review).all { fullyVisible(it) && exposed(it) } &&
                details.text == DISCLOSURE && consent.text == CONSENT && grant.text == GRANT &&
                review.text == REVIEW && listOf(consent, grant, review).all { it.isClickable && it.hasOnClickListeners() }
        }.getOrDefault(false)

        reset = {
            handler.removeCallbacksAndMessages(null)
            frame?.let {
                it.cancel()
                if (page.viewTreeObserver.isAlive) page.viewTreeObserver.removeOnPreDrawListener(it)
            }
            frame = null
            backStop.watch(false)
            consent.isChecked = false
            grant.isChecked = false
            // Reserve the same geometry before and during approval.
            approve.text = APPROVE
            approve.visibility = View.INVISIBLE
            approve.isEnabled = false
            approve.setOnClickListener(null)
            status.text = when (controller.result) {
                ActionResult.VERIFIED_LOCAL -> "Verified locally"
                ActionResult.UNVERIFIED -> "Unverified · Check the panel"
                else -> "Stopped · Grants cleared"
            }
        }
        reset()
        status.text = "Guided mode · Synthetic only"
        fun watch(run: RunIdentity) {
            if (controller.currentRun !== run) return
            if (!intact() || (controller.reviewing &&
                    (!visibleApproval(APPROVE) || !exposed(approve) || consent.isChecked || grant.isChecked ||
                        status.text != REVIEW_STATUS || !approve.hasOnClickListeners()))) return cancel()
            controller.poll(run)
            if (!controller.active) return reset()
            if (!handler.postDelayed({ watch(run) }, 250)) cancel()
        }
        fun selected(box: android.widget.CheckBox) {
            if (!intact() || controller.reviewing || !box.isChecked) return cancel()
            val first = !controller.active
            if (box === consent) controller.consent() else controller.allow(setOf(OWNER))
            val run = controller.currentRun ?: return cancel()
            if (first) {
                backStop.watch(true)
                status.text = "Setup · 60 seconds"
                if (!handler.postDelayed({ watch(run) }, 250)) cancel()
            }
        }
        consent.setOnClickListener { selected(consent) }
        grant.setOnClickListener { selected(grant) }
        review.setOnClickListener {
            if (!intact() || controller.reviewing || !consent.isChecked || !grant.isChecked)
                return@setOnClickListener cancel()
            controller.prepare(UserRequest.ENABLE_HIGHLIGHT)
            val ticket = controller.pending ?: return@setOnClickListener cancel()
            consent.isChecked = false
            grant.isChecked = false
            status.text = REVIEW_STATUS
            approve.text = APPROVE
            approve.visibility = View.VISIBLE
            approve.isEnabled = false
            approve.setOnClickListener approveOnce@{
                if (controller.pending !== ticket) return@approveOnce
                controller.approve(ticket) { proposal ->
                    intact() && !consent.isChecked && !grant.isChecked && details.text == proposal.disclosure &&
                        status.text == REVIEW_STATUS && visibleApproval(APPROVE) && exposed(approve) &&
                        approve.isClickable && approve.isEnabled && approve.hasOnClickListeners()
                }
                if (!controller.active) return@approveOnce reset()
                approve.isEnabled = false
                val listener = ReadBackFrame {
                    if (controller.currentRun === ticket.run) {
                        if (intact() && visibleApproval(APPROVE) && exposed(approve) && !approve.isEnabled &&
                            !consent.isChecked && !grant.isChecked && status.text == REVIEW_STATUS)
                            controller.afterLayout(ticket)
                        else controller.stop()
                        reset()
                    }
                }
                frame = listener
                page.viewTreeObserver.addOnPreDrawListener(listener)
                page.invalidate()
            }
            if (!handler.postDelayed({
                if (controller.pending === ticket) {
                    if (intact() && visibleApproval(APPROVE) && exposed(approve)) approve.isEnabled = true
                    else cancel()
                }
            }, 700)) cancel()
        }
    }

    private companion object {
        const val DISCLOSURE = "Turn on Highlight · Local test panel\n$OWNER"
        const val CONSENT = "I consent to one action"
        const val GRANT = "Allow only $OWNER"
        const val REVIEW = "Review action"
        const val REVIEW_STATUS = "Review · 60 seconds"
        const val APPROVE = "Approve once · Turn on Highlight"
    }
}
