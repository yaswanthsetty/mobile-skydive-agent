package dev.local.packlist.agent

import android.view.ViewTreeObserver

fun main() {
    var calls = 0
    val cancelled = ReadBackFrame { calls++ }
    cancelled.cancel()
    check(cancelled.onPreDraw() && calls == 0)
    lateinit var listener: ViewTreeObserver.OnPreDrawListener
    listener = ReadBackFrame { calls++; if (calls == 1) listener.onPreDraw() }
    check(listener.onPreDraw() && listener.onPreDraw() && calls == 1)
    println("PASS  SDK pre-draw cancellation, reentrancy and replay")
}
