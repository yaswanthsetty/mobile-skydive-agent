package dev.local.mobileagent.ui

import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

// Run on the host against the SDK interface, without starting an Android device.
private class Dispatcher : OnBackInvokedDispatcher {
    var installed: OnBackAnimationCallback? = null

    override fun registerOnBackInvokedCallback(priority: Int, callback: OnBackInvokedCallback) {
        check(priority == OnBackInvokedDispatcher.PRIORITY_DEFAULT && installed == null)
        installed = callback as OnBackAnimationCallback
    }

    override fun unregisterOnBackInvokedCallback(callback: OnBackInvokedCallback) {
        check(installed === callback)
        installed = null
    }
}

fun main() {
    val dispatcher = Dispatcher()
    var stops = 0
    val guard = BackStop(dispatcher) { stops++ }
    guard.watch(false)
    check(dispatcher.installed == null)
    guard.watch(true)
    guard.watch(true)
    val old = checkNotNull(dispatcher.installed)
    old.onBackInvoked()
    check(stops == 1 && dispatcher.installed == null)
    guard.watch(true)
    val current = checkNotNull(dispatcher.installed)
    old.onBackCancelled()
    old.onBackInvoked()
    check(stops == 1 && dispatcher.installed === current)
    current.onBackCancelled()
    check(stops == 2 && dispatcher.installed == null)
    guard.watch(true)
    val completed = checkNotNull(dispatcher.installed)
    guard.watch(false)
    completed.onBackInvoked()
    check(stops == 2 && dispatcher.installed == null)
    // The host SDK cannot construct a real BackEvent. Exercise the same
    // transition as onBackStarted, including the reset caused by cancel().
    lateinit var review: BackStop
    review = BackStop(dispatcher) { stops++; review.watch(false) }
    review.watch(true)
    val swipe = checkNotNull(dispatcher.installed)
    val begin = swipe.javaClass.getMethod("begin")
    begin.invoke(swipe)
    begin.invoke(swipe)
    check(stops == 3 && dispatcher.installed === swipe)
    swipe.onBackCancelled()
    check(stops == 3 && dispatcher.installed == null)
    review.watch(true)
    val press = checkNotNull(dispatcher.installed)
    begin.invoke(press)
    press.onBackInvoked()
    check(stops == 4 && dispatcher.installed == null)
    review.watch(true)
    val stale = checkNotNull(dispatcher.installed)
    begin.invoke(stale)
    review.watch(true)
    val replacement = checkNotNull(dispatcher.installed)
    stale.onBackInvoked()
    check(stops == 5 && replacement !== stale && dispatcher.installed === replacement)
    begin.invoke(replacement)
    review.release()
    check(stops == 6 && dispatcher.installed == null)
    println("PASS  Back callback registration, interruption, cancellation, stale events and release")
}
