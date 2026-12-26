package dev.local.packlist

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout

class MainActivity : GuardedActivity() {
    private val session = Session(OwnedPanel(), SystemClock::elapsedRealtime)
    private val rows = mutableMapOf<Item, CheckBox>()
    private lateinit var list: LinearLayout
    private lateinit var setup: LinearLayout
    private lateinit var consent: CheckBox
    private lateinit var allow: CheckBox
    private var automatedClick = false
    private var highlighted: CheckBox? = null
    private val outline by lazy {
        GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setStroke(dp(3), green)
        }
    }

    override fun running() = session.status is Status.Pending
    override fun allowedControl(): View? = highlighted ?: super.allowedControl()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = installPage("Packing list")
        page.addView(label("Day hike", 21, true))
        list = column().apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.WHITE)
            }
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        for (item in Item.entries) {
            val box = option(item.label).apply {
                // CompoundButton toggles before reporting whether a listener handled the click.
                setOnClickListener { if (!automatedClick) manualCheck(item) }
            }
            rows[item] = box
            list.addView(box)
        }
        page.addView(list)
        setup = column()
        page.addView(setup)
        setup.addView(label("Run a local task", 19, true))
        setup.addView(label("The agent reads and clicks only these three checkboxes for up to " +
            "one minute. Pack checks missing items. Clear asks before each removal. " +
            "Guide highlights the next item for you to check. Nothing is saved or sent. " +
            "Tap Stop to take over.", 15))
        consent = option("I consent to one run")
        allow = option("Allow only Dayplan ($DEMO_PACKAGE)")
        setup.addView(consent)
        setup.addView(allow)
        setup.addView(action("Pack missing items", green) { start(Goal.PACK) })
        setup.addView(action("Guide me through packing", green) { start(Goal.GUIDE) })
        setup.addView(action("Review and clear", ink) { start(Goal.CLEAR) })
        render()
    }

    private fun start(goal: Goal) {
        val apps = if (allow.isChecked) setOf(DEMO_PACKAGE) else emptySet()
        session.start(goal, consent.isChecked, apps)
        consent.isChecked = false
        allow.isChecked = false
        scroll.scrollTo(0, 0)
        render()
    }

    private fun render() {
        handler.removeCallbacksAndMessages(null)
        highlighted?.overlay?.remove(outline)
        highlighted = null
        val current = session.status
        backStop.watch(current is Status.Pending)
        setup.visibility = if (current is Status.Done) View.VISIBLE else View.GONE
        approve.visibility = View.GONE
        approve.setOnClickListener(null)
        status.text = when (current) {
            is Status.Done -> current.message
            is Status.Pending -> {
                val item = current.item.label
                if (current.goal == Goal.GUIDE) {
                    val box = rows.getValue(current.item)
                    highlighted = box
                    outline.setBounds(0, 0, box.width, box.height)
                    box.overlay.add(outline)
                    "Guide · Check $item yourself. Touch elsewhere to stop."
                } else if (current.goal == Goal.CLEAR) {
                    approve.visibility = View.VISIBLE
                    approve.isEnabled = false
                    // Require a distinct, deliberate press for each new item.
                    handler.postDelayed({
                        if (session.status === current) {
                            session.tick(current)
                            if (session.status !== current) return@postDelayed render()
                            approve.isEnabled = true
                            if (!reviewVisible(current)) return@postDelayed cancel()
                            approve.setOnClickListener {
                                if (session.status !== current || !reviewVisible(current)) {
                                    return@setOnClickListener cancel()
                                }
                                session.approveClear(current)
                                render()
                            }
                        }
                    }, 700)
                    approve.text = "Uncheck $item"
                    "Paused · Clear the checkmark for $item? Stop cancels."
                } else {
                    "Running · Checking $item next. Touch to stop."
                }
            }
        }
        if (current is Status.Pending) schedule(current)
    }

    private fun reviewVisible(ticket: Status.Pending) =
        fullyVisible(rows.getValue(ticket.item)) && fullyVisible(approve) &&
            approve.text == "Uncheck ${ticket.item.label}"

    private fun schedule(ticket: Status.Pending) {
        handler.postDelayed({
            if (session.status === ticket) {
                session.tick(ticket)
                if (session.status === ticket && !fullyVisible(rows.getValue(ticket.item))) {
                    session.stop("Stopped. The target is not fully visible.")
                }
                if (session.status === ticket && ticket.goal == Goal.CLEAR &&
                    approve.isEnabled && !reviewVisible(ticket)) {
                    session.stop("Stopped. Check the removal prompt.")
                }
                if (session.status === ticket) schedule(ticket) else render()
            }
        }, if (ticket.goal == Goal.PACK) 1_500 else 300)
    }

    override fun cancel() {
        session.stop()
        consent.isChecked = false
        allow.isChecked = false
        render()
    }

    private fun manualCheck(item: Item) {
        val ticket = session.status as? Status.Pending ?: return
        if (ticket.goal != Goal.GUIDE || !fullyVisible(rows.getValue(item))) return cancel()
        session.observeManualCheck(ticket, item)
        render()
    }

    private inner class OwnedPanel : Panel {
        override fun environment() = environmentFor(list)

        private fun target(index: Int, item: Item): CheckBox {
            val box = list.getChildAt(index)
            check(box is CheckBox && box === rows[item] && box.isShown && box.isEnabled &&
                box.isClickable && !box.isAccessibilityDataSensitive && !box.onCheckIsTextEditor())
            check(box.text == item.label)
            return box
        }

        override fun read(): List<Row> {
            check(list.childCount == Item.entries.size)
            return Item.entries.mapIndexed { index, item -> Row(item, target(index, item).isChecked) }
        }

        override fun click(item: Item): Boolean {
            automatedClick = true
            try {
                val box = target(item.ordinal, item)
                check(fullyVisible(box))
                return box.performClick()
            } finally {
                automatedClick = false
            }
        }
    }
}
