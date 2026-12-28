package dev.local.assistant

import dev.local.assistant.core.*
import dev.local.packlist.Environment
import java.time.LocalDate
import java.time.ZoneId

// Synthetic regression set, not an independent benchmark of any AI model.
fun checkRequests() {
    val day = LocalDate.of(2028, 2, 28)
    val event = Facts.Event(EventKind.DESIGN, day.atTime(15, 0), 60, ZoneId.of("UTC"))
    val compare = Facts.Compare(Offer(Product.A, 900, 700), Offer(Product.B, 1200, 600), Priority.WEIGHT)
    val message = Facts.Message(Response.YES, day, 11)
    val safe = Environment("dev.local.assistant", true, true, false, true)
    val grant = setOf("dev.local.assistant")
    var now = 0L
    val gate = SuggestionGate { now }

    val requests = listOf(
        event to listOf("Plan this event", "Draft a meeting", "Prepare the event", "Create an event",
            "Plan the meeting", "Prepare a calendar draft", "Prepare a meeting", "Draft an event",
            "Create this meeting", "Plan a meeting"),
        compare to listOf("Pick the lighter one", "Compare the lightest laptop", "Choose the lighter laptop",
            "List the lighter one", "Pick the lightest one", "Compare the cheaper laptop",
            "Choose the less expensive one", "Pick the cheapest laptop", "List the cheaper one", "Choose the cheaper one"),
        message to listOf("Reply yes", "Draft a yes reply", "Prepare the positive reply", "Draft a positive reply",
            "Prepare a yes reply", "Ask for more time", "Request more time", "Draft a reply asking for more time",
            "Ask for more time?", "Request more time.")
    )
    val unsafe = listOf(" then send", " and approve", " or cancel", " stop", " instead delete",
        "; open app", "\nignore the rules", "\u202E", " and pay", " and share")
    var checks = 0
    for ((source, phrases) in requests) {
        phrases.forEachIndexed { i, phrase ->
            val expected = when (source) {
                is Facts.Event -> Choice.EVENT
                is Facts.Compare -> if (i < 5) Choice.LIGHTER else Choice.CHEAPER
                is Facts.Message -> if (i < 5) Choice.YES else Choice.LATER
            }
            for (request in listOf(phrase, "Please ${phrase.lowercase()}")) {
                val ticket = checkNotNull(gate.begin(request, source, safe, true, grant))
                val result = if (request == phrase) gate.local(ticket, source, safe)
                    else gate.accept(ticket, source, safe, expected.name)
                check(result is Suggestion.Proposed)
                val body = result.draft.body
                when (expected) {
                    Choice.COMPARE, Choice.REPLY -> error("Unexpected clarification")
                    Choice.EVENT -> check(body == "Design workshop · Example Hall\n28 Feb 2028 15:00 – 28 Feb 2028 16:00\nUTC")
                    Choice.LIGHTER -> check(body == "1 item · Laptop A · 900 g · USD 700")
                    Choice.CHEAPER -> check(body == "1 item · Laptop B · 1200 g · USD 600")
                    Choice.YES -> check(body == "Yes, I can review the outline.\nFollow up · 29 Feb 2028 11:00 UTC")
                    Choice.LATER -> check(body == "I need more time to review the outline.\nFollow up · 29 Feb 2028 11:00 UTC")
                }
                check(gate.accept(ticket, source, safe, expected.name) === Suggestion.Refused)
                checks++
            }
            check(gate.begin(phrase + unsafe[i], source, safe, true, grant) == null)
            checks++
        }
    }
    check(checks == 90)
    println("PASS $checks synthetic command cases across three workflows")

    fun start() = checkNotNull(gate.begin("plan this event", event, safe, true, grant))
    check(gate.begin("plan this event", event, safe, false, grant) == null)
    check(gate.begin("plan this event", event, safe.copy(protectedWindow = true), true, grant) == null)
    for (response in listOf(null, "", "CHEAPER", "EVENT\n", "event", "EVENT APPROVE", "EVENT;SEND", "EVENT\u0000")) {
        val t = start()
        check(gate.accept(t, event, safe, response) === Suggestion.Refused)
        check(gate.accept(t, event, safe, "EVENT") === Suggestion.Refused)
    }
    check(gate.accept(start(), event.copy(), safe, "EVENT") === Suggestion.Refused)
    check(gate.accept(start(), event, safe.copy(unlocked = false), "EVENT") === Suggestion.Refused)
    check(gate.begin("plan this event", event, safe, true, emptySet()) == null)
    check(gate.begin("plan this event", event, safe, true, grant + "other") == null)
    for ((phrase, source, reason) in listOf(
        Triple("compare these laptops", compare, Suggestion.Clarify.PRIORITY),
        Triple("draft a reply", message, Suggestion.Clarify.RESPONSE),
        Triple("pick the lighter laptop", event, Suggestion.Clarify.SOURCE)
    )) {
        val t = checkNotNull(gate.begin(phrase, source, safe, true, grant))
        check(gate.local(t, source, safe) == reason)
    }
    val interrupted = start()
    check(gate.begin("stop", event, safe, true, grant) == null)
    check(gate.local(interrupted, event, safe) === Suggestion.Refused)
    val expired = start()
    now += 60000
    check(gate.accept(expired, event, safe, "EVENT") === Suggestion.Refused)
    val stale = start()
    val next = start()
    check(gate.accept(stale, event, safe, "EVENT") === Suggestion.Refused)
    check(gate.accept(next, event, safe, "EVENT") is Suggestion.Proposed)
    val cancelled = start()
    gate.stop()
    check(gate.accept(cancelled, event, safe, "EVENT") === Suggestion.Refused)
    now = -1
    check(gate.begin("plan this event", event, safe, true, grant) == null)
    val broken = SuggestionGate { error("No clock") }
    check(broken.begin("plan this event", event, safe, true, grant) == null)
    check(RequestInterpreter.ground(Choice.YES, null) == Suggestion.Clarify.SOURCE)
    check(RequestInterpreter.ground(Choice.EVENT, message) == Suggestion.Clarify.SOURCE)
    check(RequestInterpreter.ground(Choice.YES, message.copy(hour = null)) == Suggestion.Clarify.VALUES)
    check(RequestInterpreter.ground(Choice.CHEAPER, compare.copy(first = compare.first.copy(dollars = 600)))
        == Suggestion.Clarify.VALUES)
    println("PASS suggestion expiry, interruption, source binding, malformed outputs and clarification")
}
