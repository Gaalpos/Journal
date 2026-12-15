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

    /**
     * Groups as little as possible: starts with only near-identical spots sharing a marker,
     * and groups more widely only while some marker would have to move further than
     * [maxShiftPx] from its spot to make room. [sizeOf] is a marker's width and height.
     */
    fun clusterToFit(
        places: List<MapPlace>,
        toScreen: (MapPlace) -> ScreenPoint,
        hasPhotos: (MapPlace) -> Boolean,
        sizeOf: (PlaceCluster) -> Pair<Float, Float>,
        density: Float,
        maxShiftPx: Float,
    ): List<PlaceCluster> {
        var result = singles(places)
        for ((halfWidth, height) in STEPS) {
            result = cluster(places, toScreen, halfWidth * density, height * density, hasPhotos)
            val targets = MarkerLayout.layout(
                result.map { c ->
                    val (w, h) = sizeOf(c)
                    MarkerLayout.Item(c.key, toScreen(c.lead), w, h)
                },
                gap = 6 * density
            )
            val worst = result.maxOfOrNull { c ->
                val a = toScreen(c.lead); val t = targets.getValue(c.key)
                kotlin.math.hypot(t.x - a.x, t.y - a.y)
            } ?: 0f
            if (worst <= maxShiftPx) return result
        }
        return result
    }

    /** Grouping distances to try, in dp (half width across, height up and down). */
    private val STEPS = listOf(20f to 32f, 36f to 56f, 56f to 88f, 90f to 140f, 150f to 230f, 260f to 400f)

    fun singles(places: List<MapPlace>) = places.map { PlaceCluster(it.key, listOf(it)) }
}
