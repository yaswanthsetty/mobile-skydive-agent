package dev.local.mobileagent

import dev.local.mobileagent.core.*
import dev.local.mobileagent.actions.*
import dev.local.mobileagent.perception.*
import dev.local.mobileagent.reasoning.*
import dev.local.mobileagent.runtime.*

private class Fixture(planner: ProposalProvider? = null) : OwnedSurfaceProvider {
    var time = 10L
    var clockFault = false
    var version = 1L
    var origin = Identity()
    var safe = WindowState(OWNER, OWNER, true, true, true, true, Protection.CLEAR, true)
    var nodes = listOf(
        ScreenNode(NodeId.HIGHLIGHT, Identity(), Role.SWITCH, true, true, true, false,
            Bounds(10, 10, 200, 60), false, true, false),
        ScreenNode(NodeId.REFERENCE, Identity(), Role.LABEL, true, true, false, null,
            Bounds(10, 60, 200, 100), false, true, false))
    var reads = 0
    var clicks = 0
    var onRead: () -> Unit = {}
    var onClick: () -> ActionOutcome = {
        edit { copy(checked = true) }
        version++
        ActionOutcome.LOCAL
    }
    var answer: Proposal = Proposal.Step(Action.Click(NodeId.HIGHLIGHT))
    var caps = Capabilities(true)
    var cached: ScreenSnapshot? = null
    val app = AgentController(this, planner ?: ProposalProvider { _, _, _, _ -> answer },
        ActionDispatcher(ActionRegistry { clicks++; onClick() }), CapabilityProbe { caps },
        { if (clockFault) error("unavailable") else time })
    override fun window() = safe
    override fun observe(): ScreenSnapshot {
        reads++
        val result = cached ?: ScreenSnapshot(Source.OWNED, origin, SourceRevision(version), Screen.TEST_PANEL, safe, nodes)
        onRead()
        return result
    }
    fun edit(change: ScreenNode.() -> ScreenNode) { nodes = listOf(nodes.first().change()) + nodes.drop(1) }
    fun grants() { app.consent(); app.allow(setOf(OWNER)) }
    fun prepare() = app.prepare(UserRequest.ENABLE_HIGHLIGHT)
    fun arm(): Ticket {
        grants()
        prepare()
        return checkNotNull(app.pending)
    }
    fun approve(t: Ticket) = app.approve(t) { it.disclosure == "Turn on Highlight · Local test panel\ndev.local.mobileagent" }
    fun done(t: Ticket?, outcome: ActionResult = ActionResult.STOPPED, count: Int = 0) {
        val before = reads
        if (t != null) { approve(t); app.afterLayout(t); app.poll(t.run) }
        check(reads == before && !app.active && app.pending == null && app.result == outcome && clicks == count)
    }
}

