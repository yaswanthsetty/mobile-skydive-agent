package dev.local.mobileagent.ui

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
