package dev.local.packlist

private class Fixture : Panel {
    var time = 0L
    val session = Session(this) { time }
    var env = Environment(DEMO_PACKAGE, true, true, false, true)
    var rows = Item.entries.map { Row(it, false) }
    var reads = 0
    var clicks = 0
    var onRead: () -> Unit = {}
    var effect: (Item) -> Boolean = { item ->
        rows = rows.map { if (it.item == item) it.copy(checked = !it.checked) else it }
        true
    }

    override fun environment() = env
    override fun read() = rows.also { reads++; onRead() }
    override fun click(item: Item): Boolean {
        clicks++
        return effect(item)
    }
    fun start(goal: Goal = Goal.PACK) = session.start(goal, true, setOf(DEMO_PACKAGE))
    fun ticket() = session.status as Status.Pending
    fun step() = session.tick(ticket())
    fun stopped() = check(session.status is Status.Done)
    fun packed() { rows = rows.map { it.copy(checked = true) } }
}

fun main() {
    var count = 0
    fun test(name: String, body: Fixture.() -> Unit) {
        Fixture().body()
        println("PASS  " + name)
        count++
    }

    val consent = GrantWindow.Grant.CONSENT
    val app = GrantWindow.Grant.APP
    test("negative, unavailable or regressing clock revokes setup permanently") {
        var unavailable = false
        val window = GrantWindow { if (unavailable) error("clock unavailable") else time }
        time = -1
        check(!window.select(app) && !window.active)
        time = 100
        check(window.select(consent))
        time = 150
        check(window.select(app))
        time = 149
        check(!window.live() && !window.active)
        time = 151
        check(!window.consume())
        check(window.select(app))
        unavailable = true
        check(!window.select(consent) && !window.active)
        check(!window.select(app) && !window.active)
    }
    test("deadline stays expired after a failed reading even near long limits") {
        time = Long.MAX_VALUE - 5
        val deadline = checkNotNull(ReviewDeadline.open { time })
        time = Long.MAX_VALUE
        check(deadline.live())
        time = Long.MIN_VALUE
        check(!deadline.live())
        time = Long.MAX_VALUE
        check(!deadline.live())
    }
    test("setup needs two distinct selections and is single-use") {
        val window = GrantWindow { time }
        check(!window.consume())
        check(window.select(consent) && window.select(consent) && !window.consume())
        check(window.select(app) && window.select(consent) && window.consume())
        check(!window.consume() && !window.active)
    }
    test("second selection and changes cannot extend setup expiry") {
        val window = GrantWindow { time }
        check(window.select(app))
        time = TIME_LIMIT_MS - 1
        check(window.select(consent))
        window.uncheck(app)
        check(window.select(app) && window.live())
        time++
        check(!window.consume() && !window.active)
        check(window.select(app))
        time += TIME_LIMIT_MS
        check(!window.select(consent) && !window.active)
    }
    test("setup revocation, backward time and unchecking invalidate approval") {
        val window = GrantWindow { time }
        time = 1_000
        check(window.select(app) && window.select(consent))
        time--
        check(!window.consume())
        check(window.select(app) && window.select(consent))
        window.uncheck(app)
        check(!window.consume())
        check(window.select(app) && window.select(consent))
        window.clear()
        check(!window.consume())
    }
    test("no consent, absent or expanded allowlist cannot inspect") {
        session.start(Goal.PACK, false, setOf(DEMO_PACKAGE))
        stopped()
        for (allowed in listOf(emptySet(), setOf("other"), setOf(DEMO_PACKAGE, "other"))) {
            session.start(Goal.PACK, true, allowed)
            stopped()
        }
        check(reads == 0 && clicks == 0)
    }
    test("foreign, sensitive, protected, locked, background and unknown contexts") {
        for (unsafe in listOf(env.copy(owner = "bank"), env.copy(owner = ""),
            env.copy(protectedWindow = true), env.copy(unlocked = false),
            env.copy(foreground = false), env.copy(safePanel = false))) {
            env = unsafe
            start()
            stopped()
        }
        check(reads == 0 && clicks == 0)
    }
    test("malformed or ambiguous tree") {
        for (invalid in listOf(emptyList(), rows.reversed(), rows.drop(1), rows + rows.first())) {
            rows = invalid
            start()
            stopped()
        }
        check(clicks == 0)
    }
    test("Stop during initial read cannot resurrect a pending task") {
        onRead = { session.stop() }
        start()
        stopped()
        check(clicks == 0 && reads == 1)
    }
    test("protection or expiry during final read cannot produce verified success") {
        for (interrupt in listOf<() -> Unit>({ env = env.copy(safePanel = false) },
            { env = env.copy(protectedWindow = true) }, { time += TIME_LIMIT_MS })) {
            env = Environment(DEMO_PACKAGE, true, true, false, true)
            rows = Item.entries.map { Row(it, it != Item.WATER) }
            reads = 0
            onRead = { if (reads == 3) interrupt() }
            start()
            step()
            check((session.status as Status.Done).message.startsWith("Stopped"))
        }
        check(clicks == 3)
    }
    test("preflight read cannot replay an approval") {
        packed()
        start(Goal.CLEAR)
        val first = ticket()
        onRead = {
            onRead = {}
            session.approveClear(first)
        }
        session.approveClear(first)
        check(clicks == 1 && reads == 3 && ticket().item == Item.MAP)
    }
    test("one click per step, confirmed by fresh read-back") {
        start()
        repeat(3) { step() }
        stopped()
        check(rows.all { it.checked } && clicks == 3 && reads == 7)
        start()
        stopped()
        check(clicks == 3)
    }
    test("clear discards stale review on a non-target change before approval") {
        packed()
        start(Goal.CLEAR)
        val old = ticket()
        step()
        check(ticket() === old && clicks == 0)
        rows = rows.map { if (it.item == Item.TORCH) it.copy(checked = false) else it }
        step()
        stopped()
        session.approveClear(old)
        check(clicks == 0)
    }
    test("clear cancels on protection during passive review") {
        packed()
        start(Goal.CLEAR)
        val old = ticket()
        onRead = { env = env.copy(protectedWindow = true) }
        step()
        stopped()
        session.approveClear(old)
        check(clicks == 0)
    }
    test("clear requires fresh approval per target, rejects replay") {
        packed()
        start(Goal.CLEAR)
        val first = ticket()
        repeat(3) { step() }
        check(clicks == 0)
        session.approveClear(first)
        session.approveClear(first)
        check(clicks == 1 && ticket().item == Item.MAP)
        session.stop()
        start(Goal.CLEAR)
        session.approveClear(first)
        check(clicks == 1)
        repeat(2) { session.approveClear(ticket()) }
        stopped()
        check(rows.none { it.checked })
    }
    test("click listener cannot re-use an approval during dispatch") {
        packed()
        start(Goal.CLEAR)
        val old = ticket()
        effect = {
            session.approveClear(old)
            rows = listOf(Row(Item.WATER, false)) + rows.drop(1)
            true
        }
        session.approveClear(old)
        check(clicks == 1 && ticket().item == Item.MAP)
    }
    test("manual change invalidates approval even on a different row") {
        packed()
        start(Goal.CLEAR)
        rows = rows.dropLast(1) + Row(Item.TORCH, false)
        session.approveClear(ticket())
        stopped()
        check(clicks == 0)
    }
    test("stop and subsequent run invalidate delayed work") {
        start()
        val old = ticket()
        session.stop()
        session.tick(old)
        stopped()
        start()
        session.tick(old)
        check(clicks == 0)
    }
    test("protection changes between planning and dispatch") {
        start()
        env = env.copy(protectedWindow = true)
        step()
        stopped()
        check(clicks == 0 && reads == 1)
    }
    test("pending approval is revoked on lock without reading the panel") {
        packed()
        start(Goal.CLEAR)
        val old = ticket()
        env = env.copy(unlocked = false)
        step()
        stopped()
        env = env.copy(unlocked = true)
        session.approveClear(old)
        check(clicks == 0 && reads == 1)
    }
    test("clock failure prevents checklist inspection and dispatch") {
        val broken = Session(this) { error("clock unavailable") }
        broken.start(Goal.PACK, true, setOf(DEMO_PACKAGE))
        check(broken.status is Status.Done && reads == 0)
        time = -1
        start()
        stopped()
        check(reads == 0)
    }
    for (goal in Goal.entries) test("rollback inside review stops $goal") {
        if (goal == Goal.CLEAR) packed()
        start(goal)
        time += 20
        onRead = { time-- }
        val old = ticket()
        if (goal == Goal.CLEAR) session.approveClear(old) else step()
        stopped()
        time++
        session.tick(old)
        check(clicks == 0)
    }
    test("rollback during click cannot produce another click or verification") {
        start()
        time += 100
        effect = { time--; packed(); true }
        val old = ticket()
        step()
        stopped()
        session.tick(old)
        check(clicks == 1 && reads == 2 && !(session.status as Status.Done).message.startsWith("Verified"))
    }
    test("deadline applies to actions and approvals") {
        start()
        time += TIME_LIMIT_MS
        step()
        stopped()
        packed()
        start(Goal.CLEAR)
        time += TIME_LIMIT_MS
        session.approveClear(ticket())
        stopped()
        check(clicks == 0)
    }
    test("lost focus after click blocks read-back and continuation") {
        start()
        effect = { env = env.copy(foreground = false); true }
        step()
        stopped()
        check(clicks == 1 && reads == 2)
    }
    test("false, no-op, unexpected effects and exceptions never retry") {
        val failures = listOf<(Item) -> Boolean>({ false }, { true }, { packed(); true }, { error("lost") })
        for (failure in failures) {
            rows = Item.entries.map { Row(it, false) }
            effect = failure
            start()
            val old = ticket()
            step()
            stopped()
            session.tick(old)
            check((session.status as Status.Done).message.startsWith("Stopped"))
        }
        check(clicks == 4)
    }
    test("guide never clicks, ignores unchanged samples and advances on a verified event") {
        start(Goal.GUIDE)
        val first = ticket()
        repeat(5) { step() }
        check(first === ticket())
        for (item in Item.entries) {
            val current = ticket()
            check(current.item == item)
            rows = rows.map { if (it.item == item) it.copy(checked = true) else it }
            session.observeManualCheck(current, item)
            session.observeManualCheck(first, Item.WATER)
        }
        stopped()
        check(clicks == 0 && (session.status as Status.Done).message.startsWith("Verified"))
    }
    test("guide stops on an unobserved edit, wrong item or incomplete update") {
        start(Goal.GUIDE)
        session.observeManualCheck(ticket(), Item.MAP)
        stopped()
        start(Goal.GUIDE)
        session.observeManualCheck(ticket(), Item.WATER)
        stopped()
        start(Goal.GUIDE)
        packed()
        step()
        stopped()
        check(clicks == 0)
    }
    test("no guide read-back after protection, timeout or stop") {
        start(Goal.GUIDE)
        env = env.copy(protectedWindow = true)
        session.observeManualCheck(ticket(), Item.WATER)
        stopped()
        env = env.copy(protectedWindow = false)
        start(Goal.GUIDE)
        time += TIME_LIMIT_MS
        step()
        stopped()
        start(Goal.GUIDE)
        val old = ticket()
        session.stop()
        session.observeManualCheck(old, Item.WATER)
        check(reads == 3 && clicks == 0)
    }
    println("$count tests passed")
}
