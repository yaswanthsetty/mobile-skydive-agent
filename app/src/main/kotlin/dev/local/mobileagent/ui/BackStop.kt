package dev.local.mobileagent.ui

import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedDispatcher

// Only intercept Back during a review or a run. Releasing a gesture must never
// revive a cancelled approval or interrupt a newer run.
class BackStop(
    private val dispatcher: OnBackInvokedDispatcher,
    private val stop: () -> Unit
) {
    private var active: Callback? = null

    fun release() {
        val previous = active ?: return
        active = null
        dispatcher.unregisterOnBackInvokedCallback(previous)
    }

    fun watch(enabled: Boolean) {
        if (!enabled) {
            // Stop resets the UI at gesture start. Keep ownership until the
            // matching release so Android cannot also navigate on that press.
            if (active?.started != true) release()
            return
        }
        if (active?.started == false) return
        release()
        val callback = Callback()
        dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        active = callback
    }

    internal inner class Callback : OnBackAnimationCallback {
        var started = false
            private set

        fun begin() {
            if (active !== this || started) return
            started = true
            stop()
        }

        private fun finish() {
            if (active !== this) return
            release()
            if (!started) stop()
        }

        override fun onBackStarted(backEvent: BackEvent) = begin()
        override fun onBackInvoked() = finish()
        override fun onBackCancelled() = finish()
    }
}
