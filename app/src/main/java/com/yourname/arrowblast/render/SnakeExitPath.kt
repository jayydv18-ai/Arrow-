package com.yourname.arrowblast.render

import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.Direction
import com.yourname.arrowblast.game.solver.GreedySolver
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class TrajectorySample(
    val x: Float,
    val y: Float,
    val dirX: Float,
    val dirY: Float,
    val curvature: Float
)

/**
 * Immutable arc-length-parameterized spine + curved Catmull-Rom exit trajectory in grid cell units.
 *
 * Coordinate convention: cell (col, row) has center (col + 0.5f, row + 0.5f).
 * At t = 0, headArc = bodyArcLength and tailArc = 0, placing the arrow identically at its resting cells.
 * As headArc advances up to totalArcLength, every segment follows the exact path ahead of it.
 */
class SnakeExitTrajectory(
    val xs: FloatArray,
    val ys: FloatArray,
    val arcs: FloatArray,
    val curvatures: FloatArray,
    val bodyArcLength: Float,
    val exitStartArc: Float,
    val totalArcLength: Float
) {
    val pointCount: Int get() = xs.size

    fun evaluateAtArc(targetArc: Float): TrajectorySample {
        val n = xs.size
        if (n == 0) return TrajectorySample(0f, 0f, 1f, 0f, 0f)
        if (n == 1) return TrajectorySample(xs[0], ys[0], 1f, 0f, 0f)

        val clamped = targetArc.coerceIn(0f, totalArcLength)
        // Binary search interval [idx, idx + 1]
        var lo = 0
        var hi = n - 2
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (arcs[mid] <= clamped) lo = mid else hi = mid - 1
        }
        val i = lo.coerceIn(0, n - 2)
        val a0 = arcs[i]
        val a1 = arcs[i + 1]
        val span = (a1 - a0).coerceAtLeast(1e-5f)
        val frac = ((clamped - a0) / span).coerceIn(0f, 1f)

        val x = xs[i] + (xs[i + 1] - xs[i]) * frac
        val y = ys[i] + (ys[i + 1] - ys[i]) * frac
        val dx = xs[i + 1] - xs[i]
        val dy = ys[i + 1] - ys[i]
        val len = hypot(dx, dy).coerceAtLeast(1e-5f)
        val curv = curvatures[i] + (curvatures[i + 1] - curvatures[i]) * frac
        return TrajectorySample(x, y, dx / len, dy / len, curv)
    }

    /**
     * Populates [outXs] and [outYs] with spine points from [tailArc] up to [headArc] inclusive,
     * preserving exact arc-length spacing along the movement history without heap allocations.
     * Returns the number of points written.
     */
    fun sampleSpineRange(
        tailArc: Float,
        headArc: Float,
        outXs: FloatArray,
        outYs: FloatArray
    ): Int {
        val maxPts = min(outXs.size, outYs.size)
        if (maxPts < 2 || xs.size < 2) return 0

        val startArc = tailArc.coerceIn(0f, totalArcLength)
        val endArc = headArc.coerceIn(startArc, totalArcLength)
        val span = endArc - startArc
        if (span <= 1e-4f) {
            val p = evaluateAtArc(endArc)
            outXs[0] = p.x
            outYs[0] = p.y
            outXs[1] = p.x
            outYs[1] = p.y
            return 2
        }

        // Start point at exact tailArc
        var count = 0
        val startSample = evaluateAtArc(startArc)
        outXs[count] = startSample.x
        outYs[count] = startSample.y
        count++

        // Include intermediate trajectory vertices cleanly so bends remain crisp and smooth
        // If vertex count is huge, subsample evenly to fit outXs capacity
        var firstIdx = 0
        while (firstIdx < arcs.size && arcs[firstIdx] <= startArc + 1e-4f) firstIdx++
        var lastIdx = firstIdx
        while (lastIdx < arcs.size && arcs[lastIdx] < endArc - 1e-4f) lastIdx++

        val innerAvailable = (lastIdx - firstIdx).coerceAtLeast(0)
        val innerBudget = maxPts - 2
        if (innerAvailable > 0 && innerBudget > 0) {
            val stride = if (innerAvailable <= innerBudget) 1 else (innerAvailable + innerBudget - 1) / innerBudget
            var idx = firstIdx
            while (idx < lastIdx && count < maxPts - 1) {
                outXs[count] = xs[idx]
                outYs[count] = ys[idx]
                count++
                idx += stride
            }
        }

        // End point at exact headArc
        val endSample = evaluateAtArc(endArc)
        outXs[count] = endSample.x
        outYs[count] = endSample.y
        count++
        return count
    }
}

