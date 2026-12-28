package dev.local.packlist

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private class Device : Gateway {
    var elapsed = 100L
    var wall = Instant.parse("2026-12-26T07:00:00Z")
    var zone = ZoneId.of("UTC")
    var env = Environment(AGENT_PACKAGE, true, true, false, true)
    val flow = Handoff(this, { elapsed }, { wall }, { zone })
    val morning = LocalDateTime.of(2026, 12, 26, 9, 0)
    val stops = listOf(Errand.COFFEE, Errand.STUDY, Errand.WALK)
    val plan = Planner.plan(stops, morning, 15, zone)
    val draft = Request.Draft(Destination.GOOGLE, plan)
    val map = Request.Search(Errand.STUDY)
    var handler: HandlerId? = HandlerId(draft.app.pkg, "Editor", 10002, 33, "signer")
    var queries = 0
    var launches = 0
    var onLaunch: () -> Unit = {}
    var onStage: () -> Unit = {}
    var onResolve: () -> Unit = {}
    override fun environment() = env
    override fun resolve(request: Request): HandlerId? {
        queries++
        onResolve()
        return handler
    }
    override fun stage(request: Request, target: HandlerId): () -> Unit {
        check(target == handler && target.pkg == request.app.pkg)
        onStage()
        return {
            launches++
            onLaunch()
        }
    }
    fun prepare(req: Request = draft) = checkNotNull(flow.prepare(req, true, setOf(req.app.pkg)))
}

// Successful synthetic reviews keep the exact preview visible unless a case
// explicitly exercises a visibility change.
private fun Handoff.approve(ticket: Handoff.Ticket, displayed: Request, visible: () -> Boolean = { true }) =
    dispatchOnce(ticket, displayed, visible) == Handoff.Dispatch.LAUNCH_RETURNED

private fun invalid(block: () -> Unit) {
    check(runCatching(block).exceptionOrNull() is IllegalArgumentException)
}

