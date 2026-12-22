package com.denser.june.core.domain.model

import com.denser.june.core.data.repository.ReflectRepository
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class ReflectTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val tuesday = LocalDate.of(2026, 12, 22)
    private fun done(vararg daysAgo: Long) = daysAgo.map { tuesday.minusDays(it).toString() }.toSet()

    @Test
    fun streakCountsBackAndForgivesTodayPending() {
        assertEquals(3, Habit("a", "💧", "Water", doneOn = done(0, 1, 2)).streak(tuesday))
        assertEquals(2, Habit("a", "💧", "Water", doneOn = done(1, 2)).streak(tuesday))
        assertEquals(1, Habit("a", "💧", "Water", doneOn = done(0, 2, 3)).streak(tuesday))
        assertEquals(0, Habit("a", "💧", "Water", doneOn = done(2, 3)).streak(tuesday))
        assertEquals(0, Habit("a", "💧", "Water").streak(tuesday))
    }

    @Test
    fun daysOffDoNotBreakTheStreak() {
        val weekdays = DayOfWeek.entries.toSet() - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY
        // Tue, Mon, then the weekend off, then Fri.
        assertEquals(3, Habit("a", "🏃", "Run", days = weekdays, doneOn = done(0, 1, 4)).streak(tuesday))
    }

    @Test
    fun nextZenMomentIsStrictlyLaterAndOnItsDays() {
        val moment = ZenMoment("z", time = "21:00")
        assertEquals(tuesday.atTime(21, 0), moment.nextAfter(tuesday.atTime(20, 59)))
        assertEquals(tuesday.plusDays(1).atTime(21, 0), moment.nextAfter(tuesday.atTime(21, 0)))
        val tuesdays = moment.copy(days = setOf(DayOfWeek.TUESDAY))
        assertEquals(tuesday.plusDays(7).atTime(21, 0), tuesdays.nextAfter(tuesday.atTime(21, 0)))
        assertNull(moment.copy(enabled = false).nextAfter(tuesday.atTime(8, 0)))
        assertNull(moment.copy(days = emptySet()).nextAfter(tuesday.atTime(8, 0)))
    }

    @Test
    fun severalMomentsADayAreEachDueInTurn() {
        val all = listOf("08:00", "14:30", "14:30", "22:00").mapIndexed { i, t -> ZenMoment("$i", time = t) }
        val due = mutableListOf<LocalDateTime>()
        var now = tuesday.atTime(7, 0)
        repeat(4) {
            val next = all.nextDue(now)!!
            due += next.first
            now = next.first
        }
        assertEquals(listOf(8, 14, 22, 8), due.map { it.hour })
        assertEquals(listOf("1", "2"), all.nextDue(tuesday.atTime(9, 0))!!.second.map { it.id })
        assertNull(emptyList<ZenMoment>().nextDue(now))
    }

    @Test
    fun repositorySavesReloadsAndToggles() {
        val file = File(folder.root, "reflect.json")
        ReflectRepository(file).apply {
            saveHabit(Habit("a", "💧", "Water"))
            toggleHabit("a", tuesday)
            savePhrase(Phrase("p", "Breathe"))
            saveZenMoment(ZenMoment("z", time = "08:00"))
        }
        val reloaded = ReflectRepository(file)
        assertTrue(reloaded.data.value.habits.single().isDone(tuesday))
        assertEquals("Breathe", reloaded.data.value.phrases.single().text)
        assertEquals("08:00", reloaded.data.value.zenMoments.single().time)
        reloaded.toggleHabit("a", tuesday)
        assertFalse(reloaded.data.value.habits.single().isDone(tuesday))
    }

    @Test
    fun unreadableFileIsKeptAside() {
        val file = File(folder.root, "reflect.json").apply { writeText("{oops") }
        ReflectRepository(file).savePhrase(Phrase("p", "Hi"))
        assertEquals("{oops", File(folder.root, "reflect.json.bad").readText())
    }

    @Test
    fun intentionsKeepEntriesFromBothSidesOnRestore() {
        val here = Intention("i", "🎯", "New name", startedOn = "2026-12-01", entryIds = setOf("e1"), updatedAt = 9)
        val old = here.copy(name = "Old name", entryIds = setOf("e2"), updatedAt = 5)
        val merged = ReflectData(intentions = listOf(here)).mergedWith(
            ReflectData(intentions = listOf(old, old.copy(id = "j", endedOn = "2026-12-20")))
        )
        assertEquals(listOf("i", "j"), merged.intentions.map { it.id })
        assertEquals("New name", merged.intentions.first().name)
        assertEquals(setOf("e1", "e2"), merged.intentions.first().entryIds)
        assertEquals(listOf("i"), merged.activeIntentions.map { it.id })
    }

    @Test
    fun entriesAreLinkedAndUnlinked() {
        val repo = ReflectRepository(File(folder.root, "reflect.json"))
        repo.saveIntention(Intention("i", "🎯", "Be present", startedOn = "2026-12-22"))
        repo.setEntryLinked("i", "e", true)
        assertEquals(setOf("e"), repo.data.value.intentions.single().entryIds)
        repo.setEntryLinked("i", "e", false)
        assertTrue(repo.data.value.intentions.single().entryIds.isEmpty())
    }

    @Test
    fun compassComparesAndIsDueEveryThreeMonths() {
        val repo = ReflectRepository(File(folder.root, "reflect.json"))
        assertNull(repo.data.value.nextCompassDate)
        repo.saveCompassCheck(CompassCheck("2026-12-22", mapOf("work" to 1)))
        repo.saveCompassCheck(CompassCheck("2026-09-22", mapOf("work" to 7, "family" to 8)))
        repo.saveCompassCheck(CompassCheck("2026-12-22", mapOf("work" to 4, "family" to 9, "love" to 3, "health" to 6)))
        val (before, now) = repo.data.value.compass
        assertEquals(-3, now.change("work", before))
        assertEquals(1, now.change("family", before))
        assertNull(now.change("love", before))
        assertEquals(listOf("love", "work"), now.lowest())
        assertEquals(LocalDate.of(2027, 3, 22), repo.data.value.nextCompassDate)
    }

    @Test
    fun restoreMergesWithoutLosingAnything() {
        val here = ReflectData(
            habits = listOf(Habit("a", "💧", "Renamed", doneOn = done(0), updatedAt = 9), Habit("b", "📖", "Read")),
            phrases = listOf(Phrase("p", "Same text")),
            zenMoments = listOf(ZenMoment("mine", time = "10:00"))
        )
        val backup = ReflectData(
            habits = listOf(Habit("a", "💧", "Water", doneOn = done(1), updatedAt = 5), Habit("c", "🏃", "Run")),
            phrases = listOf(Phrase("q", "Same text"), Phrase("r", "Other")),
            zenMoments = listOf(ZenMoment("theirs", time = "08:00"))
        )
        val merged = here.mergedWith(backup)
        assertEquals(listOf("a", "b", "c"), merged.habits.map { it.id })
        assertEquals("Renamed", merged.habits.first().name)
        assertEquals(done(0, 1), merged.habits.first().doneOn)
        assertEquals(listOf("Same text", "Other"), merged.phrases.map { it.text })
        assertEquals(setOf("mine", "theirs"), merged.zenMoments.map { it.id }.toSet())
    }
}
