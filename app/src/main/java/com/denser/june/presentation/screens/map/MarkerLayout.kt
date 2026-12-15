package com.denser.june.presentation.screens.map

import kotlin.math.abs

/**
 * Places markers near their spots without covering each other. Each marker hangs above
 * its spot (bottom-centre on it); when two would overlap they are pushed apart, while a
 * spring keeps pulling each back to its spot. Zoomed out, markers sit roughly where they
 * belong; as you zoom in and room appears, they settle onto their spots.
 */
object MarkerLayout {

    data class Item(val id: String, val anchor: ScreenPoint, val width: Float, val height: Float)

    /** Where each marker's bottom-centre goes, by id. Deterministic for the same input. */
    fun layout(items: List<Item>, gap: Float, iterations: Int = 80): Map<String, ScreenPoint> {
        if (items.isEmpty()) return emptyMap()
        val x = FloatArray(items.size) { items[it].anchor.x }
        val y = FloatArray(items.size) { items[it].anchor.y }

        for (round in 0 until iterations) {
            // Spring back towards the spot a little, then clear any overlap, so every round
            // (the last included) ends with markers apart.
            if (round > 0) {
                for (i in items.indices) {
                    x[i] += (items[i].anchor.x - x[i]) * 0.06f
                    y[i] += (items[i].anchor.y - y[i]) * 0.06f
                }
            }
            var moved = false
            for (i in items.indices) {
                for (j in i + 1 until items.size) {
                    val a = items[i]; val b = items[j]
                    val dx = x[j] - x[i]
                    // Compare centres: a marker spans [y - height, y].
                    val dy = (y[j] - b.height / 2f) - (y[i] - a.height / 2f)
                    val overlapX = (a.width + b.width) / 2f + gap - abs(dx)
                    val overlapY = (a.height + b.height) / 2f + gap - abs(dy)
                    if (overlapX <= 0f || overlapY <= 0f) continue
                    moved = true
                    // Push along the axis that frees them with the smaller move.
                    val tie = if ((i + j) % 2 == 0) -1f else 1f
                    if (overlapX < overlapY) {
                        val push = overlapX / 2f * (if (dx == 0f) tie else Math.signum(dx))
                        x[i] -= push; x[j] += push
                    } else {
                        val push = overlapY / 2f * (if (dy == 0f) tie else Math.signum(dy))
                        y[i] -= push; y[j] += push
                    }
                }
            }
            if (!moved) break
        }
        return items.indices.associate { items[it].id to ScreenPoint(x[it], y[it]) }
    }
}
