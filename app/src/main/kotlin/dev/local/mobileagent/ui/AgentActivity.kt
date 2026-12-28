package dev.local.mobileagent.ui

import android.content.Intent
import android.os.Bundle
import dev.local.mobileagent.core.SafetyGate

class AgentActivity : SafetyActivity() {
    override fun cancel() = Unit
    override fun running() = false
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val page = installPage("Mobile Agent")
        stop.setOnClickListener { finish() }
        status.text = "Guided mode · Offline"
        page.addView(label("Synthetic panel only. Voice, models and screen capture are unavailable.", 17))
        val text = "Open test panel"
        val open = action(text, green) {}
        open.setOnClickListener {
            if (runCatching { SafetyGate.allows(windowState(page)) && fullyVisible(open) &&
                    exposed(open) && open.text == text }.getOrDefault(false))
                startActivity(Intent(this, ReviewActivity::class.java))
        }
        page.addView(open)
    }
}