fun main() {
    var count = 0
    fun test(name: String, run: Fixture.() -> Unit) {
        try { Fixture().run(); count++ } catch (e: Throwable) { throw AssertionError(name, e) }
    }
    test("no consent") { app.allow(setOf(OWNER)); prepare(); done(null); check(reads == 0) }
    test("no grant") { app.consent(); prepare(); done(null); check(reads == 0) }
    for (bad in listOf(emptySet(), setOf("other"), setOf(OWNER, "other"))) test("grant $bad") {
        app.consent(); app.allow(bad); prepare(); done(null); check(reads == 0)
    }
    val unsafe = listOf<Pair<String, Fixture.() -> Unit>>(
        "owner" to { safe = safe.copy(owner = "other") },
        "package" to { safe = safe.copy(packageName = "other") },
        "focus" to { safe = safe.copy(focused = false) },
        "background" to { safe = safe.copy(foreground = false) },
        "split" to { safe = safe.copy(supported = false) },
        "lock" to { safe = safe.copy(unlocked = false) },
        "Stop hidden" to { safe = safe.copy(stopAvailable = false) },
        "secure" to { safe = safe.copy(protection = Protection.SECURE) },
        "unknown" to { safe = safe.copy(protection = Protection.UNKNOWN) },
        "sensitive" to { edit { copy(sensitive = true) } },
        "missing" to { nodes = nodes.drop(1) },
        "duplicate" to { nodes = nodes + nodes.first() },
        "identity collision" to { edit { copy(identity = nodes.last().identity) } },
        "disabled" to { edit { copy(enabled = false) } },
        "hidden" to { edit { copy(visible = false) } },
        "inaccessible" to { edit { copy(accessible = false) } },
        "clipped" to { edit { copy(clipped = true) } },
        "role" to { edit { copy(role = Role.LABEL) } },
        "bounds" to { edit { copy(bounds = Bounds(0,0,0,0)) } },
        "no click" to { edit { copy(clickable = false) } },
        "thermal" to { caps = caps.copy(heat = Thermal.SEVERE) },
        "clock" to { clockFault = true },
        "negative" to { time = -1 }
    )
    val changes = listOf<Pair<String, Fixture.() -> Unit>>(
        "source lookalike" to { origin = Identity() },
        "node lookalike" to { edit { copy(identity = Identity()) } },
        "revision changed" to { version++ },
        "deadline" to { time += TIME_LIMIT_MS },
        "stop reading" to { onRead = { app.stop() } },
        "other changed" to { nodes = listOf(nodes.first(), nodes.last().copy(identity = Identity())) }
    )
    for ((name, change) in unsafe) test("start $name") { change(); grants(); prepare(); done(null) }
    for ((name, change) in unsafe + changes) {
        test("approval $name") { val t = arm(); change(); approve(t); done(t) }
        test("result $name") {
            val t = arm(); approve(t); change(); app.afterLayout(t); done(t, ActionResult.UNVERIFIED, 1)
        }
    }
    test("expiry during setup") { app.consent(); time += TIME_LIMIT_MS; app.allow(setOf(OWNER)); done(null) }
    test("independent deadlines") {
        app.consent(); time += TIME_LIMIT_MS - 1; app.allow(setOf(OWNER)); prepare()
        val t = checkNotNull(app.pending)
        time += TIME_LIMIT_MS - 1
        app.afterLayout(t)
        approve(t); approve(t)
        check(app.active && app.result == null && clicks == 1)
        val before = reads
        app.afterLayout(t)
        check(reads > before)
        done(t, ActionResult.VERIFIED_LOCAL, 1)
    }
    test("clock rollback") { val t = arm(); time += 50; app.poll(); time--; approve(t); done(t) }
    test("stop on first read") { onRead = { app.stop() }; grants(); prepare(); done(null) }
    test("stop during approval") { val t = arm(); app.approve(t) { app.stop(); true }; done(t) }
    test("changed payload") { val t = arm(); app.approve(t) { false }; done(t) }
    test("stale ticket") {
        val old = arm(); app.stop()
        val fresh = arm(); approve(old); app.afterLayout(old); app.poll(old.run)
        check(app.pending === fresh && clicks == 0)
        approve(fresh); app.afterLayout(fresh); done(fresh, ActionResult.VERIFIED_LOCAL, 1)
    }
    test("setup reset") { app.consent(); app.stop(); app.allow(setOf(OWNER)); prepare(); done(null) }
    for (fault in listOf("stop", "throw", "noop", "uncertain", "nested", "changed twice")) test(fault) {
        val t = arm()
        onClick = {
            when (fault) {
                "stop" -> app.stop()
                "throw" -> error("failed")
                "uncertain" -> Unit
                "nested" -> app.afterLayout(t)
                "changed twice" -> { edit { copy(checked = true) }; version += 2 }
            }
            if (fault == "uncertain") ActionOutcome.UNCERTAIN else ActionOutcome.LOCAL
        }
        approve(t); app.afterLayout(t); done(t, ActionResult.UNVERIFIED, 1)
    }
    test("external return proves nothing") {
        onClick = { ActionOutcome.EXTERNAL_DISPATCHED }
        val t = arm(); approve(t); done(t, ActionResult.EXTERNAL_DISPATCHED, 1)
        val fresh = arm(); approve(fresh)
        app.returned(t.run); done(fresh, ActionResult.EXTERNAL_DISPATCHED, 2)
        app.returned(fresh.run); done(fresh, ActionResult.EXTERNAL_RESULT_UNVERIFIED, 2)
    }
    for (action in listOf(Action.Click(NodeId.REFERENCE), Action.Read(NodeId.HIGHLIGHT), Action.Back,
        Action.Open(AdapterId.OWNED), Action.Scroll(Direction.FORWARD),
        Action.Registered(Operation.ENABLE_HIGHLIGHT))) test("unknown action $action") {
        answer = Proposal.Step(action); grants(); prepare(); done(null)
        check(ActionRegistry { error("unexpected") }.resolve(action) == null)
    }
    for (field in listOf("package", "recipient", "permission", "approval", "action", "extra")) test(field) {
        answer = ProposalValidator.decode(mapOf("operation" to "enable_highlight", field to "other"))
        grants(); prepare(); done(null)
    }
    for (input in listOf(null, emptyMap(), mapOf("operation" to "send"), mapOf("operation" to "")))
        test("malformed") { answer = ProposalValidator.decode(input); grants(); prepare(); done(null) }
    test("immutable nodes") {
        val source = observe()
        check(runCatching { (source.nodes as MutableList).clear() }.isFailure)
    }
    test("reused snapshot") {
        cached = observe()
        grants(); prepare(); done(null)
    }
    test("change during final disclosure check") {
        val t = arm()
        var views = 0
        app.approve(t) { if (++views == 2) version++; true }
        done(t)
    }
    test("production planner and registry") {
        with(Fixture(LocalProposalProvider)) {
            val t = arm()
            approve(t)
            check(app.active && app.result == null && clicks == 1)
            app.afterLayout(t)
            done(t, ActionResult.VERIFIED_LOCAL, 1)
        }
    }
    test("bounded clarification") {
        with(Fixture(LocalProposalProvider)) {
            grants(); app.prepare(UserRequest.UNSPECIFIED); done(null)
        }
    }
    test("injected model cannot broaden the request or outlive capability loss") {
        var calls = 0
        var response: Proposal = Proposal.Step(Action.Open(AdapterId.OWNED))
        val model = object : ModelProvider {
            override fun propose(request: UserRequest, snapshot: ScreenSnapshot, schema: TaskSchema,
                                 capabilities: Capabilities): Proposal {
                calls++
                return response
            }
        }
        with(Fixture(model)) {
            grants(); prepare(); done(null)
            check(calls == 0 && reads == 0)
            caps = caps.copy(memory = Memory.NORMAL, heat = Thermal.NORMAL, model = true)
            grants(); prepare(); done(null)
            check(calls == 1)
            response = ProposalValidator.decode(mapOf("operation" to "enable_highlight", "package" to "other"))
            grants(); prepare(); done(null)
            response = ProposalValidator.decode(mapOf("operation" to "enable_highlight"))
            val t = arm()
            caps = caps.copy(model = false)
            approve(t); done(t)
        }
    }
    println("PASS $count local controller, proposal, approval and verification cases")
    checkRuntime()
    checkDraft()
}
