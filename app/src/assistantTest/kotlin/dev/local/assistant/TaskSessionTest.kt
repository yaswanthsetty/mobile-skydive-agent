package dev.local.assistant

import dev.local.assistant.core.*
import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private val event = Facts.Event(EventKind.DESIGN, LocalDateTime.of(2027, 5, 14, 10, 0),
    60, ZoneId.of("America/New_York"))
private val shopping = Facts.Compare(Offer(Product.A, 1520, 750), Offer(Product.B, 1200, 900), Priority.WEIGHT)
private val reply = Facts.Message(Response.YES, LocalDate.of(2028, 2, 28), 9)
private val safe = Environment("dev.local.assistant", true, true, false, true)

private class Fixture : LocalSurface {
    var time = 100L
    val session = TaskSession(this) { time }
    var state = safe
    var source: Facts = event
    var body: String? = null
    var writes = 0
    var unsafe: Stage? = null
    var onRead: () -> Unit = {}
    var onWrite: () -> Unit = {}
    override fun environment() = state
    override fun matches(ticket: Ticket, stage: Stage): Boolean {
        onRead()
        return stage != unsafe && ticket.facts == source &&
            body == (if (stage == Stage.RESULT) ticket.draft.body else null)
    }
    override fun render(draft: Draft) {
        check(session.pending == null)
        writes++
        body = draft.body
        onWrite()
    }
    fun start(): Ticket {
        session.begin(source, true, setOf(AGENT_PACKAGE))
        return checkNotNull(session.pending)
    }
    fun stopped(count: Int = 0) {
        check(session.current == null && session.pending == null && writes == count)
        check(session.outcome == if (count == 0) Outcome.STOPPED else Outcome.UNVERIFIED)
    }
}

