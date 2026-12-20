package com.denser.june.core.utils

import com.denser.june.core.domain.model.Tag
import org.junit.Assert.assertEquals
import org.junit.Test

class TagUtilsSuggestionTest {

    private val known = listOf("#beach", "@Ana", "#niñez", "Travel").map { Tag(name = it) }

    private fun suggest(content: String, assigned: List<String> = emptyList()) =
        TagUtils.findSuggestedTags(content, assigned, known).map { it.name }

    @Test
    fun suggestsExistingTagsOnceIgnoringCase() {
        assertEquals(
            listOf("#beach", "@Ana", "#niñez"),
            suggest("At the #Beach with @ana, (#niñez). Again #beach!")
        )
    }

    @Test
    fun ignoresUnknownAndPartialTags() {
        assertEquals(emptyList<String>(), suggest("#beac #beaches #beach-house @An Travel"))
    }

    @Test
    fun ignoresAssignedTags() {
        assertEquals(listOf("@Ana"), suggest("#beach @Ana", listOf("#Beach")))
    }

    @Test
    fun ignoresEmailsAndHeadings() {
        assertEquals(emptyList<String>(), suggest("me@ana.com\n## beach\n##beach"))
    }
}