fun main() {
    var count = 0
    fun test(name: String, run: Device.() -> Unit) {
        Device().run()
        count++
        println("PASS  " + name)
    }
    test("stage failure is blocked, launch failure or interruption is uncertain and cannot retry") {
        onStage = { error("staging failed") }
        check(flow.dispatchOnce(prepare(), draft) { true } == Handoff.Dispatch.BLOCKED && launches == 0)
        onStage = {}
        for (interrupt in listOf<() -> Unit>({ error("launch failed") }, { flow.stop() })) {
            onLaunch = interrupt
            val ticket = prepare()
            check(flow.dispatchOnce(ticket, draft) { true } == Handoff.Dispatch.UNCERTAIN)
            check(flow.dispatchOnce(ticket, draft) { true } == Handoff.Dispatch.BLOCKED)
            check(flow.pending == null)
        }
        check(launches == 2)
    }
    test("clock faults cannot extend or reopen a handoff review") {
        val first = prepare()
        elapsed += 500
        flow.poll(first)
        elapsed--
        check(flow.dispatchOnce(first, draft) { true } == Handoff.Dispatch.BLOCKED)
        val second = prepare()
        onStage = { elapsed-- }
        check(!flow.approve(second, draft))
        elapsed = -1
        check(flow.prepare(draft, true, setOf(draft.app.pkg)) == null)
        val broken = Handoff(this, { error("clock unavailable") }, { wall }, { zone })
        check(broken.prepare(draft, true, setOf(draft.app.pkg)) == null)
        check(launches == 0)
    }
    test("final dispatch rejects cancellation or expiry while staging the intent") {
        val first = prepare()
        onStage = { flow.stop() }
        check(!flow.approve(first, draft) && launches == 0 && flow.pending == null)
        val second = prepare()
        onStage = { elapsed += TIME_LIMIT_MS }
        check(!flow.approve(second, draft) && launches == 0 && flow.pending == null)
    }
    test("final dispatch rejects invisible or interrupted review and staging failure") {
        check(!flow.approve(prepare(), draft) { false })
        check(!flow.approve(prepare(), draft) { flow.stop(); true })
        check(!flow.approve(prepare(), draft) { error("detached") })
        onStage = { error("invalid message") }
        check(!flow.approve(prepare(), draft) && launches == 0 && flow.pending == null)
    }
    test("final dispatch rejects protection, changed clock and stale event") {
        val first = prepare()
        onStage = { env = env.copy(protectedWindow = true) }
        check(!flow.approve(first, draft))
        env = env.copy(protectedWindow = false)
        onStage = { zone = ZoneId.of("Asia/Kolkata") }
        check(!flow.approve(prepare(), draft))
        zone = draft.zone
        onStage = { wall = draft.begin }
        check(!flow.approve(prepare(), draft) && launches == 0 && flow.pending == null)
    }
    test("only the three ordinary approved packages are compiled in") {
        check(AGENT_PACKAGE == "dev.local.packlist" && APP_TITLE == "Dayplan")
        check(Destination.entries.map { it.pkg } == listOf(
            "com.google.android.apps.maps", "com.google.android.calendar", "com.samsung.android.calendar"))
        check(Destination.search == Destination.MAPS)
        check(Destination.calendars == listOf(Destination.GOOGLE, Destination.SAMSUNG))
    }
    test("ordered stops, transition time, draft and search projection") {
        check(plan.description == "09:00–09:30  Coffee\n09:45–10:45  Study\n11:00–11:30  Walk")
        check(draft.title == "Coffee → Study → Walk")
        check(draft.end == Instant.parse("2026-12-26T11:30:00Z"))
        check(map.task.search == "libraries")
        invalid { Request.Draft(Destination.MAPS, plan) }
    }
    test("empty, duplicate, too many, invalid buffer and overnight plans") {
        for (tasks in listOf(emptyList(), stops + stops.first(), Errand.entries)) {
            invalid { Planner.plan(tasks, morning, 0, zone) }
        }
        invalid { Planner.plan(stops, morning, -1, zone) }
        invalid { Planner.plan(stops, morning.withHour(23), 0, zone) }
    }
    test("DST gap, fold and crossing refuse silent normalization") {
        zone = ZoneId.of("America/New_York")
        for (local in listOf("2026-03-08T02:30", "2026-11-01T01:30", "2026-03-08T01:30")) {
            invalid { Planner.plan(listOf(Errand.HIKE), LocalDateTime.parse(local), 0, zone) }
        }
    }
    test("late starts roll to tomorrow") {
        check(Planner.suggestStart(Instant.parse("2026-12-25T23:59:00Z"), zone) == morning)
    }
    test("no lookup without consent and an exact allowed package") {
        check(flow.prepare(draft, false, setOf(draft.app.pkg)) == null)
        for (apps in listOf(emptySet(), setOf("bank"), setOf(draft.app.pkg, map.app.pkg))) {
            check(flow.prepare(draft, true, apps) == null)
        }
        check(queries == 0)
    }
    test("no lookup on unsafe surfaces") {
        for (unsafe in listOf(env.copy(unlocked = false), env.copy(owner = "other"),
            env.copy(foreground = false), env.copy(protectedWindow = true), env.copy(safePanel = false))) {
            env = unsafe
            check(flow.prepare(draft, true, setOf(draft.app.pkg)) == null)
        }
        check(queries == 0)
    }
    test("stop during initial lookup cannot resurrect a review") {
        onResolve = { flow.stop() }
        check(flow.prepare(draft, true, setOf(draft.app.pkg)) == null)
        check(flow.pending == null && launches == 0)
    }
    test("approval is consumed before a second lookup can reenter it") {
        val ticket = prepare()
        var replayed = false
        onResolve = {
            onResolve = {}
            replayed = flow.approve(ticket, draft)
        }
        check(flow.approve(ticket, draft))
        check(!replayed && queries == 2 && launches == 1 && flow.pending == null)
    }
    test("stop during approval lookup prevents launch") {
        val ticket = prepare()
        onResolve = { flow.stop() }
        check(!flow.approve(ticket, draft))
        check(launches == 0 && flow.pending == null)
    }
    test("unprintable activity names and invalid installation metadata fail closed") {
        val good = checkNotNull(handler)
        for (bad in listOf(good.copy(activity = "Editor\nOther"), good.copy(activity = "\u202eEditor"),
            good.copy(activity = "  "), good.copy(uid = -1), good.copy(updated = 0), good.copy(signer = ""))) {
            handler = bad
            check(flow.prepare(draft, true, setOf(draft.app.pkg)) == null)
        }
        check(flow.pending == null && launches == 0)
    }
    test("failed resolution, substituted app, changed install or handler") {
        val good = handler!!
        for (bad in listOf(null, good.copy(pkg = "bank"), good.copy(activity = "Other"),
            good.copy(signer = "changed"), good.copy(updated = 34), good.copy(uid = 444))) {
            handler = good
            val ticket = prepare()
            handler = bad
            check(!flow.approve(ticket, draft) && flow.pending == null)
        }
        check(launches == 0)
    }
    test("explicit one-shot approval for each supported destination") {
        for (req in listOf(draft, map, Request.Draft(Destination.SAMSUNG, plan))) {
            handler = handler!!.copy(pkg = req.app.pkg)
            val ticket = prepare(req)
            onLaunch = { check(!flow.approve(ticket, req)) }
            check(flow.approve(ticket, req) && !flow.approve(ticket, req))
        }
        check(launches == 3)
    }
    test("stop, stale callbacks and changed payload") {
        val old = prepare()
        flow.stop()
        val current = prepare()
        check(!flow.approve(old, draft) && flow.pending === current)
        check(!flow.approve(current, Request.Draft(draft.app, Planner.plan(stops, morning, 10, zone))))
        check(flow.pending == null && launches == 0)
    }
    test("deadline, timezone and start time revalidated") {
        var ticket = prepare()
        elapsed += TIME_LIMIT_MS
        check(!flow.approve(ticket, draft))
        ticket = prepare()
        zone = ZoneId.of("Asia/Kolkata")
        check(!flow.approve(ticket, draft))
        zone = plan.zone
        ticket = prepare()
        wall = draft.begin
        check(!flow.approve(ticket, draft) && launches == 0)
    }
    test("screen lock during lookup or review") {
        val first = prepare()
        env = env.copy(unlocked = false)
        flow.poll(first)
        check(flow.pending == null)
        env = env.copy(unlocked = true)
        val second = prepare()
        onResolve = { env = env.copy(unlocked = false) }
        check(!flow.approve(second, draft) && launches == 0)
    }
    test("lookup and launch errors fail closed without retry") {
        val ticket = prepare()
        onLaunch = { error("denied") }
        check(!flow.approve(ticket, draft) && !flow.approve(ticket, draft))
        onResolve = { error("missing") }
        check(flow.prepare(draft, true, setOf(draft.app.pkg)) == null && launches == 1)
    }
    test("broken or unrelated results never confirm an event") {
        val good = "content://com.android.calendar/events/12"
        check(Receipt.classify(Destination.GOOGLE, true, good) == Receipt.INSERT_REPORTED)
        check(Receipt.classify(Destination.MAPS, true, good) == Receipt.UNVERIFIED)
        check(Receipt.classify(Destination.GOOGLE, false, good) == Receipt.UNVERIFIED)
        for (bad in listOf(null, "", good + "?other=1", "content://other/events/1", good + "/x")) {
            check(Receipt.classify(Destination.SAMSUNG, true, bad) == Receipt.UNVERIFIED)
        }
    }
    test("results require a live single-use code and cannot cross channels") {
        val gate = ReturnGate()
        val calendar = ReturnGate.Source.External(Destination.GOOGLE)
        val first = gate.reserve(calendar)
        check(runCatching { gate.reserve(ReturnGate.Source.Voice) }.isFailure)
        check(gate.take(first + 1) == null)
        check(gate.take(first) == calendar && gate.take(first) == null)
        val second = gate.reserve(ReturnGate.Source.Voice)
        check(second != first && gate.take(first) == null)
        check(gate.take(second) == ReturnGate.Source.Voice && gate.take(second) == null)
    }
    test("Stop, reconstruction and code exhaustion reject stale returns") {
        val gate = ReturnGate()
        val old = gate.reserve(ReturnGate.Source.Voice)
        gate.discard()
        check(gate.take(old) == null)
        val pending = gate.reserve(ReturnGate.Source.External(Destination.SAMSUNG))
        val recreated = ReturnGate(gate.nextCode)
        check(recreated.take(pending) == null)
        val fresh = recreated.reserve(ReturnGate.Source.Voice)
        check(recreated.take(pending) == null && recreated.take(fresh) == ReturnGate.Source.Voice)
        val last = ReturnGate(65535)
        check(last.reserve(ReturnGate.Source.Voice) == 65535)
        last.discard()
        check(runCatching { last.reserve(ReturnGate.Source.Voice) }.isFailure)
    }
    test("calendar event IDs must be canonical positive signed longs") {
        val prefix = "content://com.android.calendar/events/"
        check(Receipt.classify(Destination.GOOGLE, true, prefix + Long.MAX_VALUE) == Receipt.INSERT_REPORTED)
        for (id in listOf("9223372036854775808", "9999999999999999999", "01", "1\n", "+2", "0", "١", "%31")) {
            check(Receipt.classify(Destination.GOOGLE, true, prefix + id) == Receipt.UNVERIFIED)
        }
    }
    test("fit maximizes stop count, accounts for gaps and preserves priorities") {
        fun fit(minutes: Int): List<Errand>? {
            val budget = TimeBudget(plan, minutes)
            return budget.validate(budget.suggest(), plan)?.slots?.map { it.task }
        }
        check(fit(29) == null)
        check(fit(74) == listOf(Errand.COFFEE))
        check(fit(75) == listOf(Errand.COFFEE, Errand.WALK))
        check(fit(105) == listOf(Errand.COFFEE, Errand.STUDY))
        check(fit(150) == stops)
    }
    test("required stops override the larger optional subset and stay bound to the review") {
        val selected = mutableSetOf(Errand.STUDY)
        val fit = TimeBudget(plan, 90, selected)
        selected.clear()
        check(fit.requiredTitles == "Study")
        check(fit.validate(fit.suggest(), plan)?.description == "09:00–10:00  Study")
        val dropped = TimeBudget(plan, 90).suggest()
        check(dropped != null && fit.validate(dropped, plan) == null)
        check(fit.validate(fit.suggest(), Planner.plan(stops, morning.plusHours(1), 15, zone)) == null)
        check(queries == 0 && launches == 0)
    }
    test("required stops count travel time and reject impossible or foreign selections") {
        val both = setOf(Errand.WALK, Errand.STUDY)
        val exact = TimeBudget(plan, 105, both)
        check(exact.requiredTitles == "Study, Walk")
        check(exact.validate(exact.suggest(), plan)?.title == "Study → Walk")
        val short = TimeBudget(plan, 104, both)
        check(short.suggest() == null && short.validate(exact.suggest(), plan) == null)
        check(TimeBudget(plan, 30, setOf(Errand.STUDY)).suggest() == null)
        invalid { TimeBudget(plan, 90, setOf(Errand.HIKE)) }
    }
    test("all required subsets of five stops respect the minimum duration") {
        val five = Errand.entries.take(5)
        val longPlan = Planner.plan(five, morning, 10, zone)
        for (mask in 1..31) {
            val must = five.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
            val minimum = must.sumOf { it.minutes } + 10 * (must.size - 1)
            val exact = TimeBudget(longPlan, minimum, must.toSet())
            check(exact.validate(exact.suggest(), longPlan)?.slots?.map { it.task } == must)
            check(TimeBudget(longPlan, minimum - 1, must.toSet()).suggest() == null)
        }
    }
    test("proposals reject refusal, extra keys, new stops, reordering and stale schedules") {
        val budget = TimeBudget(plan, 90)
        val valid = budget.suggest()!!
        check(budget.validate(valid, Planner.plan(stops, morning, 10, zone)) == null)
        for (bad in listOf(null, valid.copy(complete = false), valid.copy(refused = true),
            valid.copy(fields = valid.fields + ("action" to "launch")), valid.copy(fields = emptyMap()))) {
            check(budget.validate(bad, plan) == null)
        }
        for (value in listOf("COFFEE", listOf(1), listOf("WALK","COFFEE"), listOf("COFFEE","COFFEE"),
            listOf("FUEL"), listOf("COFFEE","STUDY"), emptyList<String>())) {
            check(budget.validate(valid.copy(fields = mapOf("stops" to value)), plan) == null)
        }
    }
    test("local phrase to shorter plan to single reviewed calendar draft") {
        val spoken = LocalCommands.stops("coffee then study then walk")!!
        val original = Planner.plan(spoken, morning, 15, zone)
        val fit = TimeBudget(original, 90)
        val reduced = fit.validate(fit.suggest(), original)!!
        val updated = Request.Draft(Destination.GOOGLE, reduced)
        check(updated.title == "Coffee → Walk" && updated.end == Instant.parse("2026-12-26T10:15:00Z"))
        check(!flow.approve(prepare(), updated) && launches == 0)
        val review = prepare(updated)
        check(launches == 0 && flow.approve(review, updated))
        check(Receipt.classify(updated.app, true, null) == Receipt.UNVERIFIED)
        check(flow.pending == null && launches == 1)
    }
    println("$count planner tests passed")
}
