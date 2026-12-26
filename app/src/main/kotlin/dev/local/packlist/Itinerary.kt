package dev.local.packlist

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// All outbound strings are derived from this closed vocabulary and local times.
enum class Errand(val title: String, val minutes: Int, val search: String) {
    COFFEE("Coffee", 30, "coffee shops"),
    STUDY("Study", 60, "libraries"),
    GROCERIES("Groceries", 45, "grocery stores"),
    WALK("Walk", 30, "parks"),
    WORKOUT("Workout", 60, "gyms"),
    LUNCH("Lunch", 45, "restaurants"),
    HIKE("Day hike", 120, "hiking trails"),
    FUEL("Fuel", 15, "gas stations")
}

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM uuuu", Locale.ENGLISH)

data class Slot(val task: Errand, val start: LocalDateTime, val end: LocalDateTime) {
    val range get() = start.format(clockFormat) + "–" + end.format(clockFormat)
    val line get() = range + "  " + task.title
}

data class Itinerary(val slots: List<Slot>, val zone: ZoneId) {
    val day get() = slots.first().start.format(dayFormat)
    val title get() = slots.joinToString(" → ") { it.task.title }
    val description get() = slots.joinToString("\n") { it.line }
    val begin get() = slots.first().start.atZone(zone).toInstant()
    val end get() = slots.last().end.atZone(zone).toInstant()
}

object Planner {
    const val MAX_STOPS = 5
    val buffers = listOf(0, 10, 15, 30)

    fun suggestStart(now: Instant, zone: ZoneId): LocalDateTime {
        val local = LocalDateTime.ofInstant(now, zone)
        val next = local.withSecond(0).withNano(0).plusMinutes(30L - local.minute % 15)
        return if (next.hour >= 22 || next.toLocalDate() != local.toLocalDate())
            local.toLocalDate().plusDays(1).atTime(9, 0) else next
    }

    // Keep all times on one day and reject gaps, overlaps and offset transitions.
    fun plan(tasks: List<Errand>, start: LocalDateTime, buffer: Int, zone: ZoneId): Itinerary {
        require(tasks.size in 1..MAX_STOPS && tasks.distinct().size == tasks.size)
        require(buffer in buffers && start.second == 0 && start.nano == 0)
        val offset = zone.rules.getValidOffsets(start).singleOrNull()
        require(offset != null)
        var cursor = start
        val slots = tasks.map { task ->
            val slot = Slot(task, cursor, cursor.plusMinutes(task.minutes.toLong()))
            require(slot.end.toLocalDate() == start.toLocalDate())
            for (time in listOf(slot.start, slot.end)) {
                require(zone.rules.getValidOffsets(time).singleOrNull() == offset)
            }
            cursor = slot.end.plusMinutes(buffer.toLong())
            slot
        }
        return Itinerary(slots, zone)
    }
}
