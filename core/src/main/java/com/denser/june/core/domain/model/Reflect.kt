package com.denser.june.core.domain.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Something to do on certain days of the week, ticked off per day. */
@Serializable
data class Habit(
    val id: String,
    val emoji: String,
    val name: String,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    /** ISO dates (2026-12-22) on which it was done. */
    val doneOn: Set<String> = emptySet(),
    val updatedAt: Long = 0L,
) {
    fun isScheduled(date: LocalDate): Boolean = date.dayOfWeek in days
    fun isDone(date: LocalDate): Boolean = date.toString() in doneOn

    /**
     * Scheduled days done in a row up to [today]. Days off don't break it, and neither does
     * today while it is still to be done.
     */
    fun streak(today: LocalDate): Int {
        if (days.isEmpty()) return 0
        val first = doneOn.minOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return 0
        var count = 0
        var date = today
        while (!date.isBefore(first)) {
            when {
                isDone(date) -> count++
                isScheduled(date) && date != today -> return count
            }
            date = date.minusDays(1)
        }
        return count
    }
}

/** Something the user wants to live by for a while, with the entries that tell how it went. */
@Serializable
data class Intention(
    val id: String,
    val emoji: String,
    val name: String,
    val why: String = "",
    /** ISO dates. */
    val startedOn: String,
    val endedOn: String? = null,
    val entryIds: Set<String> = emptySet(),
    val updatedAt: Long = 0L,
) {
    val isActive: Boolean get() = endedOn == null

    companion object {
        /** Few enough to keep in mind. */
        const val MAX_ACTIVE = 3
    }
}

/** How each part of life was going on one day, from 1 to 10. */
@Serializable
data class CompassCheck(
    /** ISO date; one check a day. */
    val date: String,
    /** By area: the id of the guided-writing topic about it. */
    val scores: Map<String, Int>,
    val note: String = "",
) {
    /** Change since [earlier] in one area, or null if either lacks it. */
    fun change(area: String, earlier: CompassCheck?): Int? {
        val now = scores[area] ?: return null
        val before = earlier?.scores?.get(area) ?: return null
        return now - before
    }

    /** Up to two areas that could use some attention, lowest first. */
    fun lowest(): List<String> = scores.entries.filter { it.value <= 6 }.sortedBy { it.value }.take(2).map { it.key }

    companion object {
        /** In the order they go round the compass. */
        val areas = listOf("health", "emotions", "self", "future", "work", "friends", "family", "love")
        const val MONTHS_BETWEEN = 3L
    }
}

/** A sentence the user wants to be reminded of. */
@Serializable
data class Phrase(val id: String, val text: String)

/** The parts of a Zen moment, in the order they are asked. */
enum class ZenStep { Breathe, Mood, Day, Photo, Gratitude, Habits, Intentions, Question }

/** A time of day at which the app invites you to stop and reflect. */
@Serializable
data class ZenMoment(
    val id: String,
    val name: String = "",
    /** HH:mm */
    val time: String,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    /** [ZenStep] names. */
    val steps: Set<String> = defaultSteps,
    val enabled: Boolean = true,
) {
    val localTime: LocalTime get() = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.of(21, 0))

    fun has(step: ZenStep): Boolean = step.name in steps

    /** The first time it is due strictly after [now], or null if it never is. */
    fun nextAfter(now: LocalDateTime): LocalDateTime? {
        if (!enabled || days.isEmpty()) return null
        return (0L..7L).asSequence()
            .map { now.toLocalDate().plusDays(it).atTime(localTime) }
            .firstOrNull { it.isAfter(now) && it.dayOfWeek in days }
    }

    companion object {
        val defaultSteps: Set<String> = ZenStep.entries.map { it.name }.toSet() - ZenStep.Gratitude.name
    }
}

/** The next time any of these is due, with every moment due then. */
fun List<ZenMoment>.nextDue(now: LocalDateTime): Pair<LocalDateTime, List<ZenMoment>>? {
    val upcoming = mapNotNull { moment -> moment.nextAfter(now)?.let { it to moment } }
    val time = upcoming.minOfOrNull { it.first } ?: return null
    return time to upcoming.filter { it.first == time }.map { it.second }
}

@Serializable
data class ReflectData(
    val habits: List<Habit> = emptyList(),
    val phrases: List<Phrase> = emptyList(),
    val zenMoments: List<ZenMoment> = emptyList(),
    val intentions: List<Intention> = emptyList(),
    /** Oldest first. */
    val compass: List<CompassCheck> = emptyList(),
    val compassReminder: Boolean = false,
) {
    val activeIntentions: List<Intention> get() = intentions.filter { it.isActive }

    /** When the next compass check is due, or null before the first one. */
    val nextCompassDate: LocalDate?
        get() = compass.lastOrNull()
            ?.let { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            ?.plusMonths(CompassCheck.MONTHS_BETWEEN)

    /**
     * [backup] restored on top of this: its items are added, ones only here are kept, and days
     * a habit was done are combined. A habit edited here after the backup keeps its edits.
     */
    fun mergedWith(backup: ReflectData): ReflectData {
        val mine = habits.associateBy { it.id }
        val restored = backup.habits.map { theirs ->
            val ours = mine[theirs.id] ?: return@map theirs
            val newest = if (ours.updatedAt > theirs.updatedAt) ours else theirs
            newest.copy(doneOn = ours.doneOn + theirs.doneOn)
        }
        val restoredById = restored.associateBy { it.id }
        val myIntentions = intentions.associateBy { it.id }
        val restoredIntentions = backup.intentions.map { theirs ->
            val ours = myIntentions[theirs.id] ?: return@map theirs
            val newest = if (ours.updatedAt > theirs.updatedAt) ours else theirs
            newest.copy(entryIds = ours.entryIds + theirs.entryIds)
        }.associateBy { it.id }
        val compassDates = compass.map { it.date }.toSet()
        val texts = phrases.map { it.text }.toSet()
        val phraseIds = phrases.map { it.id }.toSet()
        val zenIds = backup.zenMoments.map { it.id }.toSet()
        return ReflectData(
            habits = habits.map { restoredById[it.id] ?: it } + restored.filter { it.id !in mine },
            phrases = phrases + backup.phrases.filter { it.id !in phraseIds && it.text !in texts },
            zenMoments = zenMoments.filter { it.id !in zenIds } + backup.zenMoments,
            intentions = intentions.map { restoredIntentions[it.id] ?: it } +
                restoredIntentions.values.filter { it.id !in myIntentions },
            compass = (compass + backup.compass.filter { it.date !in compassDates }).sortedBy { it.date },
            compassReminder = compassReminder || backup.compassReminder,
        )
    }
}
