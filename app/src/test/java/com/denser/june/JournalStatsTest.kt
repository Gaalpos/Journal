package com.denser.june

import com.denser.june.core.domain.model.Emotion
import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.model.JournalMood
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.presentation.screens.stats.JournalStats
import com.denser.june.presentation.screens.stats.StatsPeriod
import com.denser.june.presentation.screens.stats.TimeOfDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class JournalStatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 15)

    private fun entry(
        id: String,
        date: LocalDate,
        hour: Int = 10,
        content: String = "",
        tags: List<String> = emptyList(),
        mood: JournalMood? = null,
        deleted: Boolean = false,
    ): Journal {
        val millis = date.atTime(hour, 0).toInstant(zone).toEpochMilli()
        return Journal(
            id = id, title = "", content = content, tags = tags,
            createdAt = millis, updatedAt = millis, dateTime = millis,
            mood = mood, deletedAt = if (deleted) millis else null
        )
    }

    private fun compute(journals: List<Journal>, period: StatsPeriod = StatsPeriod.AllTime) =
        JournalStats.compute(journals, emptyList(), period, today, zone)

    @Test
    fun streaksCountConsecutiveDays() {
        val journals = listOf(
            entry("a", today), entry("b", today.minusDays(1)), entry("c", today.minusDays(2)),
            entry("d", today.minusDays(10)), entry("e", today.minusDays(11)),
            entry("f", today.minusDays(12)), entry("g", today.minusDays(13)),
        )
        val stats = compute(journals)
        assertEquals(3, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
    }

    @Test
    fun currentStreakSurvivesUntilTheDayIsOver() {
        val stats = compute(listOf(entry("a", today.minusDays(1)), entry("b", today.minusDays(2))))
        assertEquals(2, stats.currentStreak)
        assertEquals(0, compute(listOf(entry("a", today.minusDays(2)))).currentStreak)
    }

    @Test
    fun periodFiltersEntriesButNotStreaks() {
        val journals = listOf(entry("a", today), entry("b", today.minusDays(40)), entry("c", today.minusDays(400)))
        assertEquals(1, compute(journals, StatsPeriod.Last30Days).entryCount)
        assertEquals(2, compute(journals, StatsPeriod.ThisYear).entryCount)
        assertEquals(3, compute(journals, StatsPeriod.AllTime).entryCount)
        assertEquals(1, compute(journals, StatsPeriod.Last30Days).longestStreak)
    }

    @Test
    fun deletedEntriesAreIgnored() {
        assertEquals(0, compute(listOf(entry("a", today, deleted = true))).entryCount)
    }

    @Test
    fun wordsTagsTimeOfDayAndMood() {
        val mood = JournalMood.of(MoodValence.Pleasant, listOf(Emotion.entries.first().name), emptyList())
        val journals = listOf(
            entry("a", today, hour = 8, content = "**Hello** world, it's a good day", tags = listOf("@Laura", "#work"), mood = mood),
            entry("b", today.minusDays(1), hour = 23, content = "one two", tags = listOf("@Laura", "@Mateo")),
        )
        val stats = compute(journals)
        assertEquals(8, stats.wordCount)
        assertEquals("Laura", stats.topPeople.first().label)
        assertEquals(2, stats.topPeople.first().count)
        assertEquals("work", stats.topTopics.single().label)
        assertEquals(1, stats.byTimeOfDay[TimeOfDay.Morning])
        assertEquals(1, stats.byTimeOfDay[TimeOfDay.Night])
        assertEquals(1, stats.moodCounts[MoodValence.Pleasant])
        assertEquals(JournalStats.ACTIVITY_DAYS, stats.dailyActivity.size)
        assertEquals(1, stats.dailyActivity.last())
    }
}
