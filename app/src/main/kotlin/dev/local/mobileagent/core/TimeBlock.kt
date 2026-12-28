package dev.local.mobileagent.core

import dev.local.mobileagent.perception.OWNER
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Purpose(val title: String) { FOCUS("Focus"), BREAK("Break"), STUDY("Study") }
enum class Length(val minutes: Long) { QUARTER(15), HALF(30), THREE_QUARTERS(45), HOUR(60), DOUBLE(120) }

// UTC avoids ambiguous or nonexistent local times. No device calendar is involved.
data class TimeBlock(val purpose: Purpose, val start: LocalDateTime, val length: Length) {
    init {
        require(start.year in 2000..2099 && start.minute % 15 == 0 && start.second == 0 && start.nano == 0)
    }
    val end: LocalDateTime get() = start.plusMinutes(length.minutes)
    val fields get() = "${purpose.title} · ${length.minutes} min · UTC\n" +
        "From ${start.format(format)}\nUntil ${end.format(format)}"
    val disclosure get() = "Create in-memory draft\n$OWNER\n$fields"
    val receipt get() = "Local draft\n$fields"

    companion object {
        private val format = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT)
            .withResolverStyle(java.time.format.ResolverStyle.STRICT)

        // Parse the displayed result independently. Reject even a changed end or extra whitespace.
        fun readReceipt(text: String): TimeBlock? = runCatching {
            require(text.length in 1..120)
            val lines = text.lines()
            val meta = lines[1].split(" · ")
            val block = TimeBlock(Purpose.entries.single { it.title == meta[0] },
                LocalDateTime.parse(lines[2].removePrefix("From "), format),
                Length.entries.single { "${it.minutes} min" == meta[1] })
            block.takeIf { it.receipt == text }
        }.getOrNull()
    }
}
