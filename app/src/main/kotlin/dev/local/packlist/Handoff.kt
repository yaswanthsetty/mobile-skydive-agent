package dev.local.packlist

import java.time.Instant
import java.time.ZoneId

enum class Destination(val title: String, val pkg: String) {
    MAPS("Google Maps", "com.google.android.apps.maps"),
    GOOGLE("Google Calendar", "com.google.android.calendar"),
    SAMSUNG("Samsung Calendar", "com.samsung.android.calendar")
}

sealed interface Request {
    val app: Destination
    data class Search(val task: Errand) : Request {
        override val app = Destination.MAPS
    }

    // Copy the rendered values. Later edits must never change an approved payload.
    data class Draft private constructor(
        override val app: Destination,
        val title: String,
        val description: String,
        val begin: Instant,
        val end: Instant,
        val zone: ZoneId
    ) : Request {
        constructor(app: Destination, plan: Itinerary) :
            this(app, plan.title, plan.description, plan.begin, plan.end, plan.zone)
        init { require(app != Destination.MAPS && begin < end) }
    }
}

// Local identity snapshot for the exact handler selected by Android.
data class HandlerId(
    val pkg: String, val activity: String, val uid: Int, val updated: Long, val signer: String
)

interface Gateway {
    fun environment(): Environment
    fun resolve(request: Request): HandlerId?
    // Build and validate the message without dispatching. The returned operation
    // is private to this approval attempt and is never retained for a retry.
    fun stage(request: Request, target: HandlerId): () -> Unit
}

class Handoff(
    private val gateway: Gateway,
    private val elapsed: () -> Long,
    private val wall: () -> Instant,
    private val zone: () -> ZoneId
) {
    class Ticket internal constructor(val request: Request, val target: HandlerId, val expires: Long)
    var pending: Ticket? = null
        private set
    private var generation = Any()

    fun stop() {
        generation = Any()
        pending = null
    }

    private fun safe(request: Request, expires: Long): Boolean {
        if (!gateway.environment().allowsAgent() || elapsed() >= expires) return false
        if (request is Request.Draft && (request.zone != zone() || request.begin <= wall())) return false
        return elapsed() < expires
    }

    fun prepare(request: Request, consent: Boolean, allowed: Set<String>): Ticket? {
        stop()
        if (!consent || allowed != setOf(request.app.pkg)) return null
        val attempt = generation
        val expires = elapsed() + TIME_LIMIT_MS
        return try {
            if (!safe(request, expires) || attempt !== generation) return null
            val id = gateway.resolve(request) ?: return null
            // This name is shown verbatim in the recipient preview. Refuse
            // control characters, bidi overrides and ambiguous identifiers.
            if (id.pkg != request.app.pkg || id.activity.length !in 1..255 ||
                !id.activity.matches(Regex("[A-Za-z_$][A-Za-z0-9_$]*(?:[.][A-Za-z_$][A-Za-z0-9_$]*)*")) ||
                id.signer.isBlank() || id.uid < 0 || id.updated <= 0 ||
                !safe(request, expires) || attempt !== generation) return null
            Ticket(request, id, expires).also { pending = it }
        } catch (_: Exception) {
            null
        }
    }

    fun poll(ticket: Ticket) {
        if (pending !== ticket) return
        try {
            if (!safe(ticket.request, ticket.expires)) stop()
        } catch (_: Exception) {
            stop()
        }
    }

    // True means only that the platform launch call returned normally.
    fun approve(ticket: Ticket, displayed: Request, stillVisible: () -> Boolean): Boolean {
        if (pending !== ticket) return false
        // Consume before entering any adapter. Stop must still be able to
        // invalidate a lookup in progress, even when no ticket is pending.
        pending = null
        val attempt = generation
        return try {
            if (ticket.request != displayed || !safe(displayed, ticket.expires) ||
                attempt !== generation || gateway.resolve(displayed) != ticket.target ||
                !safe(displayed, ticket.expires) || attempt !== generation) return false
            val dispatch = gateway.stage(displayed, ticket.target)
            // Final gate follows resolution AND intent construction. A callback
            // during either may have revoked authority or outlived the review.
            if (attempt !== generation || !stillVisible() || attempt !== generation ||
                !safe(displayed, ticket.expires) || attempt !== generation) return false
            dispatch()
            true
        } catch (_: Exception) {
            false
        } finally {
            stop()
        }
    }
}

// The launcher receives both external receipts and private voice suggestions.
// Correlate exactly once before reading data. Only the next unused code may
// survive recreation. A code never grants permission to perform another action.
class ReturnGate(startAt: Int = 1) {
    sealed interface Source {
        data class External(val app: Destination) : Source
        object Voice : Source
    }

    var nextCode = startAt
        private set
    private var pending: Source? = null

    fun reserve(source: Source): Int {
        check(pending == null && nextCode in 1..65535)
        pending = source
        return nextCode++
    }

    fun take(code: Int): Source? {
        if (code != nextCode - 1) return null
        val source = pending
        pending = null
        return source
    }

    fun discard() { pending = null }
}

enum class Receipt {
    INSERT_REPORTED, UNVERIFIED;

    companion object {
        // No provider read, URI retention, or trust in arbitrary returned extras.
        fun classify(app: Destination, ok: Boolean, uri: String?): Receipt {
            if (app == Destination.MAPS || !ok || uri == null || uri.length > 80) return UNVERIFIED
            val id = Regex("content://com[.]android[.]calendar/events/([1-9][0-9]{0,18})")
                .matchEntire(uri)?.groupValues?.get(1)?.toLongOrNull()
            return if (id != null) INSERT_REPORTED else UNVERIFIED
        }
    }
}
