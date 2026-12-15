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

    @Test
    fun overlappingMarkersArePushedApartAndFreeOnesStay() {
        val items = listOf(
            com.denser.june.presentation.screens.map.MarkerLayout.Item("a", ScreenPoint(100f, 300f), 100f, 80f),
            com.denser.june.presentation.screens.map.MarkerLayout.Item("b", ScreenPoint(120f, 310f), 100f, 80f),
            com.denser.june.presentation.screens.map.MarkerLayout.Item("c", ScreenPoint(900f, 900f), 100f, 80f),
        )
        val out = com.denser.june.presentation.screens.map.MarkerLayout.layout(items, gap = 4f)
        val a = out.getValue("a"); val b = out.getValue("b")
        val apart = kotlin.math.abs(a.x - b.x) >= 100f || kotlin.math.abs(a.y - b.y) >= 80f
        assert(apart) { "a=$a b=$b still overlap" }
        assertEquals(ScreenPoint(900f, 900f), out.getValue("c"))
    }

    @Test
    fun crowdedPlacesGroupWhenThereIsNoRoom() {
        // Twenty places within a few pixels: spreading them out would go far, so they group.
        val many = (0 until 20).map { place("p$it", 1) }
        val clusters = PlaceClusters.clusterToFit(
            many, { ScreenPoint(500f + it.key.drop(1).toInt(), 500f) }, { false },
            { 100f to 30f }, density = 1f, maxShiftPx = 110f
        )
        assert(clusters.size < 20) { "expected grouping, got ${clusters.size}" }
    }

    @Test
    fun spreadPlacesKeepTheirOwnMarkers() {
        val few = (0 until 3).map { place("p$it", 1) }
        val clusters = PlaceClusters.clusterToFit(
            few, { ScreenPoint(100f + it.key.drop(1).toInt() * 70f, 500f) }, { false },
            { 60f to 30f }, density = 1f, maxShiftPx = 110f
        )
        assertEquals(3, clusters.size)
    }
}
