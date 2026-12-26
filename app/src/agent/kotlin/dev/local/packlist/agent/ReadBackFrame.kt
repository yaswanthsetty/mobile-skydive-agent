package dev.local.packlist.agent

import android.view.ViewTreeObserver

class ReadBackFrame(private val check: () -> Unit) : ViewTreeObserver.OnPreDrawListener {
    private var active = true
    fun cancel() { active = false }
    override fun onPreDraw(): Boolean {
        if (active) {
            cancel()
            check()
        }
        return true
    }
}