object SnakeExitPathBuilder {

    private data class CurveProfile(
        val boardAmplitude: Float,
        val offBoardAmplitude: Float,
        val sign: Float,
        val wavelengthCells: Float
    )

    private val candidateProfiles = listOf(
        CurveProfile(boardAmplitude = 0.44f, offBoardAmplitude = 0.62f, sign = 1f, wavelengthCells = 3.8f),
        CurveProfile(boardAmplitude = 0.44f, offBoardAmplitude = 0.62f, sign = -1f, wavelengthCells = 3.8f),
        CurveProfile(boardAmplitude = 0.28f, offBoardAmplitude = 0.56f, sign = 1f, wavelengthCells = 3.4f),
        CurveProfile(boardAmplitude = 0.28f, offBoardAmplitude = 0.56f, sign = -1f, wavelengthCells = 3.4f),
        CurveProfile(boardAmplitude = 0.14f, offBoardAmplitude = 0.50f, sign = 1f, wavelengthCells = 3.2f),
        CurveProfile(boardAmplitude = 0.14f, offBoardAmplitude = 0.50f, sign = -1f, wavelengthCells = 3.2f),
        // Guaranteed safe fallback inside board: strictly on clear exit ray inside board bounds,
        // then smoothly blooms into an organic S-curve once past the board edge.
        CurveProfile(boardAmplitude = 0.0f, offBoardAmplitude = 0.55f, sign = 1f, wavelengthCells = 3.6f)
    )

