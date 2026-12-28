package dev.local.mobileagent.runtime

enum class RuntimeMode { FULL, REDUCED, GUIDED, DISABLED }
enum class Thermal { NORMAL, WARM, SEVERE, UNKNOWN }
enum class Memory { NORMAL, LOW, CRITICAL, UNKNOWN }
enum class Reason { INTERRUPTED, NO_SOURCE, MEMORY, HEAT, LOW_BATTERY, NO_MODEL, NO_SPEECH, NO_CAPTURE }
data class Capabilities(
    val source: Boolean, val model: Boolean = false, val speech: Boolean = false,
    val capture: Boolean = false, val interrupted: Boolean = false,
    val memory: Memory = Memory.UNKNOWN, val heat: Thermal = Thermal.UNKNOWN,
    val lowBattery: Boolean = true
)
fun interface CapabilityProbe { fun read(): Capabilities }
data class Decision(val mode: RuntimeMode, val reasons: Set<Reason>)

object ResourceGovernor {
    fun decide(c: Capabilities): Decision {
        val reasons = buildSet {
            if (c.interrupted) add(Reason.INTERRUPTED)
            if (!c.source) add(Reason.NO_SOURCE)
            if (c.memory != Memory.NORMAL) add(Reason.MEMORY)
            if (c.heat != Thermal.NORMAL) add(Reason.HEAT)
            if (c.lowBattery) add(Reason.LOW_BATTERY)
            if (!c.model) add(Reason.NO_MODEL)
            if (!c.speech) add(Reason.NO_SPEECH)
            if (!c.capture) add(Reason.NO_CAPTURE)
        }
        val mode = when {
            c.interrupted || !c.source || c.memory == Memory.CRITICAL || c.heat == Thermal.SEVERE ->
                RuntimeMode.DISABLED
            !c.model || c.heat == Thermal.UNKNOWN || c.memory == Memory.UNKNOWN -> RuntimeMode.GUIDED
            reasons.isNotEmpty() -> RuntimeMode.REDUCED
            else -> RuntimeMode.FULL
        }
        return Decision(mode, reasons)
    }
}
