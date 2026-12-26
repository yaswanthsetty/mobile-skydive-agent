package dev.local.packlist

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
    println("PASS  Back callback registration, interruption, cancellation, stale events and release")
}
