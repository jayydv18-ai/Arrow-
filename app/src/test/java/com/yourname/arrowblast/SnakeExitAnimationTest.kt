package com.yourname.arrowblast

import com.yourname.arrowblast.game.generator.LevelGenerator
import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.Cell
import com.yourname.arrowblast.game.model.Direction
import com.yourname.arrowblast.game.solver.GreedySolver
import com.yourname.arrowblast.render.SnakeExitPathBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

class SnakeExitAnimationTest {

    @Test
    fun oneCellArrowsAllDirectionsFollowSmoothSerpentineExitAndClearBoard() {
        val width = 18
        val height = 14
        Direction.entries.forEachIndexed { idx, dir ->
            val arrow = Arrow(
                id = idx + 1,
                cells = listOf(Cell(9, 7)),
                explicitDirection = dir
            )
            val traj = SnakeExitPathBuilder.build(arrow, listOf(arrow), width, height)

            assertTrue("Trajectory should extend beyond resting body", traj.totalArcLength > traj.bodyArcLength + 4f)

            // At t=0 head sits at resting cell center and points along headDirection
            val headStart = traj.evaluateAtArc(traj.bodyArcLength)
            assertEquals(9.5f, headStart.x, 0.01f)
            assertEquals(7.5f, headStart.y, 0.01f)
            assertEquals(dir.dx.toFloat(), headStart.dirX, 0.08f)
            assertEquals(dir.dy.toFloat(), headStart.dirY, 0.08f)

            // Verify serpentine lateral motion exists on open board
            var maxPerpOffset = 0f
            val perpX = -dir.dy.toFloat()
            val perpY = dir.dx.toFloat()
            for (step in 1..24) {
                val arc = traj.bodyArcLength + (step / 24f) * (traj.totalArcLength - traj.bodyArcLength)
                val s = traj.evaluateAtArc(arc)
                val lateral = abs((s.x - 9.5f) * perpX + (s.y - 7.5f) * perpY)
                if (lateral > maxPerpOffset) maxPerpOffset = lateral
            }
            assertTrue("Expected noticeable S-curve wave for $dir, got $maxPerpOffset", maxPerpOffset > 0.25f)

            // At t=1 tail must completely exit board bounds
            val tailEnd = traj.evaluateAtArc(traj.totalArcLength - traj.bodyArcLength)
            val isOutside = tailEnd.x < 0f || tailEnd.x >= width.toFloat() ||
                tailEnd.y < 0f || tailEnd.y >= height.toFloat()
            assertTrue("Tail should exit board for $dir, ended at (${tailEnd.x}, ${tailEnd.y})", isOutside)
        }
    }

    @Test
    fun bentArrowPreservesConstantBodyArcLengthAndTailFollowsExactHeadPath() {
        // U-shaped snake heading RIGHT
        val cells = listOf(
            Cell(2, 6), Cell(2, 5), Cell(2, 4),
            Cell(3, 4), Cell(4, 4), Cell(5, 4),
            Cell(5, 5), Cell(5, 6), Cell(6, 6), Cell(7, 6)
        )
        val arrow = Arrow(id = 10, cells = cells)
        val traj = SnakeExitPathBuilder.build(arrow, listOf(arrow), width = 18, height = 14)

        val xs = FloatArray(512)
        val ys = FloatArray(512)

        // Check resting snapshot matches arrow cells at t=0
        val count0 = traj.sampleSpineRange(0f, traj.bodyArcLength, xs, ys)
        assertTrue(count0 >= cells.size)
        assertEquals(cells.first().x + 0.5f, xs[0], 0.01f)
        assertEquals(cells.first().y + 0.5f, ys[0], 0.01f)
        assertEquals(cells.last().x + 0.5f, xs[count0 - 1], 0.01f)
        assertEquals(cells.last().y + 0.5f, ys[count0 - 1], 0.01f)

        // Check spine arc length stays invariant across animation progress
        for (k in 0..20) {
            val t = k / 20f
            val headArc = traj.bodyArcLength + t * (traj.totalArcLength - traj.bodyArcLength)
            val tailArc = headArc - traj.bodyArcLength
            val cnt = traj.sampleSpineRange(tailArc, headArc, xs, ys)
            assertTrue(cnt >= 2)

            var measuredArc = 0f
            for (i in 1 until cnt) {
                measuredArc += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            }
            assertEquals(
                "Spine arc length should stay preserved at t=$t",
                traj.bodyArcLength,
                measuredArc,
                0.08f
            )
        }

        // Tail must pass through head's original cell center at headArc == 2 * bodyArcLength
        val whenTailReachesOldHead = traj.evaluateAtArc(traj.bodyArcLength)
        assertEquals(cells.last().x + 0.5f, whenTailReachesOldHead.x, 0.02f)
        assertEquals(cells.last().y + 0.5f, whenTailReachesOldHead.y, 0.02f)
    }

