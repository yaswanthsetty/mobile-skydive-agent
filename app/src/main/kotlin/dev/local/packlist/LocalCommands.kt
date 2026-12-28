package dev.local.packlist

// Single-turn device-local proposal. There is deliberately no approval, app,
// free text, arbitrary argument or execution result in the output grammar.
object LocalCommands {
    private val overrideWord = Regex("""(?i)(?<![\p{L}\p{N}])(stop|cancel)(?![\p{L}\p{N}])""")

    // Partial results are untrusted and can only end a turn. Never act on
    // partial stop names or keep a transcript between callbacks.
    fun interrupt(alternatives: List<String>?): Boolean {
        if (alternatives == null || alternatives.size !in 1..5) return true
        return alternatives.any { it.length !in 1..100 || it.isBlank() ||
            it.any { c -> c !in ' '..'~' } || overrideWord.containsMatchIn(it) }
    }

    fun stops(phrase: String): List<Errand>? {
        if (phrase.length !in 1..100 || phrase.any { it !in 'A'..'Z' && it !in 'a'..'z' && it != ' ' }) return null
        val words = phrase.trim().lowercase().split(" then ")
        if (words.size !in 1..Planner.MAX_STOPS) return null
        val tasks = words.map { word ->
            Errand.entries.singleOrNull { it.title.lowercase() == word } ?: return null
        }
        return tasks.takeIf { it.distinct().size == it.size }
    }
}

// A normal API return does not prove hardware shutdown. An exception is a
// stronger signal: quarantine this preview and discard any proposed result.
class RecognitionCleanup {
    var failed = false
        private set

    fun close(cancel: () -> Unit, destroy: () -> Unit) {
        try {
            cancel()
        } catch (_: Exception) {
            failed = true
        } finally {
            try { destroy() } catch (_: Exception) { failed = true }
        }
    }
}

class VoiceGate(private val now: () -> Long, private val safe: () -> Boolean) {
    class Run internal constructor(internal val deadline: ReviewDeadline)
    var current: Run? = null
        private set
    private var ready = false
    private var generation = Any()

    fun stop() {
        generation = Any()
        current = null
        ready = false
    }

    fun begin(consent: Boolean, ownAppOnly: Boolean): Run? {
        stop()
        if (!consent || !ownAppOnly) return null
        val attempt = generation
        val run = Run(ReviewDeadline.open(12_000L, now) ?: return null)
        if (!permitted() || !run.deadline.live() || generation !== attempt) return null
        current = run
        return run
    }

    fun live(run: Run): Boolean {
        if (current !== run) return false
        val valid = run.deadline.live() && permitted() && run.deadline.live()
        if (!valid && current === run) stop()
        return current === run
    }

    private fun permitted() = try { safe() } catch (_: Exception) { false }

    fun installed(run: Run, local: List<String>, online: List<String>): Boolean {
        if (!live(run)) return false
        if (ready || online.isNotEmpty() || local.none { it.equals("en-US", true) }) {
            stop()
            return false
        }
        if (!live(run)) return false
        ready = true
        return true
    }

    // Keep Android's result bundle unopened until the session is safe and
    // listening. A partial can only continue or interrupt this same session.
    fun partial(run: Run, read: () -> List<String>?): Boolean {
        if (!live(run)) return false
        val interrupt = !ready || try { LocalCommands.interrupt(read()) } catch (_: Exception) { true }
        if (interrupt && current === run) stop()
        return live(run)
    }

    fun finish(run: Run, read: () -> List<String>?, release: () -> Boolean): List<Errand>? {
        if (!live(run)) return null
        // Consume before touching the result or service. Ignore late callbacks,
        // but Stop and a new run must still revoke a return during teardown.
        val attempt = generation
        val listening = ready
        current = null
        ready = false
        return try {
            if (!listening) return null
            val result = read()?.singleOrNull()?.let(LocalCommands::stops) ?: return null
            if (generation !== attempt || !release() || generation !== attempt ||
                !run.deadline.live() || !permitted() || !run.deadline.live() ||
                generation !== attempt) null else result
        } catch (_: Exception) {
            null
        }
    }
}
