package dev.local.mobileagent.core

import dev.local.mobileagent.perception.*

object SafetyGate {
    fun allows(w: WindowState) = w.owner == OWNER && w.packageName == OWNER &&
        w.focused && w.foreground && w.supported && w.unlocked && w.stopAvailable &&
        w.protection == Protection.CLEAR

    fun allows(s: ScreenSnapshot): Boolean {
        if (!allows(s.window) || s.source != Source.OWNED || s.revision.value !in 0 until Long.MAX_VALUE ||
            s.nodes.size != 2 || s.nodes.any { it.identity === s.identity || !it.enabled || !it.visible ||
                !it.bounds.valid || it.clipped || !it.accessible || it.sensitive }) return false
        val (target, label) = s.nodes
        if (target.identity === label.identity || label.role != Role.LABEL || label.clickable ||
            label.checked != null) return false
        return when (s.screen) {
            Screen.TEST_PANEL -> s.fields == null && s.draft == null && target.id == NodeId.HIGHLIGHT &&
                label.id == NodeId.REFERENCE && target.role == Role.SWITCH && target.clickable && target.checked != null
            Screen.TIME_BLOCK -> s.fields != null && target.id == NodeId.FIELDS && label.id == NodeId.DRAFT &&
                target.role == Role.LABEL && !target.clickable && target.checked == null &&
                target.bounds.bottom <= label.bounds.top
            Screen.UNKNOWN -> false
        }
    }
}

object ResultVerifier {
    fun matches(before: ScreenSnapshot, after: ScreenSnapshot, changed: Boolean): Boolean {
        if (before === after || !SafetyGate.allows(before) || !SafetyGate.allows(after) || before.screen != after.screen ||
            before.identity !== after.identity || before.window != after.window) return false
        val expected = before.revision.value + if (changed) 1 else 0
        if (after.revision.value != expected) return false
        if (before.screen == Screen.TIME_BLOCK) return before.draft == null &&
            after.fields == before.fields && after.nodes == before.nodes &&
            after.draft == (if (changed) before.fields else null)
        return before.nodes[0].checked == false && after.nodes[0] == before.nodes[0].copy(checked = changed) &&
            after.nodes[1] == before.nodes[1]
    }
}