    @Test
    fun tightCorridorCollisionAvoidanceDoesNotIntersectAdjacentArrows() {
        val width = 18
        val height = 14
        // Target arrow at row 7, col 2..4 heading RIGHT
        val freeArrow = Arrow(
            id = 1,
            cells = listOf(Cell(2, 7), Cell(3, 7), Cell(4, 7))
        )
        // Wall of neighboring arrows flanking immediately above (row 6) and below (row 8) its exit ray!
        val blockers = listOf(
            Arrow(id = 2, cells = (5..17).map { Cell(it, 6) }),
            Arrow(id = 3, cells = (5..17).map { Cell(it, 8) })
        )
        val all = listOf(freeArrow) + blockers
        val traj = SnakeExitPathBuilder.build(freeArrow, all, width, height)

        val ownerGrid = GreedySolver.buildOwnerGrid(blockers, width, height)

        // Every sample along exit portion inside board must NOT hit any blocker cell
        var arc = traj.exitStartArc + 0.1f
        while (arc <= traj.totalArcLength) {
            val s = traj.evaluateAtArc(arc)
            val col = floor(s.x.toDouble()).toInt()
            val row = floor(s.y.toDouble()).toInt()
            if (col in 0 until width && row in 0 until height) {
                assertEquals(
                    "Exit spline collided with blocker at ($col, $row) [x=${s.x}, y=${s.y}]",
                    -1,
                    ownerGrid[row * width + col]
                )
            }
            arc += 0.15f
        }
    }

    @Test
    fun longMultiBendSnakeOn40x40BoardExitsCleanlyWithoutBufferOverflow() {
        val width = 40
        val height = 40
        // 35-cell winding snake inside 40x40 board exiting UP from col 20
        val cells = buildList {
            for (c in 6..18) add(Cell(c, 30))
            for (r in 29 downTo 18) add(Cell(18, r))
            add(Cell(19, 18))
            for (r in 18 downTo 10) add(Cell(20, r))
        }
        val longSnake = Arrow(id = 99, cells = cells)
        val traj = SnakeExitPathBuilder.build(longSnake, listOf(longSnake), width, height)

        val smallBufferX = FloatArray(128)
        val smallBufferY = FloatArray(128)
        val largeBufferX = FloatArray(512)
        val largeBufferY = FloatArray(512)

        for (step in 0..10) {
            val t = step / 10f
            val headArc = traj.bodyArcLength + t * (traj.totalArcLength - traj.bodyArcLength)
            val tailArc = headArc - traj.bodyArcLength

            val smallCount = traj.sampleSpineRange(tailArc, headArc, smallBufferX, smallBufferY)
            assertTrue(smallCount in 2..128)

            val largeCount = traj.sampleSpineRange(tailArc, headArc, largeBufferX, largeBufferY)
            assertTrue(largeCount in 2..512)
        }

        val tailFinal = traj.evaluateAtArc(traj.totalArcLength - traj.bodyArcLength)
        assertTrue("Long snake tail should finish above board (y < 0), got ${tailFinal.y}", tailFinal.y < 0f)
    }

    @Test
    fun consecutiveRemovalsAcrossRealGeneratedLevelsProduceSafeCompleteExits() {
        val testLevels = listOf(1, 10, 50) // small, medium, 40x40-class boss
        for (lvlNum in testLevels) {
            val puzzle = LevelGenerator.generate(lvlNum)
            val remaining = puzzle.arrows.toMutableList()

            while (remaining.isNotEmpty()) {
                val ownerGrid = GreedySolver.buildOwnerGrid(remaining, puzzle.width, puzzle.height)
                val freeList = remaining.filter {
                    GreedySolver.checkExit(it, ownerGrid, puzzle.width, puzzle.height).isFree
                }
                assertFalse("Level $lvlNum must remain solvable at ${remaining.size} arrows", freeList.isEmpty())

                val nextArrow = freeList.first()
                val traj = SnakeExitPathBuilder.build(nextArrow, remaining, puzzle.width, puzzle.height)

                val others = remaining.filter { it.id != nextArrow.id }
                val othersGrid = GreedySolver.buildOwnerGrid(others, puzzle.width, puzzle.height)

                // Verify entire swept exit portion avoids every remaining arrow on the board
                var arc = traj.exitStartArc + 0.08f
                while (arc <= traj.totalArcLength) {
                    val sample = traj.evaluateAtArc(arc)
                    val col = floor(sample.x.toDouble()).toInt()
                    val row = floor(sample.y.toDouble()).toInt()
                    if (col in 0 until puzzle.width && row in 0 until puzzle.height) {
                        assertEquals(
                            "Lvl $lvlNum arrow ${nextArrow.id} overlapped other arrow at ($col,$row)",
                            -1,
                            othersGrid[row * puzzle.width + col]
                        )
                    }
                    arc += 0.25f
                }

                // Verify tail completely leaves board bounds by end of trajectory
                val finalTail = traj.evaluateAtArc(traj.totalArcLength - traj.bodyArcLength)
                val exited = finalTail.x < 0f || finalTail.x >= puzzle.width.toFloat() ||
                    finalTail.y < 0f || finalTail.y >= puzzle.height.toFloat()
                assertTrue(
                    "Lvl $lvlNum arrow ${nextArrow.id} tail did not clear board: (${finalTail.x}, ${finalTail.y})",
                    exited
                )

                remaining.removeAll { it.id == nextArrow.id }
            }
        }
    }
}
