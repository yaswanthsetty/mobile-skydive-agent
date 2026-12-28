package dev.local.mobileagent.perception

import dev.local.mobileagent.core.TimeBlock
import java.util.Collections

const val OWNER = "dev.local.mobileagent"
enum class Source { OWNED, COOPERATING }
enum class Screen { TEST_PANEL, TIME_BLOCK, UNKNOWN }
enum class NodeId(val label: String) { HIGHLIGHT("Highlight"), REFERENCE("Reference"), FIELDS("Fields"), DRAFT("Draft") }
enum class Role { SWITCH, LABEL }
enum class Protection { CLEAR, SECURE, SENSITIVE, UNKNOWN }

// Opaque lifetime tokens use referential equality, including after recreation.
class Identity
@JvmInline value class SourceRevision(val value: Long)
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val valid get() = left >= 0 && top >= 0 && right > left && bottom > top
}
data class ScreenNode(
    val id: NodeId, val identity: Identity, val role: Role, val enabled: Boolean,
    val visible: Boolean, val clickable: Boolean, val checked: Boolean?,
    val bounds: Bounds, val clipped: Boolean, val accessible: Boolean, val sensitive: Boolean
) {
    val label get() = id.label
}
data class WindowState(val owner: String, val packageName: String, val foreground: Boolean,
    val focused: Boolean, val supported: Boolean, val unlocked: Boolean, val protection: Protection,
    val stopAvailable: Boolean)

class ScreenSnapshot(val source: Source, val identity: Identity, val revision: SourceRevision,
    val screen: Screen, val window: WindowState, nodes: List<ScreenNode>,
    val fields: TimeBlock? = null, val draft: TimeBlock? = null) {
    val nodes: List<ScreenNode> = Collections.unmodifiableList(ArrayList(nodes))
}
