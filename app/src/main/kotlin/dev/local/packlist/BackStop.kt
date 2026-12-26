package dev.local.packlist

import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedDispatcher

// Only intercept Back during a review or a run. Releasing a gesture must never
// revive a cancelled approval or interrupt a newer run.
class BackStop(
    private val dispatcher: OnBackInvokedDispatcher,
    private val stop: () -> Unit
) {
    private var active: OnBackAnimationCallback? = null

    fun watch(enabled: Boolean) {
        if (!enabled) {
            val previous = active ?: return
            active = null
            dispatcher.unregisterOnBackInvokedCallback(previous)
            return
        }
        if (active != null) return
        val callback = object : OnBackAnimationCallback {
            private fun interrupt() {
                if (active !== this) return
                watch(false)
                stop()
            }

            override fun onBackStarted(backEvent: BackEvent) = interrupt()
            override fun onBackInvoked() = interrupt()
            override fun onBackCancelled() = interrupt()
        }
        dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        active = callback
    }
}
