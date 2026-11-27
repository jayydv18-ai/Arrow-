package com.yourname.arrowblast.render

import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.BoardMetrics
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object HitDetector {

    /**
     * Finds the closest arrow to the tap coordinates in board world space.
     * Enforces generous hit radius around polyline segments and arrowheads so
     * thin snakes remain crisp visually yet comfortable to tap on small screens.
     */
    fun findTappedArrow(
        arrows: List<Arrow>,
        metrics: BoardMetrics,
        worldX: Float,
        worldY: Float,
        currentZoom: Float
    ): Arrow? {
        if (arrows.isEmpty() || metrics.cellSizePx <= 0f) return null

        // Base tolerance is ~0.72 cells, expanded slightly when zoomed out so small boards stay tappable
        val minWorldTouch = (22f / currentZoom.coerceAtLeast(1f))
        val maxDist = max(metrics.cellSizePx * 0.72f, minWorldTouch)
        val maxDistSq = maxDist * maxDist

        var bestArrow: Arrow? = null
        var bestDistSq = Float.MAX_VALUE

        for (arrow in arrows) {
            // Fast AABB rejection
            val pad = maxDist + metrics.cellSizePx
            val minX = metrics.offsetX + arrow.minX * metrics.cellSizePx - pad
            val maxX = metrics.offsetX + (arrow.maxX + 1) * metrics.cellSizePx + pad
            val minY = metrics.offsetY + arrow.minY * metrics.cellSizePx - pad
            val maxY = metrics.offsetY + (arrow.maxY + 1) * metrics.cellSizePx + pad
            if (worldX < minX || worldX > maxX || worldY < minY || worldY > maxY) continue

            val distSq = distanceSqToArrow(arrow, metrics, worldX, worldY)
            if (distSq <= maxDistSq && distSq < bestDistSq) {
                bestDistSq = distSq
                bestArrow = arrow
            }
        }
        return bestArrow
    }

    fun distanceToArrowPx(arrow: Arrow, metrics: BoardMetrics, worldX: Float, worldY: Float): Float {
        return hypot(0f, kotlin.math.sqrt(distanceSqToArrow(arrow, metrics, worldX, worldY)))
    }

    private fun distanceSqToArrow(
        arrow: Arrow,
        metrics: BoardMetrics,
        px: Float,
        py: Float
    ): Float {
        val cells = arrow.cells
        if (cells.size == 1) {
            val cx = metrics.cellCenterX(cells[0].x)
            val cy = metrics.cellCenterY(cells[0].y)
            val dx = px - cx
            val dy = py - cy
            return dx * dx + dy * dy
        }

        var minDistSq = Float.MAX_VALUE
        for (i in 0 until cells.size - 1) {
            val ax = metrics.cellCenterX(cells[i].x)
            val ay = metrics.cellCenterY(cells[i].y)
            val bx = metrics.cellCenterX(cells[i + 1].x)
            val by = metrics.cellCenterY(cells[i + 1].y)
            val dSq = pointToSegmentDistSq(px, py, ax, ay, bx, by)
            if (dSq < minDistSq) minDistSq = dSq
        }

        // Also slightly extend head forward toward tip of arrowhead
        val head = arrow.head
        val dir = arrow.headDirection
        val hx = metrics.cellCenterX(head.x)
        val hy = metrics.cellCenterY(head.y)
        val tipX = hx + dir.dx * metrics.cellSizePx * 0.32f
        val tipY = hy + dir.dy * metrics.cellSizePx * 0.32f
        val tipDistSq = pointToSegmentDistSq(px, py, hx, hy, tipX, tipY)
        return min(minDistSq, tipDistSq)
    }

    private fun pointToSegmentDistSq(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val vx = bx - ax
        val vy = by - ay
        val wx = px - ax
        val wy = py - ay
        val lenSq = vx * vx + vy * vy
        if (lenSq <= 1e-6f) {
            return wx * wx + wy * wy
        }
        val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * vx
        val cy = ay + t * vy
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy
    }
}