fun main() {
    var cases = 0
    fun test(block: Fixture.() -> Unit) { Fixture().block(); cases++ }
    check(AGENT_PACKAGE == "dev.local.assistant")
    val examples = mapOf(
        event to "Design workshop · Example Hall\n14 May 2027 10:00 – 14 May 2027 11:00\nAmerica/New_York",
        shopping to "1 item · Laptop B · 1200 g · USD 900",
        shopping.copy(priority = Priority.PRICE) to "1 item · Laptop A · 1520 g · USD 750",
        reply to "Yes, I can review the outline.\nFollow up · 29 Feb 2028 09:00 UTC"
    )
    for ((facts, expected) in examples) test {
        source = facts
        val ticket = start()
        session.verify(ticket)
        check(session.pending === ticket && ticket.draft.body == expected)
        session.approve(ticket)
        session.approve(ticket)
        check(writes == 1 && body == expected && session.outcome == null)
        session.verify(ticket)
        check(session.outcome == Outcome.VERIFIED_LOCAL && session.current == null)
    }
    for (bad in listOf(
        event.copy(minutes = 0), event.copy(minutes = 481), event.copy(start = event.start.withSecond(1)),
        event.copy(start = LocalDateTime.of(2027, 3, 14, 2, 30)),
        event.copy(start = LocalDateTime.of(2027, 11, 7, 1, 30)),
        event.copy(start = LocalDateTime.of(2027, 3, 14, 1, 30), minutes = 120),
        shopping.copy(second = shopping.first),
        shopping.copy(first = shopping.first.copy(grams = null)),
        shopping.copy(first = shopping.first.copy(grams = 1200)),
        shopping.copy(second = shopping.second.copy(dollars = null)),
        shopping.copy(second = shopping.second.copy(dollars = -1)),
        reply.copy(hour = null), reply.copy(hour = 24)
    )) test { session.begin(bad, true, setOf(AGENT_PACKAGE)); stopped() }

    for (grant in listOf(emptySet(), setOf("dev.local.packlist"), setOf(AGENT_PACKAGE, "other")))
        test { session.begin(event, true, grant); stopped() }
    test { session.begin(event, false, setOf(AGENT_PACKAGE)); stopped() }
    for (stage in Stage.entries) {
        fun refuse(change: Fixture.() -> Unit) = test {
            if (stage == Stage.SETUP) change()
            session.begin(source, true, setOf(AGENT_PACKAGE))
            if (stage != Stage.SETUP) {
                val ticket = checkNotNull(session.pending)
                if (stage == Stage.REVIEW) change()
                session.approve(ticket)
                if (stage == Stage.RESULT) change()
                session.verify(ticket)
            }
            stopped(if (stage == Stage.RESULT) 1 else 0)
        }
        for (bad in listOf(safe.copy(owner = "dev.local.packlist"), safe.copy(foreground = false),
            safe.copy(unlocked = false), safe.copy(protectedWindow = true), safe.copy(safePanel = false)))
            refuse { state = bad }
        refuse { unsafe = stage }
        refuse { onRead = { error("unavailable") } }
        refuse { onRead = { session.stop() } }
        refuse { onRead = { time += 60000 } }
        refuse { onRead = { state = safe.copy(unlocked = false) } }
        if (stage != Stage.SETUP) refuse { source = event.copy(minutes = 30) }
    }
    test {
        val stale = start()
        session.stop()
        val fresh = start()
        session.poll(stale)
        session.approve(stale)
        session.verify(stale)
        check(session.pending === fresh && writes == 0)
    }
    test { val t = start(); time--; session.approve(t); stopped() }
    test { time = -1; session.begin(event, true, setOf(AGENT_PACKAGE)); stopped() }
    test {
        val t = start()
        time += 100
        session.poll(t)
        time--
        session.approve(t)
        time++
        session.approve(t)
        stopped()
    }
    test {
        val t = start()
        time += 100
        session.approve(t)
        time--
        session.verify(t)
        time++
        session.verify(t)
        stopped(1)
    }
    test { val t = start(); time += 60000; session.poll(t); session.approve(t); stopped() }
    test { val t = start(); session.approve(t); body = "wrong"; session.verify(t); stopped(1) }
    test { val t = start(); session.approve(t); session.stop(); session.verify(t); stopped(1) }
    test { onWrite = { error("interrupted") }; session.approve(start()); stopped(1) }
    test { onWrite = { session.stop() }; session.approve(start()); stopped(1) }
    test { val t = start(); onRead = { session.approve(t) }; session.approve(t); stopped() }
    test { val t = start(); session.begin(reply, true, setOf(AGENT_PACKAGE)); session.approve(t); stopped() }
    fun enter(vararg amounts: Int): ComparisonEntry {
        val input = ComparisonEntry()
        amounts.forEachIndexed { index, value ->
            if (index > 0) check(input.next())
            for (d in value.toString()) check(input.digit(d.digitToInt()))
        }
        return input
    }
    for (priority in Priority.entries) test {
        val input = enter(950, 700, 1200, 600)
        source = checkNotNull(input.comparison(priority))
        val t = start()
        input.clear()
        check(input.comparison(priority) == null)
        session.approve(t)
        session.verify(t)
        check(body == if (priority == Priority.PRICE) "1 item · Laptop B · 1200 g · USD 600"
            else "1 item · Laptop A · 950 g · USD 700")
        check(session.outcome == Outcome.VERIFIED_LOCAL)
    }
    test {
        val input = ComparisonEntry()
        check(!input.next() && !input.digit(0) && !input.digit(1))
        input.erase()
        check(input.digit(1) && !input.digit(10) && !input.digit(-1))
        check(input.comparison(Priority.WEIGHT) == null)
    }
    test {
        val input = enter(50000, 100000, 1, 2)
        check(input.next() && !input.digit(0) && !input.next())
        check(input.comparison(Priority.PRICE) == null)
        input.erase()
        check(input.digit(5) && input.next() && !input.digit(1))
        check(input.comparison(Priority.WEIGHT) == null)
    }
    test {
        val input = enter(234, 150, 234, 151)
        check(input.comparison(Priority.WEIGHT) == null && input.comparison(Priority.PRICE) != null)
        input.erase()
        check(input.digit(0) && input.comparison(Priority.PRICE) == null)
    }
    test {
        val gate = SuggestionGate { time }
        val apps = setOf(AGENT_PACKAGE)
        val turn = checkNotNull(gate.begin("choose the cheaper one", shopping, safe, true, apps))
        val proposal = gate.local(turn, shopping, safe)
        check(proposal is Suggestion.Proposed && proposal.draft.operation == Operation.LIST)
        source = proposal.facts
        session.begin(source, false, apps)
        stopped()
        session.begin(source, true, emptySet())
        stopped()
        val first = start()
        check(first.draft == proposal.draft && writes == 0)
        source = shopping
        session.approve(first)
        stopped()
        source = proposal.facts
        val fresh = start()
        session.approve(first)
        check(writes == 0)
        session.approve(fresh)
        session.verify(fresh)
        check(writes == 1 && body == "1 item · Laptop A · 1520 g · USD 750")
        check(session.outcome == Outcome.VERIFIED_LOCAL)
    }
    fun TimeBlockEntry.type(text: String) = text.all { digit(it.digitToInt()) }
    fun blockInput(date: String = "20280229", time: String = "2345", duration: String = "30") =
        TimeBlockEntry().apply {
            check(type(date) && next() && type(time) && next() && type(duration))
        }
    for (bad in listOf("20270229", "20280431", "20280001", "20280100", "19991231", "21000101", "2028121"))
        test {
            val input = TimeBlockEntry()
            check(input.type(bad) && !input.next() && input.block(EventKind.FOCUS) == null)
        }
    for (bad in listOf("2400", "1260", "900", "")) test {
        val input = TimeBlockEntry()
        check(input.type("20280229") && input.next() && input.type(bad))
        check(!input.next() && input.block(EventKind.BREAK) == null)
    }
    test {
        val input = blockInput()
        check(input.block(EventKind.DESIGN) == null)
        source = checkNotNull(input.block(EventKind.FOCUS))
        input.clear()
        check(!input.next() && input.block(EventKind.FOCUS) == null)
        val ticket = start()
        check(ticket.draft.source == "Focus time\n29 Feb 2028 23:45 · 30 min · UTC")
        session.approve(ticket)
        session.verify(ticket)
        check(body == "Focus time\n29 Feb 2028 23:45 – 01 Mar 2028 00:15\nUTC")
        check(session.outcome == Outcome.VERIFIED_LOCAL)
    }
    test {
        val input = blockInput("20000229", "0000", "480")
        source = checkNotNull(input.block(EventKind.BREAK))
        val ticket = start()
        check(ticket.draft.body == "Break\n29 Feb 2000 00:00 – 29 Feb 2000 08:00\nUTC")
        input.erase()
        source = checkNotNull(input.block(EventKind.BREAK))
        session.approve(ticket)
        stopped()
        check(input.digit(0) && !input.digit(1) && input.block(EventKind.BREAK) == null)
        input.erase()
        check(!input.digit(0) && !input.next())
        input.erase()
        check(input.digit(1) && input.next() && !input.digit(0))
        check(input.block(EventKind.FOCUS) == null)
    }
    test {
        check(blockInput(duration = "481").block(EventKind.FOCUS) == null)
        check(blockInput("20991231").block(EventKind.FOCUS) == null)
        check(blockInput(duration = "").block(EventKind.FOCUS) == null)
    }
    println("$cases assistant tests passed")
    checkRequests()
    checkDisclosure()
    checkLifetime()
    checkOfferReview()
}
