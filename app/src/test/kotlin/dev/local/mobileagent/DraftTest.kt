package dev.local.mobileagent

import dev.local.mobileagent.actions.*
import dev.local.mobileagent.core.*
import dev.local.mobileagent.perception.*
import dev.local.mobileagent.reasoning.*
import dev.local.mobileagent.runtime.*
import java.time.LocalDateTime

private val sample = TimeBlock(Purpose.STUDY, LocalDateTime.of(2028, 2, 29, 23, 45), Length.HALF)
private const val EXPECTED = "Study · 30 min · UTC\nFrom 2028-02-29 23:45\nUntil 2028-03-01 00:15"

private class DraftFixture : OwnedSurfaceProvider {
    var time = 100L
    var revision = 0L
    var fields: TimeBlock? = sample
    var draft: TimeBlock? = null
    var identity = Identity()
    var state = WindowState(OWNER, OWNER, true, true, true, true, Protection.CLEAR, true)
    var nodes = listOf(NodeId.FIELDS, NodeId.DRAFT).mapIndexed { i, id ->
        ScreenNode(id, Identity(), Role.LABEL, true, true, false, null,
            Bounds(0, i * 50, 240, i * 50 + 50), false, true, false)
    }
    var reads = 0
    var writes = 0
    var plan: ProposalProvider = LocalProposalProvider
    var onWrite: () -> ActionOutcome = { ActionOutcome.LOCAL }
    val registry = ActionRegistry.forDraft { block ->
        check(block == sample)
        writes++
        draft = block
        revision++
        onWrite()
    }
    val app = AgentController(this, ProposalProvider { request, snapshot, schema, caps ->
        check(schema == TaskSchema.ONE_LOCAL_DRAFT)
        plan.propose(request, snapshot, schema, caps)
    }, ActionDispatcher(registry), CapabilityProbe { Capabilities(true) }, { time })

    override fun window() = state
    override fun observe(): ScreenSnapshot {
        reads++
        return ScreenSnapshot(Source.OWNED, identity, SourceRevision(revision), Screen.TIME_BLOCK,
            state, nodes, fields, draft)
    }

    fun grant() { app.consent(); app.allow(setOf(OWNER)) }
    fun prepare() = app.prepare(UserRequest.CREATE_DRAFT)
    fun arm(): Ticket { grant(); prepare(); return checkNotNull(app.pending) }
    fun approve(t: Ticket) = app.approve(t) {
        it.disclosure == "Create in-memory draft\ndev.local.mobileagent\n$EXPECTED"
    }
    fun finished(result: ActionResult, count: Int, ticket: Ticket? = null) {
        val before = reads
        if (ticket != null) { approve(ticket); app.afterLayout(ticket); app.poll(ticket.run) }
        check(reads == before && !app.active && app.pending == null && app.result == result && writes == count)
    }
}

