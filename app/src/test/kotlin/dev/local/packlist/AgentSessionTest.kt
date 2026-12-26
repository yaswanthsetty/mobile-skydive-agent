package dev.local.packlist.agent

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.TIME_LIMIT_MS

private class Fixture : PerceptionProvider, ActionDispatcher {
    var time = 1L
    val session = SessionController(this, this) { time }
    var env = Environment(AGENT_PACKAGE, true, true, false, true)
    var tree = Screen(Any(), Target.entries.map { Node(it, Any(), false, true) })
    var reads = 0
    var clicks = 0
    var onRead: () -> Unit = {}
    var afterClick: () -> Unit = {}
    var success = true
    override fun environment() = env
    override fun read(): Screen {
        reads++
        onRead()
        return tree
    }
    override fun click(action: ActionProposal): Boolean {
        check(action.owner == AGENT_PACKAGE && action.target == Target.PASS)
        clicks++
        update(0) { it.copy(checked = true) }
        afterClick()
        return success
    }
    fun update(i: Int, edit: (Node) -> Node) {
        tree = tree.copy(nodes = tree.nodes.mapIndexed { index, node -> if (index == i) edit(node) else node })
    }
    fun start() = session.start(true, setOf(AGENT_PACKAGE))
    fun arm(): ActionProposal { start(); return checkNotNull(session.pending) }
    fun finish(ticket: ActionProposal, expected: ActionResult, count: Int) {
        session.approve(ticket) { true }
        session.verify(ticket)
        session.approve(ticket) { true }
        session.verify(ticket)
        session.expire(ticket)
        check(session.result == expected && !session.running && session.pending == null && clicks == count)
    }
}

fun main() {
    var passed = 0
    fun test(name: String, block: Fixture.() -> Unit) {
        try { Fixture().block(); passed++ } catch (e: Throwable) { throw AssertionError(name, e) }
    }
    val stop = ActionResult.STOPPED
    val unknown = ActionResult.UNVERIFIED
    test("no consent") {
        session.start(false, setOf(AGENT_PACKAGE))
        check(reads == 0 && session.result == stop)
    }
    test("no grant") { session.start(true, emptySet()); check(reads == 0 && session.result == stop) }
    test("extra grant") {
        session.start(true, setOf(AGENT_PACKAGE, "other"))
        check(reads == 0 && session.result == stop)
    }
    val bad = listOf<Pair<String, Fixture.() -> Unit>>(
        "wrong app" to { env = env.copy(owner = "other") },
        "focus or split" to { env = env.copy(foreground = false) },
        "locked" to { env = env.copy(unlocked = false) },
        "secure" to { env = env.copy(protectedWindow = true) },
        "unsafe surface" to { env = env.copy(safePanel = false) },
        "missing" to { tree = tree.copy(nodes = tree.nodes.drop(1)) },
        "ambiguous" to { tree = tree.copy(nodes = tree.nodes + tree.nodes.first()) },
        "same instance" to { update(1) { it.copy(identity = tree.nodes.first().identity) } },
        "disabled or clipped" to { update(0) { it.copy(usable = false) } },
        "changed target" to { update(0) { it.copy(checked = true) } },
        "other change" to { update(1) { it.copy(checked = true) } },
        "stop during read" to { onRead = { session.stop() } },
        "perception failed" to { onRead = { error("unavailable") } }
    )
    for ((name, change) in bad) {
        test("initial $name") { change(); start(); check(session.result == stop && clicks == 0) }
        test("approval $name") { val ticket = arm(); change(); finish(ticket, stop, 0) }
    }
    test("replacement") { val t = arm(); update(0) { it.copy(identity = Any()) }; finish(t, stop, 0) }
    test("change while reviewing") {
        val t = arm()
        tree = tree.copy(root = Any())
        session.poll(t)
        check(!session.running)
        finish(t, stop, 0)
    }
    test("stop during approval") {
        val t = arm()
        session.approve(t) { session.stop(); true }
        finish(t, stop, 0)
    }
    test("approval hidden") {
        val t = arm()
        session.approve(t) { false }
        finish(t, stop, 0)
    }
    test("deadline") { val t = arm(); time += TIME_LIMIT_MS; finish(t, stop, 0) }
    test("clock reversal") { val t = arm(); time--; finish(t, stop, 0) }
    test("stale token") {
        val old = arm()
        session.stop()
        val fresh = arm()
        session.approve(old) { true }
        session.expire(old)
        session.poll(old)
        session.verify(old)
        check(session.pending === fresh && clicks == 0)
        finish(fresh, ActionResult.VERIFIED, 1)
    }
    test("stop inside click") { afterClick = { session.stop() }; finish(arm(), unknown, 1) }
    test("false click") { success = false; finish(arm(), unknown, 1) }
    test("throw after click") { afterClick = { error("dispatch") }; finish(arm(), unknown, 1) }
    test("no change") { afterClick = { update(0) { it.copy(checked = false) } }; finish(arm(), unknown, 1) }
    test("extra change") { afterClick = { update(1) { it.copy(checked = true) } }; finish(arm(), unknown, 1) }
    test("unexpected screen") { afterClick = { tree = tree.copy(root = Any()) }; finish(arm(), unknown, 1) }
    test("no frame") {
        val t = arm()
        session.approve(t) { true }
        session.expire(t)
        finish(t, unknown, 1)
    }
    test("stop inside verification") { afterClick = { onRead = { session.stop() } }; finish(arm(), unknown, 1) }
    test("lock after click") { afterClick = { env = env.copy(unlocked = false) }; finish(arm(), unknown, 1) }
    test("late verification") { afterClick = { time += TIME_LIMIT_MS }; finish(arm(), unknown, 1) }
    test("success, reentrancy and replay") {
        val ticket = arm()
        afterClick = { session.approve(ticket) { true }; session.verify(ticket) }
        session.approve(ticket) { true }
        check(session.result == null && clicks == 1 && session.pending == null)
        finish(ticket, ActionResult.VERIFIED, 1)
        check(reads == 3)
    }
    println("$passed agent session tests passed")
}
