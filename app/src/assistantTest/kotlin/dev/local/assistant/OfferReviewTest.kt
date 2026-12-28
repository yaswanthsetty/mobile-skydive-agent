package dev.local.assistant

import dev.local.assistant.core.*
import dev.local.packlist.Environment

private val grant = setOf("dev.local.assistant")
private val ready = Environment(grant.single(), true, true, false, true)

private class Panel(var offer: Offer) : OfferPanel {
    var state = ready
    var version = 0L
    var reads = 0
    var duringRead: () -> Unit = {}
    override fun environment() = state
    override fun revision() = version
    override fun read(): Offer {
        reads++
        duringRead()
        return offer
    }
}

private class PairFixture : LocalSurface {
    val a = Panel(Offer(Product.A, 1100, 700))
    val b = Panel(Offer(Product.B, 1500, 600))
    var now = 10L
    var state = ready
    var shown: Draft? = null
    var written: Draft? = null
    var writes = 0
    var onRead: (Stage) -> Unit = {}
    val review = OfferReview(this) { now }
    override fun environment() = state
    override fun matches(ticket: Ticket, stage: Stage): Boolean {
        onRead(stage)
        return (if (stage == Stage.RESULT) written else shown) == ticket.draft
    }
    override fun render(draft: Draft) {
        written = draft
        writes++
    }
    fun selectBoth() {
        check(review.select(Product.A, a, true, grant))
        check(b.reads == 0)
        check(review.select(Product.B, b, true, grant))
        shown = checkNotNull(review.propose(Priority.WEIGHT))
        check(writes == 0)
    }
    fun arm(): Ticket {
        selectBoth()
        return checkNotNull(review.begin(true, grant))
    }
    fun refused(old: Ticket, dispatched: Boolean = false) {
        review.approve(old)
        review.verify(old)
        check(review.ticket == null && writes == if (dispatched) 1 else 0)
        check(review.outcome == if (dispatched) Outcome.UNVERIFIED else Outcome.STOPPED)
    }
}

fun checkOfferReview() {
    var cases = 0
    fun test(run: PairFixture.() -> Unit) { PairFixture().run(); cases++ }
    test {
        check(!review.select(Product.A, a, false, grant))
        check(!review.select(Product.A, a, true, grant + "other"))
        check(!review.select(Product.A, a, true, emptySet()))
        check(a.reads == 0 && b.reads == 0)
        check(review.select(Product.A, a, true, grant))
        check(!review.select(Product.B, a, true, grant))
        check(review.propose(Priority.WEIGHT) == null)
        check(review.begin(true, grant) == null)
    }
    test {
        check(review.select(Product.A, a, true, grant))
        check(!review.select(Product.B, b, false, grant))
        check(b.reads == 0 && review.propose(Priority.PRICE) == null)
    }
    for (unsafe in listOf(ready.copy(protectedWindow = true), ready.copy(unlocked = false),
        ready.copy(safePanel = false), ready.copy(owner = "other"), ready.copy(foreground = false))) {
        test {
            a.state = unsafe
            check(!review.select(Product.A, a, true, grant) && a.reads == 0)
        }
        test {
            val old = arm()
            b.state = unsafe
            val before = a.reads + b.reads
            review.poll()
            check(a.reads + b.reads == before)
            b.state = ready
            refused(old)
        }
    }
    test {
        selectBoth()
        check(review.begin(false, grant) == null)
        check(review.begin(true, grant) == null && writes == 0)
    }
    test {
        val old = arm()
        a.version++
        val before = a.reads
        review.approve(old)
        check(before == a.reads)
        refused(old)
    }
    test {
        val old = arm()
        b.offer = b.offer.copy(grams = 900)
        review.poll()
        refused(old)
        check(review.select(Product.B, b, true, grant))
        check(review.select(Product.A, a, true, grant))
        shown = checkNotNull(review.propose(Priority.WEIGHT))
        val fresh = checkNotNull(review.begin(true, grant))
        review.approve(old)
        check(review.ticket === fresh && writes == 0)
        review.approve(fresh)
        review.approve(fresh)
        review.verify(fresh)
        check(writes == 1 && written?.body == "1 item · Laptop B · 900 g · USD 600")
        check(review.outcome == Outcome.VERIFIED_LOCAL && review.ticket == null)
        val reads = a.reads + b.reads
        review.poll()
        check(reads == a.reads + b.reads)
    }
    for (stage in Stage.entries) test {
        onRead = { if (it == stage) b.version++ }
        if (stage == Stage.SETUP) {
            selectBoth()
            check(review.begin(true, grant) == null && writes == 0)
        } else {
            val old = arm()
            review.approve(old)
            review.verify(old)
            refused(old, stage == Stage.RESULT)
        }
    }
    test {
        val old = arm()
        now += 59999
        review.poll()
        check(review.ticket === old)
        now++
        refused(old)
    }
    test {
        check(review.select(Product.A, a, true, grant))
        now += 60000
        check(!review.select(Product.B, b, true, grant) && b.reads == 0)
    }
    test {
        val old = arm()
        a.duringRead = { review.stop() }
        val before = b.reads
        refused(old)
        check(b.reads == before)
    }
    test {
        val old = arm()
        b.duringRead = { a.version++ }
        refused(old)
    }
    test {
        val old = arm()
        review.approve(old)
        b.duringRead = { error("source unavailable") }
        refused(old, true)
    }
    test {
        val old = arm()
        review.approve(old)
        written = written?.copy(body = "Wrong result")
        refused(old, true)
    }
    for (bad in listOf(Offer(Product.B, 500, 600), Offer(Product.A, null, 700),
        Offer(Product.A, 0, 700), Offer(Product.A, 900, null), Offer(Product.A, 1, 100001))) test {
        a.offer = bad
        check(!review.select(Product.A, a, true, grant))
    }
    println("PASS $cases two-source host cases with per-panel consent and revocation")
}
