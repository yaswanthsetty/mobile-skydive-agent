package dev.local.packlist

fun main() {
    var now = 0L
    var safe = true
    val gate = VoiceGate({ now }, { safe })
    val language = listOf("en-US")
    fun begin() = checkNotNull(gate.begin(true, true))
    fun ready() = begin().also { check(gate.installed(it, language, emptyList())) }
    check(gate.begin(false, true) == null && gate.begin(true, false) == null)
    safe = false
    check(gate.begin(true, true) == null)
    safe = true
    check(!gate.installed(begin(), emptyList(), emptyList()))
    check(!gate.installed(begin(), language, language))
    check(!gate.installed(begin(), listOf("en-GB"), emptyList()))
    check(gate.finish(begin(), listOf("coffee")) == null)
    val stopped = ready()
    gate.stop()
    val live = ready()
    check(gate.finish(stopped, listOf("coffee")) == null && gate.current === live)
    check(gate.finish(live, listOf("Coffee then day hike")) == listOf(Errand.COFFEE, Errand.HIKE))
    check(gate.finish(live, listOf("coffee")) == null)
    check(gate.finish(ready(), listOf("coffee", "study")) == null)
    val expired = ready()
    now += 12_000
    check(gate.finish(expired, listOf("coffee")) == null)
    val interrupted = ready()
    safe = false
    check(!gate.live(interrupted) && gate.current == null)
    for (bad in listOf("send", "approve", "open maps", "stop", "coffee then coffee",
        "coffee\n", "study then send", "coffee then study then walk then lunch then fuel then workout",
        "walk; delete", "123", "coffee then", "a".repeat(101))) {
        check(LocalCommands.stops(bad) == null)
    }
    Errand.entries.forEach { check(LocalCommands.stops(it.title) == listOf(it)) }
    println("PASS  local vocabulary, consent, offline support, expiry, revocation and replay")
}
