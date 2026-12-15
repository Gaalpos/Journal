package com.denser.june.presentation.screens.map

import kotlin.math.abs

/**
 * Places close together on screen, shown as one marker. The marker sits on its busiest
 * place (so it still points at a real dot) and its photos come from all of them.
 */
data class PlaceCluster(
    val key: String,
    /** Busiest first; [lead] is where the marker sits. */
    val places: List<MapPlace>,
) {
    val lead: MapPlace get() = places.first()
    val isGroup: Boolean get() = places.size > 1
    val journals get() = places.flatMap { it.journals }
}

/** A position on screen, in pixels. */
data class ScreenPoint(val x: Float, val y: Float)

object PlaceClusters {

    /**
     * Greedy screen-space grouping: places with photos, then busier places, claim the
     * places whose markers would overlap theirs ([halfWidthPx] across, [heightPx] up/down).
     */
    fun cluster(
        places: List<MapPlace>,
        toScreen: (MapPlace) -> ScreenPoint,
        halfWidthPx: Float,
        heightPx: Float,
        hasPhotos: (MapPlace) -> Boolean,
    ): List<PlaceCluster> {
        val ordered = places.sortedWith(
            compareByDescending<MapPlace> { hasPhotos(it) }
                .thenByDescending { it.journals.size }
                .thenBy { it.key }
        )
        val points = ordered.associate { it.key to toScreen(it) }
        val taken = mutableSetOf<String>()
        val clusters = mutableListOf<PlaceCluster>()
        for (seed in ordered) {
            if (seed.key in taken) continue
            val seedPoint = points.getValue(seed.key)
            val members = ordered.filter { place ->
                place.key !in taken && points.getValue(place.key).let { p ->
                    abs(p.x - seedPoint.x) < halfWidthPx * 2 && abs(p.y - seedPoint.y) < heightPx
                }
            }
            members.forEach { taken += it.key }
            clusters += PlaceCluster(members.joinToString("|") { it.key }, members)
        }
        return clusters
    }

    fun singles(places: List<MapPlace>) = places.map { PlaceCluster(it.key, listOf(it)) }
}
