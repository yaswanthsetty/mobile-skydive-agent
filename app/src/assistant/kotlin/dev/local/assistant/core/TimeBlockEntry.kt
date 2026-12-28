package dev.local.assistant.core

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

sealed interface KeypadEntry {
    val prompt: String
    val active: String
    val summary: String
    fun clear()
    fun digit(number: Int): Boolean
    fun erase()
    fun next(): Boolean
}

// The clock is explicitly UTC. No inferred date, time zone or current time.
class TimeBlockEntry : KeypadEntry {
    private val fields = Array(3) { "" }
    private var cursor = 0
    private val widths = intArrayOf(8, 4, 3)
    private val names = listOf("Date (YYYYMMDD)", "UTC start (HHMM)", "Minutes (1–480)")
    override val prompt = "Time block · UTC · 5 min total"
    override val active get() = names[cursor]
    override val summary get() = "Date · ${display(0)}\nUTC · ${display(1)} · ${display(2)} min"
    private fun display(field: Int) = fields[field].ifEmpty { "—" }

    override fun clear() {
        fields.fill("")
        cursor = 0
    }

    override fun digit(number: Int): Boolean {
        if (number !in 0..9 || fields[cursor] == INVALID) return false
        val text = fields[cursor] + number
        if (text.length > widths[cursor] || (cursor == 2 && text.startsWith('0'))) {
            // An extra digit must not silently approve the previous value.
            fields[cursor] = INVALID
            return false
        }
        fields[cursor] = text
        return true
    }

    override fun erase() {
        fields[cursor] = if (fields[cursor] == INVALID) "" else fields[cursor].dropLast(1)
    }

    private fun date(): LocalDate? {
        val text = fields[0]
        if (text.length != 8) return null
        val year = text.take(4).toIntOrNull() ?: return null
        if (year !in 2000..2099) return null
        return try {
            LocalDate.of(year, text.substring(4, 6).toInt(), text.takeLast(2).toInt())
        } catch (_: DateTimeException) { null }
    }

    private fun time(): LocalTime? {
        val text = fields[1]
        if (text.length != 4) return null
        return try {
            LocalTime.of(text.take(2).toInt(), text.takeLast(2).toInt())
        } catch (_: DateTimeException) { null }
    }

    private fun minutes() = fields[2].toIntOrNull()?.takeIf { it in 1..480 }

    override fun next(): Boolean {
        val valid = when (cursor) {
            0 -> date() != null
            1 -> time() != null
            else -> minutes() != null
        }
        if (valid) cursor = (cursor + 1) % fields.size
        return valid
    }

    fun block(kind: EventKind): Facts.Event? {
        if (kind != EventKind.FOCUS && kind != EventKind.BREAK) return null
        val start = (date() ?: return null).atTime(time() ?: return null)
        return Facts.Event(kind, start, minutes() ?: return null, ZoneId.of("UTC"))
            .takeIf { LocalPlanner.propose(it) != null }
    }

    private companion object { const val INVALID = "Invalid" }
}
