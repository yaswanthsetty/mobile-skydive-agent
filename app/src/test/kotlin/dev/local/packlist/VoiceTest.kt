package dev.local.packlist

private fun VoiceGate.finish(run: VoiceGate.Run, alternatives: List<String>, release: () -> Boolean = { true }) =
    finish(run, { alternatives }, release)

fun main() {
    var now = 0L
    var safe = true
    val gate = VoiceGate({ now }, { safe })
    val language = listOf("en-US")
    fun begin() = checkNotNull(gate.begin(true, true))
    fun ready() = begin().also { check(gate.installed(it, language, emptyList())) }
    val noClock = VoiceGate({ error("unavailable") }, { true })
    check(noClock.begin(true, true) == null)
    now = -1
    check(gate.begin(true, true) == null)
    for (partial in listOf(true, false)) {
        now = 1
        val turn = ready()
        now += 20
        check(gate.live(turn))
        now--
        var reads = 0
        val payload = { reads++; listOf("coffee") }
        if (partial) check(!gate.partial(turn, payload))
        else check(gate.finish(turn, payload, { true }) == null)
        check(gate.current == null && reads == 0)
    }
    now = 0
    val rollback = ready()
    now = 100
    check(gate.finish(rollback, listOf("coffee")) { now--; true } == null)
    now = 0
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
    for (phrase in listOf("STOP!", "coffee then stop", "please CANCEL", "stop, now",
        "coffee—cancel", " ", "a".repeat(101))) {
        check(LocalCommands.interrupt(listOf("walk", phrase)))
    }
    check(LocalCommands.interrupt(null) && LocalCommands.interrupt(emptyList()))
    check(LocalCommands.interrupt(List(6) { "walk" }))
    check(!LocalCommands.interrupt(listOf("coffee then study", "nonstop", "cancellation")))
    val broken = VoiceGate({ now }, { error("missing platform state") })
    check(broken.begin(true, true) == null)
    var probes = 0
    val delayed = VoiceGate({ now }, { if (++probes == 2) now += 12_000; true })
    val late = checkNotNull(delayed.begin(true, true))
    check(!delayed.installed(late, language, emptyList()) && delayed.current == null)
    lateinit var revoked: VoiceGate
    revoked = VoiceGate({ now }, { revoked.stop(); true })
    check(revoked.begin(true, true) == null && revoked.current == null)
    val slowSetup = VoiceGate({ now }, { now += 12_000; true })
    check(slowSetup.begin(true, true) == null && slowSetup.current == null)
    safe = true
    val proposal = listOf("coffee")
    check(gate.finish(ready(), proposal) { now += 12_000; true } == null)
    check(gate.finish(ready(), proposal) { gate.stop(); true } == null)
    check(gate.finish(ready(), proposal) { false } == null)
    check(gate.finish(ready(), proposal) { error("service failure") } == null)
    check(gate.finish(ready(), proposal) { safe = false; true } == null)
    safe = true
    val closing = ready()
    var releases = 0
    check(gate.finish(closing, proposal) {
        releases++
        check(gate.finish(closing, proposal) { releases++; true } == null)
        true
    } == listOf(Errand.COFFEE))
    check(releases == 1 && gate.current == null)
    check(gate.finish(ready(), proposal) { ready(); true } == null)
    check(gate.current != null)
    gate.stop()
    println("PASS  voice setup and teardown cancellation, deadline and nested callbacks")
    var reads = 0
    val read = { reads++; proposal }
    for (partial in listOf(false, true)) {
        fun rejected(run: VoiceGate.Run) {
            if (partial) check(!gate.partial(run, read))
            else check(gate.finish(run, read) { true } == null)
            check(reads == 0)
        }
        rejected(begin()) // Support has not been established.
        val unsafe = ready()
        safe = false
        rejected(unsafe)
        safe = true
        val old = ready()
        now += 12_000
        rejected(old)
        val superseded = ready()
        val replacement = ready()
        rejected(superseded)
        check(gate.current === replacement)
        gate.stop()
        rejected(replacement)
    }
    val listening = ready()
    check(gate.partial(listening, read) && reads == 1)
    check(!gate.partial(listening) { listOf("coffee", "cancel") } && gate.current == null)
    check(!gate.partial(ready()) { error("bad bundle") } && gate.current == null)
    check(!gate.partial(ready()) { now += 12_000; proposal } && gate.current == null)
    check(!gate.partial(ready()) { gate.stop(); proposal } && gate.current == null)
    check(!gate.partial(ready()) { listOf("st\u200Bop") } && gate.current == null)
    var staleRelease = false
    check(gate.finish(ready(), { gate.stop(); proposal }) { staleRelease = true; true } == null)
    check(!staleRelease)
    check(gate.finish(ready(), { error("bad bundle") }) { true } == null && gate.current == null)
    println("PASS  protected, premature, expired and superseded voice payloads remain unread")
    for (cancelFails in listOf(false, true)) for (destroyFails in listOf(false, true)) {
        val cleanup = RecognitionCleanup()
        val calls = mutableListOf<String>()
        cleanup.close(
            { calls += "cancel"; if (cancelFails) error("cancel") },
            { calls += "destroy"; if (destroyFails) error("destroy") })
        check(calls == listOf("cancel", "destroy"))
        cleanup.close({}, {})
        check(cleanup.failed == (cancelFails || destroyFails))
    }
    println("PASS  partial voice interruption, slow safety checks and cleanup failures")
    println("PASS  local vocabulary, consent, offline support, expiry, revocation and replay")
}
