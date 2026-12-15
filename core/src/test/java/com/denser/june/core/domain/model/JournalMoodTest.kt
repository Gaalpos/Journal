package com.denser.june.core.domain.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class JournalMoodTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private fun journal(mood: JournalMood? = null) = Journal(
        id = "j1",
        title = "Title",
        content = "Body",
        createdAt = 1L,
        updatedAt = 2L,
        dateTime = 3L,
        mood = mood,
    )

    // Entries without a mood must hash as they did before the field existed, or every
    // entry would look changed to cloud sync.
    @Test
    fun moodlessJournalLeavesMoodOutOfItsJson() {
        val encoded = Json { encodeDefaults = true; explicitNulls = true }
            .encodeToString(Journal.serializer(), journal())
        assertFalse(encoded.contains("\"mood\""))
    }

    @Test
    fun moodChangesContentHash() {
        val withMood = journal(JournalMood.of(MoodValence.Pleasant, listOf(Emotion.Happy.name), listOf(MoodFactor.Sport.name)))
        assertNotEquals(journal().computeContentHash(), withMood.computeContentHash())
    }

    @Test
    fun moodRoundTripsAndResolvesOptions() {
        val mood = JournalMood(valence = 1, emotions = listOf("Happy", "c_mine"), factors = listOf("Sport"))
        val decoded = json.decodeFromString(Journal.serializer(), json.encodeToString(Journal.serializer(), journal(mood)))
        assertEquals(mood, decoded.mood)
        val options = MoodOptions()
        assertEquals(Emotion.Happy.emoji, options.emotion("Happy").emoji)
        assertEquals(false, options.emotion("c_mine").isBuiltIn)
        assertEquals(Emotion.entries.size, options.emotions.size)
        assertEquals(listOf("Sport"), options.factors(decoded.mood!!.factors).map { it.id })
    }

    @Test
    fun oldJsonWithoutMoodStillDecodes() {
        val old = """{"id":"j1","title":"T","content":"C","createdAt":1,"updatedAt":2,"dateTime":3}"""
        assertEquals(null, json.decodeFromString(Journal.serializer(), old).mood)
    }
}