fun checkDraft() {
    var count = 0
    fun test(name: String, body: DraftFixture.() -> Unit) {
        try { DraftFixture().body(); count++ } catch (e: Throwable) { throw AssertionError(name, e) }
    }
    test("canonical and strict receipt") {
        check(sample.receipt == "Local draft\n$EXPECTED" && TimeBlock.readReceipt(sample.receipt) == sample)
        for (bad in listOf("", sample.receipt + " ", sample.receipt.replace("00:15", "00:30"),
            sample.receipt.replace("2028", "2027"), sample.receipt.replace("UTC", "PST"),
            sample.receipt.replace("Study", "Other"), sample.receipt.replace("30 min", "0 min")))
            check(TimeBlock.readReceipt(bad) == null)
        for (bad in listOf(sample.start.withYear(1999), sample.start.withYear(2100),
            sample.start.withMinute(1), sample.start.withSecond(1), sample.start.withNano(1)))
            check(runCatching { sample.copy(start = bad) }.isFailure)
        for (purpose in Purpose.entries) for (length in Length.entries) {
            val block = TimeBlock(purpose, LocalDateTime.of(2099, 12, 31, 23, 45), length)
            check(TimeBlock.readReceipt(block.receipt) == block)
        }
    }
    test("before consent") { app.allow(setOf(OWNER)); prepare(); check(reads == 0); finished(ActionResult.STOPPED, 0) }
    test("extra package") { app.consent(); app.allow(setOf(OWNER, "other")); prepare()
        check(reads == 0); finished(ActionResult.STOPPED, 0) }
    test("existing draft") { draft = sample; grant(); prepare(); finished(ActionResult.STOPPED, 0) }
    test("wrong screen") { grant(); app.prepare(UserRequest.ENABLE_HIGHLIGHT); finished(ActionResult.STOPPED, 0) }
    test("closed registry") {
        check(registry.resolve(Action.Click(NodeId.HIGHLIGHT)) == null)
        check(ActionRegistry { error("wrong adapter") }.resolve(Action.CreateDraft(sample)) == null)
    }
    for (bad in listOf(Action.CreateDraft(sample.copy(purpose = Purpose.FOCUS)),
        Action.CreateDraft(sample.copy(start = sample.start.plusDays(1))),
        Action.CreateDraft(sample.copy(length = Length.HOUR)), Action.Click(NodeId.HIGHLIGHT), Action.Back))
        test("mismatched proposal") {
            plan = ProposalProvider { _, _, _, _ -> Proposal.Step(bad) }
            grant(); prepare(); finished(ActionResult.STOPPED, 0)
        }
    test("independent clocks and exactly one write") {
        grant(); time += TIME_LIMIT_MS - 1; prepare()
        val t = checkNotNull(app.pending)
        time += TIME_LIMIT_MS - 1
        approve(t); approve(t)
        check(app.active && app.result == null && writes == 1)
        val before = reads
        app.afterLayout(t)
        check(reads == before + 1)
        finished(ActionResult.VERIFIED_LOCAL, 1, t)
    }
    test("expired setup") { grant(); time += TIME_LIMIT_MS; prepare(); finished(ActionResult.STOPPED, 0) }
    test("Stop after dispatch") {
        onWrite = { app.stop(); ActionOutcome.LOCAL }
        val t = arm(); approve(t); finished(ActionResult.UNVERIFIED, 1, t)
    }
    for (outcome in listOf(ActionOutcome.EXTERNAL_DISPATCHED, ActionOutcome.UNCERTAIN))
        test("unexpected outcome") {
            onWrite = { outcome }
            val t = arm(); approve(t); finished(ActionResult.UNVERIFIED, 1, t)
        }
    val changes = listOf<Pair<String, DraftFixture.() -> Unit>>(
        "changed input" to { fields = sample.copy(length = Length.HOUR) },
        "missing input" to { fields = null },
        "unexpected result" to { draft = sample.copy(purpose = Purpose.BREAK) },
        "revision" to { revision++ },
        "root" to { identity = Identity() },
        "result identity" to { nodes = nodes.take(1) + nodes.last().copy(identity = Identity()) },
        "sensitive" to { nodes = nodes.take(1) + nodes.last().copy(sensitive = true) },
        "editable" to { nodes = nodes.take(1) + nodes.last().copy(clickable = true) },
        "overlap" to { nodes = nodes.take(1) + nodes.last().copy(bounds = nodes.first().bounds) },
        "secure" to { state = state.copy(protection = Protection.SECURE) },
        "expired" to { time += TIME_LIMIT_MS },
        "override" to { app.stop() })
    for ((name, change) in changes) {
        test("before approval $name") { val t = arm(); change(); approve(t); finished(ActionResult.STOPPED, 0, t) }
        test("before read-back $name") {
            val t = arm(); approve(t); change(); app.afterLayout(t); finished(ActionResult.UNVERIFIED, 1, t)
        }
    }
    test("missing result") {
        val t = arm(); approve(t); draft = null; app.afterLayout(t); finished(ActionResult.UNVERIFIED, 1, t)
    }
    println("PASS $count local time-block cases")
}
