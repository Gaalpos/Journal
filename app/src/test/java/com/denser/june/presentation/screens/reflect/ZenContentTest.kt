package com.denser.june.presentation.screens.reflect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenContentTest {

    @Test
    fun answerComesFirstAndBlankSectionsAreLeftOut() {
        assertEquals(
            "My answer\n\n**Today?**\n\nWalked",
            zenContent(" My answer ", listOf("Today?" to "Walked\n", "Grateful?" to "  "), markdown = true)
        )
        assertEquals("Today?\n\nWalked", zenContent("", listOf("Today?" to "Walked"), markdown = false))
        assertEquals("", zenContent("", listOf("Today?" to ""), markdown = true))
    }

    @Test
    fun aDraftWithOnlyAQuestionHasNothingToSave() {
        assertFalse(ZenDraft(startedAt = 0, question = "Why?").hasContent)
        assertTrue(ZenDraft(startedAt = 0, valence = 0).hasContent)
    }
}
