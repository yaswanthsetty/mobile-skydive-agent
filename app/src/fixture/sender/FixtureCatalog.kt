package dev.local.packlist

import java.time.LocalDateTime

// Compile instead of AppCatalog.kt in the isolated sender only.
const val AGENT_PACKAGE = "dev.local.dayplan.sender"
const val APP_TITLE = "Dayplan test"
fun initialStart(): LocalDateTime = LocalDateTime.of(2035, 1, 15, 9, 0)

enum class Destination(val title: String, val pkg: String) {
    FIXTURE("Test receiver", "dev.local.dayplan.receiver");

    companion object {
        val search: Destination? = null
        val calendars = listOf(FIXTURE)
    }
}

// The sender can only disclose these exact, synthetic drafts. No user-edited
// times, reordered stops, title, buffer or other app may leave this build.
internal fun fixtureDraft(request: Request): Boolean {
    if (request !is Request.Draft || request.app != Destination.FIXTURE) return false
    val stops = listOf(Errand.COFFEE, Errand.STUDY)
    return (1..2).any { count ->
        request == Request.Draft(Destination.FIXTURE,
            Planner.plan(stops.take(count), initialStart(), 15, request.zone))
    }
}
