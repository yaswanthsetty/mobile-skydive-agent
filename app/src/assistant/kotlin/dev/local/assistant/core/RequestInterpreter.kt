package dev.local.assistant.core

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.ReviewDeadline

// A planner result is never a ticket. Callers must still present the precise
// source, get both grants and use TaskSession for every requested local action.
sealed interface Suggestion {
    data class Proposed(val facts: Facts, val draft: Draft) : Suggestion
    enum class Clarify : Suggestion { SOURCE, VALUES, PRIORITY, RESPONSE }
    object Refused : Suggestion
}

enum class Choice { EVENT, LIGHTER, CHEAPER, YES, LATER, COMPARE, REPLY }

// Accept a single user turn, never instructions embedded in screen data.
// A suggestion can only refer to the current source. It carries no arguments.
object RequestInterpreter {
    private val words = Regex("[a-zA-Z]+(?: [a-zA-Z]+)*[.?]?")
    private val phrases = listOf(
        Regex("(?:plan|draft|prepare|create) (?:an? |the |this )?(?:event|meeting|calendar draft)") to Choice.EVENT,
        Regex("(?:choose|pick|list|compare) (?:the )?(?:lighter|lightest)(?: one| laptop)?") to Choice.LIGHTER,
        Regex("(?:choose|pick|list|compare) (?:the )?(?:cheaper|cheapest|less expensive)(?: one| laptop)?") to Choice.CHEAPER,
        Regex("(?:draft|prepare) (?:an? |the )?(?:yes|positive) reply|reply yes") to Choice.YES,
        Regex("compare (?:these |the )?laptops") to Choice.COMPARE,
        Regex("(?:draft|prepare) (?:a |the )?reply") to Choice.REPLY,
        Regex("(?:ask|request) (?:for )?more time|draft a reply asking for more time") to Choice.LATER
    )

    fun classify(utterance: String): Choice? {
        if (utterance.length !in 1..100 || !words.matches(utterance)) return null
        val normalized = utterance.lowercase().trimEnd('.', '?').removePrefix("please ")
        return phrases.singleOrNull { it.first.matches(normalized) }?.second
    }

    fun ground(choice: Choice, source: Facts?): Suggestion {
        if (source == null) return Suggestion.Clarify.SOURCE
        val selected = when (source) {
            is Facts.Event -> if (choice == Choice.EVENT) source else null
            is Facts.Compare -> when (choice) {
                Choice.COMPARE -> return Suggestion.Clarify.PRIORITY
                Choice.LIGHTER -> source.copy(priority = Priority.WEIGHT)
                Choice.CHEAPER -> source.copy(priority = Priority.PRICE)
                else -> null
            }
            is Facts.Message -> when (choice) {
                Choice.REPLY -> return Suggestion.Clarify.RESPONSE
                Choice.YES -> source.copy(response = Response.YES)
                Choice.LATER -> source.copy(response = Response.LATER)
                else -> null
            }
        } ?: return Suggestion.Clarify.SOURCE
        val draft = LocalPlanner.propose(selected) ?: return Suggestion.Clarify.VALUES
        return Suggestion.Proposed(selected, draft)
    }
}

// Future asynchronous classifiers may only echo one canonical choice.
// Never accept a model-provided recipient, rewritten payload or approval.
// Source objects are immutable. A fresh observation supersedes an older
// instance even when all its visible values happen to be identical.
class SuggestionGate(private val now: () -> Long) {
    class Turn internal constructor(internal val source: Facts, internal val choice: Choice, internal val deadline: ReviewDeadline)
    private var current: Turn? = null

    fun stop() { current = null }

    fun begin(request: String, source: Facts, environment: Environment, consent: Boolean,
              apps: Set<String>): Turn? {
        stop()
        if (!consent || apps != setOf(AGENT_PACKAGE) || !environment.allowsAgent()) return null
        val choice = RequestInterpreter.classify(request) ?: return null
        return Turn(source, choice, ReviewDeadline.open(now) ?: return null).also { current = it }
    }

    fun local(turn: Turn, source: Facts, environment: Environment) =
        accept(turn, source, environment, turn.choice.name)

    fun accept(turn: Turn, source: Facts, environment: Environment, response: String?): Suggestion {
        if (current !== turn) return Suggestion.Refused
        stop()
        if (source !== turn.source || !environment.allowsAgent() ||
            !turn.deadline.live() || response != turn.choice.name)
            return Suggestion.Refused
        return RequestInterpreter.ground(turn.choice, source)
    }
}
