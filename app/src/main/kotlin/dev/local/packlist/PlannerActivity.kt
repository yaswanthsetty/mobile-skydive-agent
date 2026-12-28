package dev.local.packlist

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.widget.LinearLayout
import android.widget.TextView
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class PlannerActivity : GuardedActivity() {
    private lateinit var page: LinearLayout
    private val tasks = mutableListOf<Errand>()
    private var start = initialStart()
    private var buffer = 15
    private var reviewing: Request? = null
    private var choosingBudget = false
    private var showingConnections = false
    private var fitting: TimeBudget? = null
    private var renderedPlan: TextView? = null
    private lateinit var returns: ReturnGate
    private val gateway = IntentGateway({ packageManager }, { environmentFor(page) }, ::open)
    private val handoff = Handoff(gateway, SystemClock::elapsedRealtime, Instant::now, ZoneId::systemDefault)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        returns = ReturnGate(savedInstanceState?.getInt(NEXT_REQUEST, 1) ?: 1)
        page = installPage(APP_TITLE)
        stop.setOnClickListener {
            returns.discard()
            cancel()
        }
        home()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(NEXT_REQUEST, returns.nextCode)
    }

    override fun onNewIntent(intent: Intent) {
        returns.discard()
        super.onNewIntent(intent)
    }

    override fun running() = handoff.pending != null || fitting != null

    override fun cancel() {
        // A launch consumes all authority. A subsequent result can only update a notice.
        if (reviewing != null || choosingBudget || showingConnections || running()) home("Stopped. No action pending.")
    }

    private fun reset(message: String) {
        clearSetup()
        backStop.watch(false)
        handoff.stop()
        reviewing = null
        choosingBudget = false
        showingConnections = false
        fitting = null
        renderedPlan = null
        handler.removeCallbacksAndMessages(null)
        approve.setOnClickListener(null)
        approve.visibility = View.GONE
        status.text = message
        page.removeAllViews()
        scroll.scrollTo(0, 0)
    }

    private fun row(vararg controls: View) {
        val line = LinearLayout(this)
        controls.forEach { line.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        page.addView(line)
    }

    private fun head(value: String) = page.addView(label(value, 20, true))
    private fun note(value: String) = page.addView(label(value, 15))

    private fun home(message: String = "Plan locally · No app connected") {
        reset(message)
        head("Build an outing")
        if (tasks.isEmpty()) addVoiceOption()
        note("Pick up to five stops in visit order. Times are estimates. Nothing opens without your approval.")
        val day = start.format(DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH))
        row(action(day, ink) { pickDay() }, action(start.toLocalTime().toString(), ink) { pickTime() })
        page.addView(action("Between stops · $buffer min   ↻", ink) {
            val choices = Planner.buffers
            buffer = choices[(choices.indexOf(buffer) + 1) % choices.size]
            home()
        })
        if (tasks.isNotEmpty()) {
            val plan = currentPlan()
            if (plan == null) {
                note("Choose an earlier time or another day. Keep the plan on one date without a clock change.")
            } else {
                head(plan.day)
                renderedPlan = label(plan.description, 15).also { page.addView(it) }
                note("Times in " + plan.zone.id + ". No calendar or traffic data was read.")
                page.addView(action("Review app options", green) { options(plan) })
                if (tasks.size > 1) page.addView(action("Fit to a time limit", green) { pickBudget(plan) })
            }
            page.addView(action("Undo " + tasks.last().title, ink) {
                tasks.removeAt(tasks.lastIndex)
                home()
            })
        }
        if (tasks.size < Planner.MAX_STOPS) {
            head("Add a stop")
            Errand.entries.filterNot { it in tasks }.chunked(2).forEach { pair ->
                row(*pair.map { task ->
                    action(task.title + " · " + task.minutes + "m", green) {
                        if (tasks.size < Planner.MAX_STOPS && task !in tasks) tasks.add(task)
                        home()
                    }
                }.toTypedArray())
            }
        }
        page.addView(action("Open local packing list", ink) {
            startActivity(Intent(this, MainActivity::class.java))
        })
        page.addView(action("Privacy and connections", ink) { connections() })
    }

    private fun connections() {
        reset("Local checks only")
        showingConnections = true
        backStop.watch(true)
        head("App handoffs")
        note("No standing grants. Each handoff needs approval for one app. " +
            "These are supported destinations. This page does not check which are installed.")
        Destination.entries.forEach { note(it.title + "\n" + it.pkg) }
        head("Device capabilities")
        note("Check Dayplan’s microphone permission and the Android AppFunctions service. " +
            "This does not use the microphone, open apps or request permissions.")
        val report = label("", 15)
        val check = action("Check on this device", green) {
            if (!showingConnections || !safePanel()) return@action cancel()
            val availability = ConnectionChecks.inspect(Build.VERSION.SDK_INT,
                { getSystemService(ConnectionChecks.SERVICE) != null },
                { checkSelfPermission(ConnectionChecks.EXECUTE) == PackageManager.PERMISSION_GRANTED })
            val mic = runCatching {
                if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED) "granted" else "not granted"
            }.getOrDefault("unknown")
            if (!safePanel()) return@action cancel()
            report.text = "Android API ${Build.VERSION.SDK_INT} · Microphone permission $mic.\n\n" +
                availability.explanation + " App function calls are disabled."
        }
        page.addView(check)
        page.addView(report)
        page.addView(action("Back to plan", ink) { home() })
    }

    @Suppress("DEPRECATION")
    private fun addVoiceOption() {
        val voice = Intent().setClassName(this, "$AGENT_PACKAGE.VoiceActivity")
        val flags = PackageManager.ResolveInfoFlags.of(0)
        val available = runCatching { packageManager.resolveActivity(voice, flags) != null }.getOrDefault(false)
        if (available) page.addView(action("Suggest stops by voice", ink) {
            runCatching { launchForResult(voice, ReturnGate.Source.Voice) }
                .onFailure { home("Voice preview unavailable.") }
        })
    }

    private fun pickDay() {
        DatePickerDialog(this, { _, year, month, day ->
            start = LocalDate.of(year, month + 1, day).atTime(start.toLocalTime())
            home()
        }, start.year, start.monthValue - 1, start.dayOfMonth).show()
    }

    private fun pickTime() {
        TimePickerDialog(this, { _, hour, minute ->
            start = start.withHour(hour).withMinute(minute)
            home()
        }, start.hour, start.minute, true).show()
    }

    private fun currentPlan() = try {
        Planner.plan(tasks, start, buffer, ZoneId.systemDefault())
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun pickBudget(plan: Itinerary) {
        reset("Local suggestion · No app handoff")
        choosingBudget = true
        backStop.watch(true)
        head("How much time do you have?")
        note(plan.description)
        note("Choose any stops that must stay. Times may shift. Dayplan fits as many other stops " +
            "as possible, counting gaps and favoring earlier choices on ties.")
        val required = plan.slots.associate { it.task to option("Keep " + it.task.title) }
        required.values.chunked(2).forEach { row(*it.toTypedArray()) }
        val grants = RunGrants("I consent to one local suggestion", "Allow only Dayplan ($AGENT_PACKAGE)")
        val selected = mutableSetOf<Errand>()
        fun safeChoices() = runCatching {
            choosingBudget && safePanel() && required.values.all {
                safeHierarchy(it) && it.isEnabled && it.isClickable && it.hasOnClickListeners() &&
                    it.isShown && it.isAttachedToWindow && it.rootView === window.decorView
            } && required.all { (task, box) -> box.text == "Keep " + task.title }
        }.getOrDefault(false)
        required.forEach { (task, box) ->
            // Changing the request invalidates consent, including on a programmatic edit.
            box.setOnCheckedChangeListener { _, _ -> grants.clear() }
            box.setOnClickListener {
                if (!safeChoices() || !fullyVisible(box)) return@setOnClickListener cancel()
                if (box.isChecked) selected.add(task) else selected.remove(task)
            }
        }
        page.addView(grants.consent)
        page.addView(grants.allow)
        listOf(30, 60, 90, 120, 180, 240).chunked(2).forEach { pair ->
            row(*pair.map { minutes ->
                val limit = "$minutes min"
                lateinit var choice: android.widget.Button
                choice = action(limit, green) {
                    if (!grants.consume()) {
                        status.text = "Both grants are required."
                    } else if (safeChoices() && fullyVisible(choice) && choice.text == limit &&
                        currentPlan() == plan && required.all { (task, box) -> box.isChecked == (task in selected) }) {
                        propose(TimeBudget(plan, minutes, selected))
                    } else cancel()
                }
                choice
            }.toTypedArray())
        }
        page.addView(action("Keep original plan", ink) { home() })
    }

    private fun safePanel() = runCatching { environmentFor(page).allowsAgent() }.getOrDefault(false)

    private fun propose(budget: TimeBudget) {
        val candidate = budget.suggest()
        val result = budget.validate(candidate, currentPlan())
            ?: return home(if (budget.requiredTitles.isEmpty()) "No stops fit. Plan unchanged."
                else "Required stops do not fit. Plan unchanged.")
        if (result == budget.original) return home("All stops already fit. No changes.")
        val limitLabel = "Review · ${budget.minutes} min limit"
        reset(limitLabel)
        fitting = budget
        backStop.watch(true)
        val deadline = ReviewDeadline.open(SystemClock::elapsedRealtime)
            ?: return home("Review unavailable. Plan unchanged.")
        val kept = result.slots.map { it.task }
        val removed = tasks.filterNot { it in kept }.joinToString { it.title }
        val required = if (budget.requiredTitles.isEmpty()) "" else "\n\nRequired  " + budget.requiredTitles
        val preview = result.day + "\n" + result.description + required + "\n\nLeave out  " + removed
        val details = label(preview, 16)
        page.addView(details)
        note("Only this local plan changes. Stop keeps the original.")
        val actionLabel = "Use shorter plan"
        fun valid() = fitting === budget && safePanel() && deadline.live() &&
            fullyVisible(status) && status.text == limitLabel &&
            visibleApproval(actionLabel) && fullyVisible(details) && details.text.toString() == preview
        fun watchBudget() {
            handler.postDelayed({
                if (fitting === budget) {
                    if (valid()) watchBudget() else home("Review unavailable or expired. Plan unchanged.")
                }
            }, 500)
        }
        watchBudget()
        approve.text = actionLabel
        approve.isEnabled = false
        approve.visibility = View.VISIBLE
        handler.postDelayed({
            if (fitting === budget) {
                if (!valid()) return@postDelayed home("Review unavailable or expired. Plan unchanged.")
                approve.isEnabled = true
                approve.setOnClickListener {
                    if (!approve.isEnabled || !valid() || budget.validate(candidate, currentPlan()) != result ||
                        !valid()) {
                        cancel()
                        return@setOnClickListener
                    }
                    fitting = null
                    tasks.clear()
                    tasks.addAll(kept)
                    home("Update unverified. Check your plan.")
                    verifySchedule(result)
                }
            }
        }, 700)
    }

    // A newly built TextView can have the expected text before it has any
    // visible bounds. Read it once after layout, never on a replacement page.
    private fun verifySchedule(expected: Itinerary) {
        val schedule = renderedPlan ?: return
        val tree = schedule.viewTreeObserver
        tree.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (tree.isAlive) tree.removeOnPreDrawListener(this)
                if (renderedPlan === schedule && safePanel() && currentPlan() == expected &&
                    fullyVisible(schedule) && schedule.text.toString() == expected.description) {
                    status.text = "Verified local plan."
                }
                return true
            }
        })
    }

    private fun options(plan: Itinerary) {
        reset("Choose one action")
        head(plan.day)
        note(plan.description)
        head("Draft the whole outing")
        if (plan.begin > Instant.now()) {
            for (app in Destination.calendars) {
                page.addView(action(app.title, green) { preview(Request.Draft(app, plan)) })
            }
        } else note("Choose a future start time to create a calendar draft.")
        if (Destination.search != null) {
            head("Look for a place")
            plan.slots.forEach { slot ->
                page.addView(action("Find " + slot.task.search + " in Maps", ink) {
                    preview(Request.Search(slot.task))
                })
            }
        }
        page.addView(action("Edit plan", ink) { home() })
    }

    private fun summary(request: Request): String = when (request) {
        is Request.Search -> "Search query\n" + request.task.search +
            "\n\nView  geo:0,0?q=" + Uri.encode(request.task.search) +
            "\n\nNo coordinates sent. Maps may use its own location or search history."
        is Request.Draft -> {
            val fmt = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm XXX", Locale.ENGLISH)
            val from = request.begin.atZone(request.zone).format(fmt)
            val until = request.end.atZone(request.zone).format(fmt)
            "Insert  content://com.android.calendar/events\n\nTitle\n" + request.title +
                "\n\nStart  " + from + "\nEnd    " + until +
                "\n" + request.zone.id + "\n\nDescription\n" + request.description +
                "\n\nCheck times before saving. Events may sync. If asked to sign in, " +
                "go back to keep planning locally. Check Calendar before retrying."
        }
    }

    private fun preview(request: Request) {
        reset("Review · No data sent")
        reviewing = request
        backStop.watch(true)
        val app = request.app
        head(app.title)
        val recipient = label(app.pkg, 15)
        page.addView(recipient)
        val details = label(summary(request), 16)
        page.addView(details)
        note("Dayplan checks this app only and sends the fields above once if you approve. " +
            "Control then passes to the app. Stop cancels before launch.")
        val grants = RunGrants("I consent to this one handoff", "Allow only " + app.title + " for this run")
        page.addView(grants.consent)
        page.addView(grants.allow)
        val setup = column()
        val prepare = action("Check app and review", green) {
            if (reviewing !== request || running()) return@action
            val granted = grants.consume()
            if (!granted) {
                status.text = "Both grants are required."
                return@action
            }
            val ticket = handoff.prepare(request, granted, setOf(app.pkg))
            if (ticket == null) {
                home("Stopped. App unavailable, unsupported, or safety check failed.")
                return@action
            }
            clearSetup()
            grants.consent.visibility = View.GONE
            grants.allow.visibility = View.GONE
            setup.visibility = View.GONE
            val component = app.pkg + "\n" + ticket.target.activity
            recipient.text = component
            status.text = "Ready for approval · Touch elsewhere to stop"
            scroll.scrollTo(0, 0)
            val actionLabel = "Open " + app.title + " once"
            approve.text = actionLabel
            approve.isEnabled = false
            approve.visibility = View.VISIBLE
            // isShown also holds for content outside the scroll viewport.
            fun completePreview() = reviewing === request &&
                visibleApproval(actionLabel) &&
                fullyVisible(recipient) && recipient.text.toString() == component &&
                fullyVisible(details) && details.text.toString() == summary(request)
            handler.postDelayed({
                if (handoff.pending === ticket) {
                    handoff.poll(ticket)
                    if (handoff.pending !== ticket || !completePreview()) return@postDelayed refusePreview()
                    approve.isEnabled = true
                    approve.setOnClickListener {
                        fun visible() = approve.isEnabled && completePreview()
                        val result = if (visible()) handoff.dispatchOnce(ticket, request, ::visible)
                            else Handoff.Dispatch.BLOCKED
                        home(when (result) {
                            Handoff.Dispatch.BLOCKED -> "Stopped. Could not verify this handoff."
                            Handoff.Dispatch.LAUNCH_RETURNED ->
                                "Launch requested for " + app.title + ". Outcome unverified."
                            Handoff.Dispatch.UNCERTAIN ->
                                "Handoff unverified. Check " + app.title + " before trying again."
                        })
                    }
                }
            }, 700)
            watch(ticket, ::completePreview)
        }
        setup.addView(prepare)
        setup.addView(action("Cancel", ink) { cancel() })
        page.addView(setup)
    }

    private fun refusePreview() = home("Stopped. Full preview unavailable. No data sent.")

    private fun watch(ticket: Handoff.Ticket, completePreview: () -> Boolean) {
        handler.postDelayed({
            if (handoff.pending === ticket) {
                handoff.poll(ticket)
                when {
                    handoff.pending !== ticket -> home("Stopped. Review expired or screen changed.")
                    !completePreview() -> refusePreview()
                    else -> watch(ticket, completePreview)
                }
            }
        }, 500)
    }

    private fun open(intent: Intent, destination: Destination) {
        launchForResult(intent, ReturnGate.Source.External(destination))
    }

    @Suppress("DEPRECATION")
    private fun launchForResult(intent: Intent, source: ReturnGate.Source) {
        val code = returns.reserve(source)
        try {
            // Platform activity results avoid an AndroidX dependency. Never follow a returned intent.
            startActivityForResult(intent, code)
        } catch (failure: Exception) {
            returns.take(code)
            throw failure
        }
    }

    @Deprecated("Framework callback for the platform activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val source = returns.take(requestCode) ?: return
        if (source == ReturnGate.Source.Voice) {
            if (resultCode != RESULT_OK || tasks.isNotEmpty() || reviewing != null || running() ||
                showingConnections || choosingBudget) return
            val proposal = runCatching {
                val ids = checkNotNull(data?.getIntArrayExtra("stops"))
                require(ids.size in 1..Planner.MAX_STOPS && ids.distinct().size == ids.size)
                ids.map { Errand.entries[it] }
            }.getOrNull() ?: return
            tasks.addAll(proposal)
            home("Suggested stops · Check the plan before use.")
            return
        }
        val app = (source as ReturnGate.Source.External).app
        val result = try {
            if (app == Destination.search || resultCode != RESULT_OK) Receipt.UNVERIFIED
            else Receipt.classify(app, true, data?.dataString)
        } catch (_: Exception) {
            Receipt.UNVERIFIED
        }
        val message = when {
            result == Receipt.INSERT_REPORTED -> "Calendar reported a new event. Check its details in Calendar."
            app == Destination.search -> "Maps returned. Search results unverified."
            else -> "Save unverified. Check Calendar before trying again."
        }
        home(message)
    }

    private companion object {
        const val NEXT_REQUEST = "dayplan.nextRequestCode"
    }
}
