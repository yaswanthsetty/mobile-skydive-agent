package dev.local.assistant

import dev.local.assistant.core.EntryLifetime

fun checkLifetime() {
    var time = 1000L
    val lifetime = EntryLifetime { time }
    val callbacks = mutableListOf<Runnable>()
    var resets = 0
    fun input() = lifetime.onInput({ callback, delay ->
        check(delay == 300000L)
        callbacks.add(callback)
    }) { resets++ }

    check(!lifetime.live() && input())
    time += 299999
    check(input() && callbacks.size == 1)
    time++
    check(!input() && !lifetime.live())
    check(input())
    callbacks.first().run()
    check(resets == 0 && lifetime.live())
    callbacks.last().run()
    callbacks.last().run()
    check(resets == 1 && !lifetime.live())

    check(input())
    lifetime.clear()
    callbacks.last().run()
    check(resets == 1 && !lifetime.live())
    check(!lifetime.onInput({ _, _ -> false }) { error("Unexpected delivery") })
    check(!lifetime.live())
    check(!lifetime.onInput({ _, _ -> error("scheduler unavailable") }) { error("unexpected expiry") })
    val broken = EntryLifetime { error("clock unavailable") }
    check(!broken.onInput({ _, _ -> true }) {} && !broken.live())
    check(input())
    time += 10
    check(lifetime.live())
    time--
    check(!lifetime.live())
    time = -1
    check(!input())
    println("PASS absolute keypad lifetime, stale callbacks, Stop, scheduling and clock failure")
}
