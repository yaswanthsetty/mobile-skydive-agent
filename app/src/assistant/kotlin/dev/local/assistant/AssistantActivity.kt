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
        status.text = "Offline · Local drafts only"
        stop.setOnClickListener { finish() }
        val custom = action("Compare my two laptops", green) {}
        custom.setOnClickListener {
            if (runCatching { visibleChoice(custom, "Compare my two laptops") &&
                    environmentFor(page).allowsAgent() && stop.contentDescription == null }.getOrDefault(false))
                startActivity(Intent(this, ReviewActivity::class.java).putExtra("sample", "CUSTOM"))
        }
        page.addView(custom)
        page.addView(label("Sample tasks · No connected apps or AI services", 16))
        val headings = listOf("Events", "Shopping", "Replies & reminders")
        Sample.entries.forEachIndexed { index, sample ->
            if (index % 2 == 0) page.addView(label(headings[index / 2], 17, true))
            val button = action(sample.title, green) {}
            button.setOnClickListener {
                val ready = runCatching {
                    visibleChoice(button, sample.title) && environmentFor(page).allowsAgent() &&
                        stop.contentDescription == null
                }.getOrDefault(false)
                if (ready) startActivity(Intent(this, ReviewActivity::class.java).putExtra("sample", sample.name))
            }
            page.addView(button)
        }
    }

    private fun visibleChoice(button: Button, expected: String) =
        fullyVisible(button) && button.text == expected && button.contentDescription == null &&
            button.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_NO
}
