package com.denser.june.presentation.screens.stats

import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.model.MoodCheckIn
import com.denser.june.core.domain.model.MoodValence
import com.denser.june.core.domain.model.enums.TagCategory
import com.denser.june.core.utils.SearchTextUtils
import com.denser.june.core.utils.TagUtils
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class StatsPeriod { Last30Days, ThisYear, AllTime }

enum class TimeOfDay { Morning, Afternoon, Evening, Night }

data class RankedItem(val label: String, val count: Int)

data class MonthCount(val month: YearMonth, val count: Int)

/** Everything the Stats screen shows, for one period. */
data class JournalStats(
    val entryCount: Int = 0,
    val wordCount: Int = 0,
    val daysWritten: Int = 0,
    val photoCount: Int = 0,
    val audioCount: Int = 0,
    val songCount: Int = 0,
    val placeCount: Int = 0,
    val bookmarkedCount: Int = 0,
    /** Days in a row with an entry, ending today or yesterday. Not limited to the period. */
    val currentStreak: Int = 0,
    /** Longest run of consecutive days with an entry, ever. */
    val longestStreak: Int = 0,
    /** Entries per day for the last [ACTIVITY_DAYS] days, oldest first; ends today. */
    val dailyActivity: List<Int> = emptyList(),
    val activityEnd: LocalDate = LocalDate.now(),
    val monthly: List<MonthCount> = emptyList(),
    val byWeekday: Map<DayOfWeek, Int> = emptyMap(),
    val byTimeOfDay: Map<TimeOfDay, Int> = emptyMap(),
    val topPeople: List<RankedItem> = emptyList(),
    val topTopics: List<RankedItem> = emptyList(),
    val topSpaces: List<RankedItem> = emptyList(),
    val topPlaces: List<RankedItem> = emptyList(),
    val moodCounts: Map<MoodValence, Int> = emptyMap(),
    /** Emotion ids ([com.denser.june.core.domain.model.MoodOption]) and how often. */
    val topEmotions: List<Pair<String, Int>> = emptyList(),
) {
    val averageWords: Int get() = if (entryCount == 0) 0 else wordCount / entryCount
    val moodTotal: Int get() = moodCounts.values.sum()
    val isEmpty: Boolean get() = entryCount == 0 && moodTotal == 0

    companion object {
        const val ACTIVITY_DAYS = 7 * 17
        private const val TOP_N = 5

        fun compute(
            journals: List<Journal>,
            checkIns: List<MoodCheckIn>,
            period: StatsPeriod,
            today: LocalDate = LocalDate.now(),
            zone: ZoneId = ZoneId.systemDefault(),
        ): JournalStats {
            fun dateOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

            val all = journals.filter { it.deletedAt == null }
            val start: LocalDate? = when (period) {
                StatsPeriod.Last30Days -> today.minusDays(29)
                StatsPeriod.ThisYear -> today.withDayOfYear(1)
                StatsPeriod.AllTime -> null
            }
            fun inPeriod(date: LocalDate) = (start == null || !date.isBefore(start)) && !date.isAfter(today)

            val inRange = all.filter { inPeriod(dateOf(it.dateTime)) }
            val dates = inRange.map { dateOf(it.dateTime) }

            // Streaks use every entry, whatever the period.
            val allDays = all.map { dateOf(it.dateTime) }.toSortedSet()
            var longest = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in allDays) {
                run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
                longest = maxOf(longest, run)
                previous = day
            }
            var current = 0
            var cursor = if (today in allDays) today else today.minusDays(1)
            while (cursor in allDays) {
                current++
                cursor = cursor.minusDays(1)
            }

            val activityStart = today.minusDays((ACTIVITY_DAYS - 1).toLong())
            val perDay = all.map { dateOf(it.dateTime) }
                .filter { !it.isBefore(activityStart) && !it.isAfter(today) }
                .groupingBy { it }.eachCount()
            val daily = (0 until ACTIVITY_DAYS).map { perDay[activityStart.plusDays(it.toLong())] ?: 0 }

            val monthsBack = when (period) {
                StatsPeriod.Last30Days -> 1
                StatsPeriod.ThisYear -> today.monthValue
                StatsPeriod.AllTime -> 12
            }
            val thisMonth = YearMonth.from(today)
            val perMonth = dates.groupingBy { YearMonth.from(it) }.eachCount()
            val monthly = (monthsBack - 1 downTo 0).map { back ->
                val month = thisMonth.minusMonths(back.toLong())
                MonthCount(month, perMonth[month] ?: 0)
            }

            val byWeekday = DayOfWeek.entries.associateWith { day -> dates.count { it.dayOfWeek == day } }
            val byTimeOfDay = TimeOfDay.entries.associateWith { 0 }.toMutableMap()
            inRange.forEach { journal ->
                val hour = Instant.ofEpochMilli(journal.dateTime).atZone(zone).hour
                val slot = when (hour) {
                    in 5..11 -> TimeOfDay.Morning
                    in 12..16 -> TimeOfDay.Afternoon
                    in 17..21 -> TimeOfDay.Evening
                    else -> TimeOfDay.Night
                }
                byTimeOfDay[slot] = byTimeOfDay.getValue(slot) + 1
            }

            fun topTags(category: TagCategory) = inRange
                .flatMap { TagUtils.filterTagsByCategory(it.tags, category).distinct() }
                .groupingBy { TagUtils.getCleanTagName(it) }.eachCount()
                .toRanked()

            val places = inRange.mapNotNull { journal ->
                journal.location?.let { loc -> (loc.name ?: loc.locality ?: loc.address)?.trim()?.takeIf { it.isNotBlank() } }
            }

            // Mood: entries with a mood plus check-ins, in the same period.
            val periodCheckIns = checkIns.filter { inPeriod(dateOf(it.dateTime)) }
            val entryMoods = inRange.mapNotNull { it.mood }
            val moodCounts = (periodCheckIns.map { it.valence } + entryMoods.map { it.valenceLevel })
                .groupingBy { it }.eachCount()
            val topEmotions = (periodCheckIns.flatMap { it.emotions } + entryMoods.flatMap { it.emotions })
                .groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }.take(TOP_N).map { it.key to it.value }

            return JournalStats(
                entryCount = inRange.size,
                wordCount = inRange.sumOf { countWords(it) },
                daysWritten = dates.toSet().size,
                photoCount = inRange.sumOf { it.images.size },
                audioCount = inRange.sumOf { it.audios.size },
                songCount = inRange.count { it.songDetails != null },
                placeCount = places.map { it.lowercase() }.toSet().size,
                bookmarkedCount = inRange.count { it.isBookmarked },
                currentStreak = current,
                longestStreak = longest,
                dailyActivity = daily,
                activityEnd = today,
                monthly = monthly,
                byWeekday = byWeekday,
                byTimeOfDay = byTimeOfDay,
                topPeople = topTags(TagCategory.People),
                topTopics = topTags(TagCategory.Topics),
                topSpaces = topTags(TagCategory.Spaces),
                topPlaces = places.groupingBy { it }.eachCount().toRanked(),
                moodCounts = moodCounts,
                topEmotions = topEmotions,
            )
        }

        private fun Map<String, Int>.toRanked(): List<RankedItem> =
            entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
                .take(TOP_N)
                .map { RankedItem(it.key, it.value) }

        private val WORD = Regex("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*")

        internal fun countWords(journal: Journal): Int {
            val text = SearchTextUtils.stripMarkdownForSearch(journal.title + "\n" + journal.content)
            return WORD.findAll(text).count()
        }
    }
}
