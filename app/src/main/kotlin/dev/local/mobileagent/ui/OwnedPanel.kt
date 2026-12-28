package dev.local.mobileagent.ui

import android.graphics.Rect
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import dev.local.mobileagent.actions.*
import dev.local.mobileagent.perception.*

class OwnedPanel(
    private val root: LinearLayout, private val target: Switch, private val reference: TextView,
    private val inspectWindow: () -> WindowState, private val usable: (TextView) -> Boolean,
    private val override: () -> Unit
) : OwnedSurfaceProvider, ActionAdapter {
    private val source = Identity()
    private val control = Identity()
    private val marker = Identity()
    private var revision = 0L
    private var issuing = false

    init {
        target.setOnCheckedChangeListener { _, _ ->
            revision++
            if (!issuing) override()
        }
    }

    override fun window(): WindowState {
        val state = inspectWindow()
        if (root.childCount != 2 || root.getChildAt(0) !== target || root.getChildAt(1) !== reference)
            return state.copy(supported = false)
        // Screen the entire panel before inspecting either label or toggle value.
        if (target.isAccessibilityDataSensitive || reference.isAccessibilityDataSensitive)
            return state.copy(protection = Protection.SENSITIVE)
        return state
    }
    private fun node(v: TextView, id: NodeId, token: Identity): ScreenNode {
        check(usable(v) && v.text == id.label)
        val box = Rect()
        check(v.getGlobalVisibleRect(box))
        return ScreenNode(id, token, if (v === target) Role.SWITCH else Role.LABEL,
            v.isEnabled, v.isShown, v.isClickable, (v as? Switch)?.isChecked,
            Bounds(box.left, box.top, box.right, box.bottom), box.width() != v.width || box.height() != v.height,
            true, v.isAccessibilityDataSensitive)
    }

    override fun observe(): ScreenSnapshot {
        val state = window()
        check(dev.local.mobileagent.core.SafetyGate.allows(state))
        return ScreenSnapshot(Source.OWNED, source, SourceRevision(revision), Screen.TEST_PANEL, state,
            listOf(node(target, NodeId.HIGHLIGHT, control), node(reference, NodeId.REFERENCE, marker)))
    }

    override fun execute(): ActionOutcome {
        check(!issuing && !target.isChecked)
        issuing = true
        try {
            target.performClick()
            return ActionOutcome.LOCAL
        } finally { issuing = false }
    }
}
