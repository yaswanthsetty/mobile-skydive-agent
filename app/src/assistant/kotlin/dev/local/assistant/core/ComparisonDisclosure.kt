package dev.local.assistant.core

import dev.local.packlist.AGENT_PACKAGE
import dev.local.packlist.Environment
import dev.local.packlist.ReviewDeadline

// Offline contract only. There is no endpoint, transport or network client
// in this build. The sole receiver in the host tests accepts just the body.
class ComparisonDisclosure(private val elapsed: () -> Long) {
    class Review internal constructor(val body: String) {
        val preview = "Compare two offers · In-memory test receiver · No network endpoint\n$body"
    }

    private class Attempt(val source: Facts.Compare, val review: Review, val deadline: ReviewDeadline,
                          val expected: Product, var issued: Boolean = false)

    private var active: Attempt? = null

    fun stop() { active = null }

    fun request(source: Facts, environment: Environment, apps: Set<String>,
                consent: Boolean, requestedAssistance: Boolean): Review? {
        stop()
        if (!consent || !requestedAssistance || apps != setOf(AGENT_PACKAGE) ||
            !environment.allowsAgent() || source !is Facts.Compare ||
            LocalPlanner.propose(source) == null) return null
        val a = if (source.first.product == Product.A) source.first else source.second
        val b = if (source.second.product == Product.B) source.second else source.first
        // Generate from a closed schema. Never serialize Facts or an entire draft.
        val task = if (source.priority == Priority.WEIGHT) "lower_grams" else "lower_usd"
        fun score(o: Offer) = if (source.priority == Priority.WEIGHT) o.grams else o.dollars
        val first = score(a) ?: return null
        val second = score(b) ?: return null
        val review = Review("""{"task":"$task","a":$first,"b":$second}""")
        val deadline = ReviewDeadline.open(elapsed) ?: return null
        active = Attempt(source, review, deadline, if (first < second) Product.A else Product.B)
        return review
    }

    private fun live(attempt: Attempt, source: Facts, environment: Environment): Boolean =
        environment.allowsAgent() && attempt.source === source &&
            attempt.deadline.live() && active === attempt

    // A mismatched disclosure consumes this review. An old callback has no
    // authority over a newer review. Only the exact approved body is returned.
    fun approveOnce(review: Review, source: Facts, environment: Environment,
                    visiblePreview: String, approved: Boolean): String? {
        val attempt = active ?: return null
        if (attempt.review !== review || attempt.issued) return null
        if (!approved || visiblePreview != review.preview || !live(attempt, source, environment)) {
            stop()
            return null
        }
        attempt.issued = true
        return review.body
    }

    // A reply can agree with a local comparison. It cannot grant an action.
    fun complete(review: Review, source: Facts, environment: Environment, reply: String?): Product? {
        val attempt = active ?: return null
        if (attempt.review !== review || !attempt.issued) return null
        val valid = live(attempt, source, environment)
        stop()
        return attempt.expected.takeIf { valid && reply == it.name }
    }
}