    fun build(
        arrow: Arrow,
        remainingArrows: List<Arrow>,
        width: Int,
        height: Int
    ): SnakeExitTrajectory {
        val dir = arrow.headDirection
        val fwdX = dir.dx.toFloat()
        val fwdY = dir.dy.toFloat()
        val perpX = -fwdY
        val perpY = fwdX

        val hx = arrow.head.x + 0.5f
        val hy = arrow.head.y + 0.5f

        val distToEdge = when (dir) {
            Direction.UP -> arrow.head.y + 0.5f
            Direction.DOWN -> (height - arrow.head.y) - 0.5f
            Direction.LEFT -> arrow.head.x + 0.5f
            Direction.RIGHT -> (width - arrow.head.x) - 0.5f
        }.coerceAtLeast(1f)

        // Build Part A: resting body spine [tail -> ... -> head] in grid units
        val bodyPtsX = ArrayList<Float>(arrow.cells.size * 2 + 2)
        val bodyPtsY = ArrayList<Float>(arrow.cells.size * 2 + 2)
        if (arrow.cells.size == 1) {
            // 1-cell arrow short stem leading into head center
            bodyPtsX.add(hx - fwdX * 0.28f)
            bodyPtsY.add(hy - fwdY * 0.28f)
            bodyPtsX.add(hx)
            bodyPtsY.add(hy)
        } else {
            // Subdivide each cell segment once so spine turns remain dense & smooth during motion
            for (i in arrow.cells.indices) {
                val cx = arrow.cells[i].x + 0.5f
                val cy = arrow.cells[i].y + 0.5f
                if (i > 0) {
                    val px = arrow.cells[i - 1].x + 0.5f
                    val py = arrow.cells[i - 1].y + 0.5f
                    bodyPtsX.add((px + cx) * 0.5f)
                    bodyPtsY.add((py + cy) * 0.5f)
                }
                bodyPtsX.add(cx)
                bodyPtsY.add(cy)
            }
        }

        // Compute resting body arc length
        var bodyArc = 0f
        for (i in 1 until bodyPtsX.size) {
            bodyArc += hypot(bodyPtsX[i] - bodyPtsX[i - 1], bodyPtsY[i] - bodyPtsY[i - 1])
        }

        // Precompute owner grid excluding this arrow for swept collision checks
        val otherArrows = remainingArrows.filter { it.id != arrow.id }
        val ownerGrid = GreedySolver.buildOwnerGrid(otherArrows, width, height)

        // Extra distance beyond board edge so the entire snake tail clears the screen
        val totalExitTravel = distToEdge + max(2.8f, bodyArc + 1.8f)

        var chosenExitPts: List<Pair<Float, Float>>? = null
        val phaseSignBias = if (arrow.id % 2 == 0) 1f else -1f
        val orderedProfiles = candidateProfiles.sortedBy {
            if (it.sign == phaseSignBias) 0 else 1
        }

        for (profile in orderedProfiles) {
            val splinePts = sampleCatmullRomExit(
                hx = hx,
                hy = hy,
                fwdX = fwdX,
                fwdY = fwdY,
                perpX = perpX,
                perpY = perpY,
                distToEdge = distToEdge,
                totalExitTravel = totalExitTravel,
                profile = profile
            )
            if (profile.boardAmplitude == 0f || isExitPathClear(splinePts, ownerGrid, width, height)) {
                chosenExitPts = splinePts
                break
            }
        }

        val exitPts = chosenExitPts ?: sampleCatmullRomExit(
            hx, hy, fwdX, fwdY, perpX, perpY, distToEdge, totalExitTravel, candidateProfiles.last()
        )

        // Concatenate Part A + Part B (skip duplicate head point at index 0 of exitPts)
        val totalPts = bodyPtsX.size + (exitPts.size - 1).coerceAtLeast(0)
        val xs = FloatArray(totalPts)
        val ys = FloatArray(totalPts)
        val arcs = FloatArray(totalPts)
        val curvatures = FloatArray(totalPts)

        var k = 0
        for (i in bodyPtsX.indices) {
            xs[k] = bodyPtsX[i]
            ys[k] = bodyPtsY[i]
            k++
        }
        for (i in 1 until exitPts.size) {
            xs[k] = exitPts[i].first
            ys[k] = exitPts[i].second
            k++
        }

        arcs[0] = 0f
        for (i in 1 until totalPts) {
            val seg = hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            arcs[i] = arcs[i - 1] + seg
        }

        // Compute discrete turning curvature for subtle organic scale/highlight pulse on curves
        for (i in 1 until totalPts - 1) {
            val ax = xs[i] - xs[i - 1]
            val ay = ys[i] - ys[i - 1]
            val bx = xs[i + 1] - xs[i]
            val by = ys[i + 1] - ys[i]
            val la = hypot(ax, ay).coerceAtLeast(1e-4f)
            val lb = hypot(bx, by).coerceAtLeast(1e-4f)
            val cross = (ax / la) * (by / lb) - (ay / la) * (bx / lb)
            curvatures[i] = abs(cross).coerceIn(0f, 1f)
        }

        return SnakeExitTrajectory(
            xs = xs,
            ys = ys,
            arcs = arcs,
            curvatures = curvatures,
            bodyArcLength = bodyArc,
            exitStartArc = bodyArc,
            totalArcLength = arcs.lastOrNull() ?: bodyArc
        )
    }

