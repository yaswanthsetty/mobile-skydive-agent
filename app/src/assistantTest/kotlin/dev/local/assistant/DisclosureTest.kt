package dev.local.assistant

import dev.local.assistant.core.*
import dev.local.packlist.Environment
import java.time.LocalDate
import java.time.ZoneOffset

fun checkDisclosure() {
    val owner = "dev.local.assistant"
    val safe = Environment(owner, true, true, false, true)
    val a = Offer(Product.A, 1240, 750)
    val b = Offer(Product.B, 960, 990)
    val price = Facts.Compare(a, b, Priority.PRICE)
    val weight = Facts.Compare(b, a, Priority.WEIGHT)
    var now = 100L
    val gate = ComparisonDisclosure { now }
    fun review(source: Facts = price) = checkNotNull(gate.request(source, safe, setOf(owner), true, true))
    val received = mutableListOf<String>()
    fun issue(r: ComparisonDisclosure.Review, source: Facts = price, env: Environment = safe,
              display: String = r.preview, approve: Boolean = true) =
        gate.approveOnce(r, source, env, display, approve)?.also { received += it }

    val today = LocalDate.of(2027, 5, 14)
    for (bad in listOf(Facts.Message(Response.YES, today, 10),
        Facts.Event(EventKind.DESIGN, today.atTime(10, 0), 30, ZoneOffset.UTC),
        price.copy(first = b), price.copy(first = a.copy(grams = null)),
        price.copy(first = a.copy(dollars = 990)))) {
        check(gate.request(bad, safe, setOf(owner), true, true) == null)
    }
    check(gate.request(price, safe, setOf(owner), false, true) == null)
    check(gate.request(price, safe, setOf(owner), true, false) == null)
    check(gate.request(price, safe, setOf(owner, "other"), true, true) == null)
    for (bad in listOf(safe.copy(foreground = false), safe.copy(owner = "other"),
        safe.copy(protectedWindow = true), safe.copy(safePanel = false), safe.copy(unlocked = false))) {
        check(gate.request(price, bad, setOf(owner), true, true) == null)
        val ticket = review()
        check(issue(ticket, env = bad) == null && issue(ticket) == null)
    }
    val denied = review()
    check(issue(denied, approve = false) == null && issue(denied) == null)
    val stopped = review()
    gate.stop()
    check(issue(stopped) == null)
    val stale = review()
    val current = review()
    check(issue(stale) == null)
    check(issue(current, display = current.preview + " ") == null && issue(current) == null)
    check(issue(review(), price.copy()) == null)
    check(issue(review(), price.copy(first = a.copy(grams = 1400))) == null)
    val expired = review()
    now += 60000
    check(issue(expired) == null)
    check(received.isEmpty())

    val dollars = review()
    val expected = """{"task":"lower_usd","a":750,"b":990}"""
    check(dollars.preview == "Compare two offers · In-memory test receiver · No network endpoint\n$expected")
    check(gate.complete(dollars, price, safe, "A") == null)
    check(issue(dollars) == expected && issue(dollars) == null)
    check(gate.complete(dollars, price, safe, "A") == Product.A)
    check(gate.complete(dollars, price, safe, "A") == null)
    val grams = review(weight)
    val body = """{"task":"lower_grams","a":1240,"b":960}"""
    check(issue(grams, weight) == body && received == listOf(expected, body))
    check(gate.complete(grams, weight, safe, "B") == Product.B)

    for (invalid in listOf(null, "", "A ", "B", "A\nSEND", "APPROVE", "open app")) {
        val ticket = review()
        check(issue(ticket) == expected)
        check(gate.complete(ticket, price, safe, invalid) == null)
        check(issue(ticket) == null && gate.complete(ticket, price, safe, "A") == null)
    }
    fun pending() = review().also { check(issue(it) == expected) }
    val late = pending()
    now += 60000
    check(gate.complete(late, price, safe, "A") == null)
    check(gate.complete(pending(), price.copy(), safe, "A") == null)
    check(gate.complete(pending(), price, safe.copy(unlocked = false), "A") == null)
    val gone = pending()
    gate.stop()
    check(gate.complete(gone, price, safe, "A") == null)
    val rollback = review()
    now += 100
    check(issue(rollback) == expected)
    now--
    check(gate.complete(rollback, price, safe, "A") == null)
    now++
    check(gate.complete(rollback, price, safe, "A") == null)
    now = -1
    check(gate.request(price, safe, setOf(owner), true, true) == null)
    println("PASS offline disclosure minimization, consent, cancellation and late or altered replies")
}
