package dev.local.packlist

import java.time.Instant
import java.time.ZoneId

const val AGENT_PACKAGE = "dev.local.packlist"
const val APP_TITLE = "Dayplan"

fun initialStart() = Planner.suggestStart(Instant.now(), ZoneId.systemDefault())

enum class Destination(val title: String, val pkg: String) {
    MAPS("Google Maps", "com.google.android.apps.maps"),
    GOOGLE("Google Calendar", "com.google.android.calendar"),
    SAMSUNG("Samsung Calendar", "com.samsung.android.calendar");

    companion object {
        val search: Destination? = MAPS
        val calendars = listOf(GOOGLE, SAMSUNG)
    }
}
