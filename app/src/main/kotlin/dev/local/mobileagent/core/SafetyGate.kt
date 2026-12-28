package dev.local.mobileagent.core

import dev.local.mobileagent.perception.*

object SafetyGate {
    fun allows(w: WindowState) = w.owner == OWNER && w.packageName == OWNER &&
        w.focused && w.foreground && w.supported && w.unlocked && w.stopAvailable &&
        w.protection == Protection.CLEAR

    fun allows(s: ScreenSnapshot): Boolean {
        if (!allows(s.window) || s.source != Source.OWNED || s.screen != Screen.TEST_PANEL ||
            s.revision.value !in 0 until Long.MAX_VALUE || s.nodes.map { it.id } != NodeId.entries) return false
        val (target, label) = s.nodes
        return target.identity !== label.identity && target.role == Role.SWITCH && target.clickable &&
            target.checked != null && label.role == Role.LABEL && !label.clickable && label.checked == null &&
            s.nodes.all { it.identity !== s.identity && it.enabled && it.visible && it.bounds.valid &&
                !it.clipped && it.accessible && !it.sensitive }
    }
}

object ResultVerifier {
    fun matches(before: ScreenSnapshot, after: ScreenSnapshot, changed: Boolean): Boolean {
        if (before === after || !SafetyGate.allows(before) || !SafetyGate.allows(after) || before.nodes[0].checked != false ||
            before.identity !== after.identity || before.window != after.window) return false
        val expected = before.revision.value + if (changed) 1 else 0
        return after.revision.value == expected && after.nodes[0] == before.nodes[0].copy(checked = changed) &&
            after.nodes[1] == before.nodes[1]
    }
}
