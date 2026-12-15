package com.denser.june.presentation.screens.map

import android.graphics.Bitmap
import android.graphics.PointF
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import kotlin.math.abs

/**
 * Moves map markers smoothly towards where [MarkerLayout] wants them. Positions are kept
 * as offsets from each marker's spot, so markers follow the map while it pans. A marker
 * that appears because a group split starts where the group's marker was, so places
 * slide out of the group onto their own spots as you zoom in.
 */
class MarkerMotion {
    private var offsets = mapOf<String, ScreenPoint>()
    private var positions = mapOf<String, ScreenPoint>()
    /** Where each place's marker was last drawn. */
    private val lastSpot = mutableMapOf<String, LatLng>()
    private val images = mutableSetOf<String>()

    fun onNewStyle() = images.clear()

    fun ensureImage(style: Style, id: String, bitmap: Bitmap) {
        if (images.add(id) || style.getImage(id) == null) style.addImage(id, bitmap)
    }

    /** The marker's bottom-centre on screen this frame. */
    fun positionOf(clusterKey: String): ScreenPoint? = positions[clusterKey]

    /** Moves every marker one step; true once all have reached their places. */
    fun step(
        map: MapLibreMap,
        clusters: List<PlaceCluster>,
        screen: Map<String, ScreenPoint>,
        sizes: Map<String, Pair<Float, Float>>,
        gap: Float,
    ): Boolean {
        val targets = MarkerLayout.layout(
            clusters.map { c ->
                val (w, h) = sizes[c.key] ?: (0f to 0f)
                MarkerLayout.Item(c.key, screen.getValue(c.lead.key), w, h)
            },
            gap = gap
        )
        var settled = true
        val nextOffsets = HashMap<String, ScreenPoint>(clusters.size)
        val nextPositions = HashMap<String, ScreenPoint>(clusters.size)
        for (cluster in clusters) {
            val anchor = screen.getValue(cluster.lead.key)
            val target = targets.getValue(cluster.key)
            val tx = target.x - anchor.x
            val ty = target.y - anchor.y
            val current = offsets[cluster.key] ?: cluster.places.firstNotNullOfOrNull { lastSpot[it.key] }
                ?.let { spot ->
                    val p = map.projection.toScreenLocation(spot)
                    ScreenPoint(p.x - anchor.x, p.y - anchor.y)
                } ?: ScreenPoint(tx, ty)
            var nx = current.x + (tx - current.x) * EASE
            var ny = current.y + (ty - current.y) * EASE
            if (abs(tx - nx) < 0.5f && abs(ty - ny) < 0.5f) {
                nx = tx; ny = ty
            } else {
                settled = false
            }
            nextOffsets[cluster.key] = ScreenPoint(nx, ny)
            val at = ScreenPoint(anchor.x + nx, anchor.y + ny)
            nextPositions[cluster.key] = at
            val latLng = map.projection.fromScreenLocation(PointF(at.x, at.y))
            cluster.places.forEach { lastSpot[it.key] = latLng }
        }
        offsets = nextOffsets
        positions = nextPositions
        return settled
    }

    private companion object {
        const val EASE = 0.2f
    }
}
