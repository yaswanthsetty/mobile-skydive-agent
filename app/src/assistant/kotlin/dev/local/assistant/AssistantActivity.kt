package dev.local.assistant

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import dev.local.assistant.core.*
import dev.local.packlist.GuardedActivity
import java.time.LocalDate
import java.time.ZoneId

internal enum class Sample(val title: String) {
    EVENT("Plan a workshop"), LAB("Plan a lab visit"),
    WEIGHT("Compare by weight"), PRICE("Compare by price"),
    YES("Reply yes"), LATER("Ask for more time");

    fun facts(): Facts {
        val day = LocalDate.of(2027, 5, 14)
        return when (this) {
            EVENT, LAB -> Facts.Event(if (this == EVENT) Workshop.DESIGN else Workshop.ROBOTICS,
                day.atTime(10, 0), if (this == EVENT) 60 else 90, ZoneId.of("America/New_York"))
            WEIGHT, PRICE -> Facts.Compare(Offer(Product.A, 1520, 750), Offer(Product.B, 1200, 900),
                if (this == WEIGHT) Priority.WEIGHT else Priority.PRICE)
            YES, LATER -> Facts.Message(if (this == YES) Response.YES else Response.LATER, day, 9)
        }
    }
}

// External launches cannot supply or forward requests to the private review.
class AssistantActivity : GuardedActivity() {
    override fun running() = false
    override fun cancel() = Unit

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val page = installPage("Local Assistant")
        status.text = "Offline · Sample data only"
        stop.setOnClickListener { finish() }
        page.addView(label("Choose a task to review. Drafts stay here until you leave. No apps, accounts or AI services are connected.", 16))
        val headings = listOf("Events", "Shopping", "Replies & reminders")
        Sample.entries.forEachIndexed { index, sample ->
            if (index % 2 == 0) page.addView(label(headings[index / 2], 17, true))
            val button = action(sample.title, green) {}
            button.setOnClickListener {
                val ready = runCatching {
                    visibleChoice(button, sample) && environmentFor(page).allowsAgent() &&
                        stop.contentDescription == null
                }.getOrDefault(false)
                if (ready) startActivity(Intent(this, ReviewActivity::class.java).putExtra("sample", sample.name))
            }
            page.addView(button)
        }
    }

    private fun visibleChoice(button: Button, sample: Sample) =
        fullyVisible(button) && button.text == sample.title && button.contentDescription == null &&
            button.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_NO
}
