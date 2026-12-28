package dev.local.mobileagent

import dev.local.mobileagent.runtime.*
import dev.local.mobileagent.voice.*
import dev.local.mobileagent.reasoning.UserRequest

private class Speech : VoiceProvider {
    var allowed = true
    var local = true
    var releases = 0
    var stops = 0
    var onRelease: () -> Unit = {}
    lateinit var deliver: (() -> VoiceResult) -> Unit
    override fun permission() = if (allowed) Permission.GRANTED else Permission.DENIED
    override fun offline(mode: VoiceMode) = local
    override fun recognize(mode: VoiceMode, deliver: (() -> VoiceResult) -> Unit) { this.deliver = deliver }
    override fun speak(prompt: Prompt) = error("No speech output expected")
    override fun interrupt() { stops++ }
    override fun release() { releases++; onRelease() }
}

fun checkRuntime() {
    val full = Capabilities(true, true, true, true, memory = Memory.NORMAL, heat = Thermal.NORMAL, lowBattery = false)
    check(ResourceGovernor.decide(full).mode == RuntimeMode.FULL)
    for (input in listOf(full.copy(memory = Memory.CRITICAL), full.copy(heat = Thermal.SEVERE),
        full.copy(source = false), full.copy(interrupted = true)))
        check(ResourceGovernor.decide(input).mode == RuntimeMode.DISABLED)
    for (input in listOf(full.copy(memory = Memory.LOW), full.copy(heat = Thermal.WARM),
        full.copy(lowBattery = true), full.copy(capture = false), full.copy(speech = false))) {
        val decision = ResourceGovernor.decide(input)
        check(decision.mode == RuntimeMode.REDUCED && decision.reasons.isNotEmpty())
    }
    check(ResourceGovernor.decide(full.copy(model = false)).mode == RuntimeMode.GUIDED)
    for (mode in VoiceMode.entries) {
        var time = 0L
        val fake = Speech()
        val voice = VoiceSession(fake, { true }, { time })
        var results = 0
        var reads = 0
        val read = { reads++; VoiceResult.Request(UserRequest.ENABLE_HIGHLIGHT) }
        fun start() = voice.start(mode, true) { results++ }
        fake.allowed = false
        start()
        fake.allowed = true
        fake.local = false
        start()
        fake.local = true
        start()
        val old = fake.deliver
        voice.stop()
        start()
        old(read)
        time += 12000
        fake.deliver(read)
        start()
        fake.allowed = false
        fake.deliver(read)
        check(reads == 0 && results == 0)
        fake.allowed = true
        start()
        fake.deliver(read)
        fake.deliver(read)
        check(reads == 1 && results == 1 && fake.stops == fake.releases && fake.releases == 6)
        start()
        fake.local = false
        voice.poll()
        fake.local = true
        fake.deliver(read)
        check(reads == 1 && results == 1)
        start()
        fake.onRelease = voice::stop
        fake.deliver(read)
        check(reads == 2 && results == 1)
        fake.onRelease = { error("release failed") }
        start()
        fake.deliver(read)
        check(reads == 3 && results == 1)
        val stopped = fake.stops
        start()
        check(fake.stops == stopped && fake.releases == stopped)
    }
    println("PASS runtime modes, synthetic voice interruption, expiry, permission and release")
}
