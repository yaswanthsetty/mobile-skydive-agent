package dev.local.assistant.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class EventKind(val title: String, val venue: String? = null) {
    DESIGN("Design workshop", "Example Hall"), ROBOTICS("Robotics lab", "Sample Center"),
    FOCUS("Focus time"), BREAK("Break")
}
enum class Product(val title: String) { A("Laptop A"), B("Laptop B") }
enum class Priority(val label: String) { WEIGHT("lighter"), PRICE("less expensive") }
enum class Response(val body: String) {
    YES("Yes, I can review the outline."), LATER("I need more time to review the outline.")
}

// No arbitrary text, URIs, recipients or instructions from the source.
sealed interface Facts {
    data class Event(val kind: EventKind, val start: LocalDateTime, val minutes: Int, val zone: ZoneId) : Facts
    data class Compare(val first: Offer, val second: Offer, val priority: Priority) : Facts
    data class Message(val response: Response, val today: LocalDate, val hour: Int?) : Facts
}
data class Offer(val product: Product, val grams: Int?, val dollars: Int?)
enum class Operation(val label: String) {
    EVENT("Create event draft"), LIST("Create one-item list"), REPLY("Draft reply and reminder")
}
data class Draft(val operation: Operation, val source: String, val body: String)

// Pure, deterministic proposals. Missing or conflicting inputs require clarification.
object LocalPlanner {
    private val format = DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm", Locale.US)

    fun propose(facts: Facts): Draft? = when (facts) {
        is Facts.Event -> event(facts)
        is Facts.Compare -> compare(facts)
        is Facts.Message -> message(facts)
    }

    private fun event(f: Facts.Event): Draft? {
        if (f.minutes !in 1..480 || f.start.year !in 2000..2099 ||
            f.start.second != 0 || f.start.nano != 0) return null
        val end = f.start.plusMinutes(f.minutes.toLong())
        if (end.year > 2099) return null
        val rules = f.zone.rules
        // Reject ambiguous or nonexistent wall times, and durations across a clock change.
        val offset = rules.getValidOffsets(f.start).singleOrNull() ?: return null
        if (rules.getValidOffsets(end).singleOrNull() != offset) return null
        val place = listOfNotNull(f.kind.title, f.kind.venue).joinToString(" · ")
        val start = format.format(f.start)
        return Draft(Operation.EVENT, "$place\n$start · ${f.minutes} min · ${f.zone.id}",
            "$place\n$start – ${format.format(end)}\n${f.zone.id}")
    }

    private fun compare(f: Facts.Compare): Draft? {
        val a = f.first
        val b = f.second
        if (a.product == b.product || listOf(a, b).any {
                it.grams == null || it.grams !in 1..50000 || it.dollars == null || it.dollars !in 1..100000
            }) return null
        fun score(o: Offer) = if (f.priority == Priority.WEIGHT) checkNotNull(o.grams) else checkNotNull(o.dollars)
        if (score(a) == score(b)) return null
        val best = if (score(a) < score(b)) a else b
        fun line(o: Offer) = "${o.product.title} · ${o.grams} g · USD ${o.dollars}"
        return Draft(Operation.LIST, "${line(a)}\n${line(b)}\nChoose the ${f.priority.label} laptop",
            "1 item · ${line(best)}")
    }

    private fun message(f: Facts.Message): Draft? {
        if (f.hour == null || f.hour !in 0..23 || f.today.year !in 2000..2099) return null
        val whenDue = format.format(f.today.plusDays(1).atTime(f.hour, 0))
        return Draft(Operation.REPLY,
            "Can you review the outline?\nToday · ${f.today} · follow up tomorrow at ${f.hour}:00 UTC",
            "${f.response.body}\nFollow up · $whenDue UTC")
    }
}
