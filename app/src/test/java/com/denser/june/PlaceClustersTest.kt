package com.denser.june

import com.denser.june.presentation.screens.map.ScreenPoint
import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.model.JournalLocation
import com.denser.june.presentation.screens.map.MapPlace
import com.denser.june.presentation.screens.map.PlaceClusters
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceClustersTest {

    private fun place(key: String, entries: Int) = MapPlace(
        key = key,
        location = JournalLocation(latitude = 1.0, longitude = 1.0, name = key),
        journals = List(entries) { Journal(id = "$key$it", title = "", content = "", createdAt = 0, updatedAt = null, dateTime = 0) }
    )

    @Test
    fun nearbyPlacesBlendAndFarOnesStayApart() {
        val a = place("a", 1); val b = place("b", 3); val c = place("c", 1)
        val screen = mapOf("a" to ScreenPoint(100f, 100f), "b" to ScreenPoint(130f, 120f), "c" to ScreenPoint(900f, 900f))
        val clusters = PlaceClusters.cluster(
            listOf(a, b, c), { screen.getValue(it.key) }, halfWidthPx = 60f, heightPx = 90f, hasPhotos = { false }
        )
        assertEquals(2, clusters.size)
        // The busiest place leads the blended marker.
        assertEquals(listOf("b", "a"), clusters[0].places.map { it.key })
        assertEquals(listOf("c"), clusters[1].places.map { it.key })
    }

    @Test
    fun placesWithPhotosLeadEvenIfQuieter() {
        val a = place("a", 1); val b = place("b", 5)
        val clusters = PlaceClusters.cluster(
            listOf(a, b), { ScreenPoint(0f, 0f) }, halfWidthPx = 60f, heightPx = 90f, hasPhotos = { it.key == "a" }
        )
        assertEquals("a", clusters.single().lead.key)
    }
}
