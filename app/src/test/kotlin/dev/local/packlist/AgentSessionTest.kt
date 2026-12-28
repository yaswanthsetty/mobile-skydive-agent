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
    var opens = 0
    var onRead: () -> Unit = {}
    var afterClick: () -> Unit = {}
    var success = true
    override fun environment() = env
    override fun read(): Screen {
        reads++
        onRead()
        return tree
    }
    override fun dispatch(action: ActionProposal): Boolean {
        check(action.owner == AGENT_PACKAGE)
        when (action.operation) {
            Operation.CHECK_DAY_PASS -> {
                clicks++
                update(0) { it.copy(checked = true) }
            }
            Operation.OPEN_TRIP_SUMMARY -> {
                opens++
                tree = Screen(Any(), tree.nodes.map {
                    it.copy(identity = Any(), checked = action.checked(it.target))
                }, Page.TRIP_SUMMARY)
            }
        }
        afterClick()
        return success
    }
    fun update(i: Int, edit: (Node) -> Node) {
        tree = tree.copy(nodes = tree.nodes.mapIndexed { index, node -> if (index == i) edit(node) else node })
    }
    fun start() = session.start(true, setOf(AGENT_PACKAGE))
    fun arm(): ActionProposal { start(); return checkNotNull(session.pending) }
    fun requestSummary(consent: Boolean = true, apps: Set<String> = setOf(AGENT_PACKAGE)) =
        session.start(consent, apps, Operation.OPEN_TRIP_SUMMARY)
    fun verifiedPass(): ActionProposal {
        val click = arm()
        check(click.operation == Operation.CHECK_DAY_PASS)
        finish(click, ActionResult.VERIFIED, 1)
        check(session.hasVerifiedPass && opens == 0)
        return click
    }
    fun armSummary(): ActionProposal {
        requestSummary()
        return checkNotNull(session.pending).also { check(it.operation == Operation.OPEN_TRIP_SUMMARY) }
    }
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
    test("negative clock refuses observation") {
        time = -1
        start()
        check(session.result == stop && reads == 0)
    }
    for (summary in listOf(false, true)) {
        test("clock rollback during approval, summary=$summary") {
            val ticket = if (summary) { verifiedPass(); armSummary() } else arm()
            time += 100
            session.poll(ticket)
            time--
            finish(ticket, stop, if (summary) 1 else 0)
            check(opens == 0)
        }
        test("clock rollback after dispatch, summary=$summary") {
            val ticket = if (summary) { verifiedPass(); armSummary() } else arm()
            time += 100
            afterClick = { time-- }
            finish(ticket, unknown, 1)
            check(opens == if (summary) 1 else 0)
        }
    }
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
    test("replacement controller refuses the prior click and frame on identical widgets") {
        val old = arm()
        session.stop()
        val next = SessionController(this, this) { time }
        next.start(true, setOf(AGENT_PACKAGE))
        val fresh = checkNotNull(next.pending)
        val before = reads
        next.approve(old) { error("stale approval must not inspect review") }
        next.expire(old)
        next.poll(old)
        check(next.pending === fresh && reads == before && clicks == 0)
        next.approve(fresh) { true }
        next.verify(old)
        check(next.running && next.result == null && !next.hasVerifiedPass && clicks == 1)
        next.verify(fresh)
        check(next.result == ActionResult.VERIFIED && next.hasVerifiedPass && clicks == 1)
    }
    test("replacement controller cannot inherit summary authority from preserved rows") {
        verifiedPass()
        val old = armSummary()
        session.stop()
        // Keep the exact same root, rows and checked states across controllers.
        val next = SessionController(this, this) { time }
        next.start(true, setOf(AGENT_PACKAGE), Operation.OPEN_TRIP_SUMMARY)
        check(!next.hasVerifiedPass && next.result == stop && next.pending == null)
        val before = reads
        next.approve(old) { true }
        next.verify(old)
        next.expire(old)
        check(reads == before && !next.running && next.result == stop && clicks == 1 && opens == 0)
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
    test("manual state is not a verified click") {
        update(0) { it.copy(checked = true) }
        requestSummary()
        check(session.result == stop && !session.running && opens == 0)
    }
    test("unverified click never unlocks summary") {
        success = false
        finish(arm(), unknown, 1)
        requestSummary()
        check(session.result == stop && !session.running && opens == 0)
    }
    test("new grants needed before summary perception") {
        verifiedPass()
        val oldReads = reads
        requestSummary(false)
        requestSummary(apps = emptySet())
        requestSummary(apps = setOf(AGENT_PACKAGE, "other"))
        check(session.result == stop && reads == oldReads && opens == 0)
    }
    test("manual edit invalidates proof even if undone") {
        verifiedPass()
        session.edited()
        requestSummary()
        check(!session.hasVerifiedPass && session.result == stop && opens == 0)
    }
    test("replaced verified row") {
        verifiedPass()
        update(0) { it.copy(identity = Any()) }
        requestSummary()
        check(session.result == stop && opens == 0)
    }
    test("cross-action tickets and replay") {
        val click = verifiedPass()
        val old = armSummary()
        session.stop()
        val fresh = armSummary()
        for (stale in listOf(click, old)) {
            session.approve(stale) { true }
            session.expire(stale)
            session.poll(stale)
            session.verify(stale)
        }
        check(session.pending === fresh && opens == 0)
        session.approve(fresh) { true }
        session.verify(click)
        check(session.result == null && opens == 1)
        finish(fresh, ActionResult.VERIFIED, 1)
        check(tree.page == Page.TRIP_SUMMARY && opens == 1)
        requestSummary()
        check(session.result == stop && opens == 1)
    }
    test("new deadline for summary") {
        verifiedPass()
        time += TIME_LIMIT_MS
        val t = armSummary()
        time += TIME_LIMIT_MS
        finish(t, stop, 1)
        check(opens == 0)
    }
    for ((name, change) in bad + listOf<Pair<String, Fixture.() -> Unit>>(
        "lost pass" to { update(0) { it.copy(checked = false) } },
        "unexpected navigation" to { tree = tree.copy(page = Page.TRIP_SUMMARY) }
    )) {
        if (name == "changed target") continue // Already checked by the first action.
        test("summary approval $name") {
            verifiedPass()
            val t = armSummary()
            change()
            finish(t, stop, 1)
            check(opens == 0)
        }
    }
    val failures = listOf<Pair<String, Fixture.() -> Unit>>(
        "unexpected page" to { tree = tree.copy(page = Page.CHECKLIST) },
        "wrong displayed pass" to { update(0) { it.copy(checked = false) } },
        "wrong displayed bag" to { update(1) { it.copy(checked = true) } },
        "missing field" to { tree = tree.copy(nodes = tree.nodes.drop(1)) },
        "duplicate field" to { tree = tree.copy(nodes = tree.nodes + tree.nodes.first()) },
        "reordered" to { tree = tree.copy(nodes = tree.nodes.reversed()) },
        "hidden field" to { update(1) { it.copy(usable = false) } },
        "protected destination" to { env = env.copy(protectedWindow = true) },
        "lost focus" to { env = env.copy(foreground = false) },
        "stop inside navigation" to { session.stop() },
        "stop during read-back" to { onRead = { session.stop() } },
        "late callback" to { time += TIME_LIMIT_MS },
        "navigation exception" to { error("failed to navigate") }
    )
    for ((name, failure) in failures) test("summary $name") {
        verifiedPass()
        afterClick = { failure() }
        finish(armSummary(), unknown, 1)
        check(opens == 1)
    }
    // Both fields can match even if the window becomes unsafe while the
    // adapter is reading them. Simulate that boundary after dispatch.
    val interruptions = listOf<Pair<String, Fixture.() -> Unit>>(
        "owner changed" to { env = env.copy(owner = "other") },
        "lost focus" to { env = env.copy(foreground = false) },
        "locked" to { env = env.copy(unlocked = false) },
        "secure" to { env = env.copy(protectedWindow = true) },
        "unsafe panel" to { env = env.copy(safePanel = false) },
        "deadline" to { time += TIME_LIMIT_MS },
        "manual edit" to { session.edited() },
        "read error" to { error("interrupted read") }
    )
    for (opening in listOf(false, true)) for ((name, interrupt) in interruptions) {
        test("${if (opening) "summary" else "click"} interrupted during final read: $name") {
            if (opening) verifiedPass()
            val ticket = if (opening) armSummary() else arm()
            session.approve(ticket) { true }
            check(session.running && session.pending == null && session.result == null)
            val beforeRead = reads
            val safe = env
            onRead = { interrupt() }
            session.verify(ticket)
            check(session.result == unknown && !session.running && reads == beforeRead + 1)
            if (!opening) check(!session.hasVerifiedPass)

            // A later healthy frame and replayed callbacks cannot certify or retry it.
            env = safe
            onRead = {}
            finish(ticket, unknown, 1)
            check(reads == beforeRead + 1 && opens == (if (opening) 1 else 0))
        }
    }
    test("summary payload is frozen before dispatch") {
        verifiedPass()
        val t = armSummary()
        update(1) { it.copy(checked = true) }
        check(t.checked(Target.PASS) && !t.checked(Target.BAG))
        finish(t, stop, 1)
        check(opens == 0)
    }
    test("target cannot be its own screen root") {
        update(0) { it.copy(identity = tree.root) }
        start()
        check(session.result == stop && reads == 1)
    }
    test("source root cannot be displayed as a summary row") {
        verifiedPass()
        val old = tree
        afterClick = { update(0) { it.copy(identity = old.root) } }
        finish(armSummary(), unknown, 1)
        check(opens == 1)
    }
    test("source row cannot become summary root") {
        verifiedPass()
        val old = tree
        afterClick = { tree = tree.copy(root = old.nodes.first().identity) }
        finish(armSummary(), unknown, 1)
        check(opens == 1)
    }
    test("same root cannot prove navigation") {
        verifiedPass()
        val old = tree
        afterClick = { tree = tree.copy(root = old.root) }
        finish(armSummary(), unknown, 1)
        check(opens == 1)
    }
    test("reused checklist fields cannot prove navigation") {
        verifiedPass()
        val old = tree
        afterClick = { tree = tree.copy(nodes = old.nodes) }
        finish(armSummary(), unknown, 1)
        check(opens == 1)
    }
    println("$passed agent session tests passed")
}
