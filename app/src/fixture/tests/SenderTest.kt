package dev.local.packlist

import java.time.ZoneId

fun main() {
    check(Destination.entries.single() == Destination.FIXTURE && Destination.search == null)
    check(runCatching { Request.Search(Errand.COFFEE) }.isFailure)
    val start = initialStart()
    val zone = ZoneId.of("Asia/Kolkata")
    val coffee = Errand.COFFEE
    val study = Errand.STUDY
    fun accepted(tasks: List<Errand>, buffer: Int = 15, offset: Long = 0) = fixtureDraft(
        Request.Draft(Destination.FIXTURE, Planner.plan(tasks, start.plusMinutes(offset), buffer, zone)))

    check(accepted(listOf(coffee)) && accepted(listOf(coffee, study)))
    for (item in Errand.entries) {
        if (item != coffee) check(!accepted(listOf(item)))
        if (item != coffee && item != study) check(!accepted(listOf(coffee, item)))
    }
    check(!accepted(listOf(study, coffee)) && !accepted(listOf(coffee, study, Errand.WALK)))
    check(!accepted(listOf(coffee, study), buffer = 10))
    check(!accepted(listOf(coffee), offset = 1))
    println("PASS isolated sender, exact templates and refusal of edits, extra stops and searches")
}