    /**
     * Generates a C1-continuous Catmull-Rom spline departing from (hx, hy) along (fwdX, fwdY)
     * with smooth serpentine S-curves that grow smoothly from 0 at the head.
     */
    private fun sampleCatmullRomExit(
        hx: Float,
        hy: Float,
        fwdX: Float,
        fwdY: Float,
        perpX: Float,
        perpY: Float,
        distToEdge: Float,
        totalExitTravel: Float,
        profile: CurveProfile
    ): List<Pair<Float, Float>> {
        // Control point spacing ~1.35 cells for natural sinusoidal S-bends
        val step = 1.35f
        val numSteps = max(4, (totalExitTravel / step).toInt() + 2)
        val ctrl = ArrayList<Pair<Float, Float>>(numSteps + 3)

        // Ghost entry control point behind head ensures exit tangent at head equals (fwdX, fwdY)
        ctrl.add((hx - fwdX * step) to (hy - fwdY * step))
        ctrl.add(hx to hy)
        // Collinear forward point guarantees tangent at (hx, hy) points strictly along (fwdX, fwdY)
        ctrl.add((hx + fwdX * step) to (hy + fwdY * step))

        for (i in 2..numSteps) {
            val d = min(totalExitTravel + 0.5f, i * step)
            // Ramp envelope: 0 at head -> full smoothly over ~1.4 cells
            val ramp = ((d - step) / 1.4f).coerceIn(0f, 1f)
            val smoothRamp = ramp * ramp * (3f - 2f * ramp)
            val amp = if (d <= distToEdge + 0.1f) {
                profile.boardAmplitude
            } else {
                val blend = ((d - distToEdge) / 1.5f).coerceIn(0f, 1f)
                profile.boardAmplitude + (profile.offBoardAmplitude - profile.boardAmplitude) * blend
            }
            val wave = sin(((d - step) / profile.wavelengthCells) * Math.PI * 2.0).toFloat()
            val lat = profile.sign * amp * smoothRamp * wave
            ctrl.add((hx + fwdX * d + perpX * lat) to (hy + fwdY * d + perpY * lat))
        }

        val samples = ArrayList<Pair<Float, Float>>(ctrl.size * 6)
        samples.add(hx to hy)

        // Evaluate Catmull-Rom segments between ctrl[1] .. ctrl[last-1]
        val subPerSeg = 6
        for (i in 1 until ctrl.size - 2) {
            val p0 = ctrl[i - 1]
            val p1 = ctrl[i]
            val p2 = ctrl[i + 1]
            val p3 = ctrl[i + 2]
            for (s in 1..subPerSeg) {
                val t = s.toFloat() / subPerSeg.toFloat()
                val pt = catmullRom(p0, p1, p2, p3, t)
                samples.add(pt)
            }
        }
        return samples
    }

    private fun catmullRom(
        p0: Pair<Float, Float>,
        p1: Pair<Float, Float>,
        p2: Pair<Float, Float>,
        p3: Pair<Float, Float>,
        t: Float
    ): Pair<Float, Float> {
        val t2 = t * t
        val t3 = t2 * t
        val x = 0.5f * (
            (2f * p1.first) +
                (-p0.first + p2.first) * t +
                (2f * p0.first - 5f * p1.first + 4f * p2.first - p3.first) * t2 +
                (-p0.first + 3f * p1.first - 3f * p2.first + p3.first) * t3
            )
        val y = 0.5f * (
            (2f * p1.second) +
                (-p0.second + p2.second) * t +
                (2f * p0.second - 5f * p1.second + 4f * p2.second - p3.second) * t2 +
                (-p0.second + 3f * p1.second - 3f * p2.second + p3.second) * t3
            )
        return x to y
    }

    /**
     * Checks whether the swept path (with tube margin) stays strictly clear of all remaining arrows.
     */
    fun isExitPathClear(
        points: List<Pair<Float, Float>>,
        ownerGrid: IntArray,
        width: Int,
        height: Int,
        clearanceRadius: Float = 0.24f
    ): Boolean {
        for (i in 1 until points.size) {
            val x = points[i].first
            val y = points[i].second
            if (x < -clearanceRadius || x >= width + clearanceRadius ||
                y < -clearanceRadius || y >= height + clearanceRadius
            ) {
                continue
            }
            val minC = floor((x - clearanceRadius).toDouble()).toInt().coerceIn(0, width - 1)
            val maxC = floor((x + clearanceRadius).toDouble()).toInt().coerceIn(0, width - 1)
            val minR = floor((y - clearanceRadius).toDouble()).toInt().coerceIn(0, height - 1)
            val maxR = floor((y + clearanceRadius).toDouble()).toInt().coerceIn(0, height - 1)
            for (r in minR..maxR) {
                for (c in minC..maxC) {
                    if (ownerGrid[r * width + c] != -1) {
                        return false
                    }
                }
            }
        }
        return true
    }
}
