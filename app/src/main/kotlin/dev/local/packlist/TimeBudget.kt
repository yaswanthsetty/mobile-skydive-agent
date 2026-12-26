package dev.local.packlist

import java.time.Duration

// A producer can only suggest a subset of the user's stops. A candidate never
// contains a package, URI, executable instruction, time or arbitrary text field.
data class Candidate(val complete: Boolean, val refused: Boolean, val fields: Map<String, Any?>)

class TimeBudget(val original: Itinerary, val minutes: Int, required: Set<Errand> = emptySet()) {
    private val tasks = original.slots.map { it.task }
    private val mustKeep = required.toSet()
    val requiredTitles = tasks.filter { it in mustKeep }.joinToString { it.title }
    private val buffer = original.slots.zipWithNext().firstOrNull()?.let { (a, b) ->
        Duration.between(a.end, b.start).toMinutes().toInt()
    } ?: 0

    init {
        require(minutes in 1..1440)
        require(tasks.containsAll(mustKeep))
        require(original == Planner.plan(tasks, original.slots.first().start, buffer, original.zone))
    }

    // At most 31 nonempty subsets. Prefer the most stops, then earlier selections.
    fun suggest(): Candidate? {
        var best = emptyList<Errand>()
        for (mask in (1 shl tasks.size) - 1 downTo 1) {
            val subset = tasks.filterIndexed { index, _ -> mask and (1 shl (tasks.lastIndex - index)) != 0 }
            val duration = subset.sumOf { it.minutes } + (subset.size - 1) * buffer
            if (subset.size > best.size && duration <= minutes && subset.containsAll(mustKeep)) best = subset
        }
        if (best.isEmpty()) return null
        return Candidate(true, false, mapOf("stops" to best.map { it.name }))
    }

    // Recompute the schedule locally even for our deterministic producer.
    fun validate(candidate: Candidate?, current: Itinerary?): Itinerary? {
        if (current != original || candidate == null || !candidate.complete || candidate.refused ||
            candidate.fields.keys != setOf("stops")) return null
        val names = candidate.fields["stops"] as? List<*> ?: return null
        if (names.size !in 1..tasks.size) return null
        val kept = tasks.filter { it.name in names }
        if (kept.map { it.name } != names || !kept.containsAll(mustKeep)) return null
        val result = Planner.plan(kept, original.slots.first().start, buffer, original.zone)
        return result.takeIf { Duration.between(it.begin, it.end).toMinutes() <= minutes }
    }
}
