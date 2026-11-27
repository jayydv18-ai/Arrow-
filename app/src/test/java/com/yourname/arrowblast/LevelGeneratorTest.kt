package com.yourname.arrowblast

import com.yourname.arrowblast.game.generator.LevelGenerator
import com.yourname.arrowblast.game.shapes.ShapeLibrary
import com.yourname.arrowblast.game.solver.GreedySolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelGeneratorTest {

    @Test
    fun levels1To1500AreHoleFreeValidAnd100PercentSolvable() {
        val samplePrintLevels = setOf(1, 2, 3, 5, 10, 20, 25, 50, 100, 250, 500, 1000, 1500)
        var prevBaseId: String? = null
        val startNs = System.nanoTime()

        for (lvl in 1..1500) {
            val puzzle = LevelGenerator.generate(lvl, prevBaseId)
            val baseId = ShapeLibrary.baseIdOf(puzzle.shape.id)

            if (prevBaseId != null) {
                assertNotEquals("Consecutive shape repeat at level $lvl", prevBaseId, baseId)
            }
            prevBaseId = baseId

            // Verify every mask cell is covered once (no holes, no overlaps)
            val covered = HashSet<Int>(puzzle.shape.activeCellCount * 2)
            for (arrow in puzzle.arrows) {
                // Verify arrow cells are orthogonally connected
                for (i in 0 until arrow.cells.size - 1) {
                    val a = arrow.cells[i]
                    val b = arrow.cells[i + 1]
                    val manhattan = kotlin.math.abs(a.x - b.x) + kotlin.math.abs(a.y - b.y)
                    assertEquals("Non-adjacent step in arrow ${arrow.id} at level $lvl", 1, manhattan)
                }
                for (c in arrow.cells) {
                    assertTrue(
                        "Arrow ${arrow.id} cell outside mask at level $lvl",
                        puzzle.shape.isInside(c.x, c.y)
                    )
                    val idx = c.y * puzzle.width + c.x
                    assertTrue("Overlapping cell $c at level $lvl", covered.add(idx))
                }
            }
            assertEquals(
                "Holes present in mask at level $lvl",
                puzzle.shape.activeCellCount,
                covered.size
            )

            // Verify 100% greedy solvability
            val solve = GreedySolver.solve(puzzle.arrows, puzzle.width, puzzle.height)
            assertTrue("Level $lvl was not solvable!", solve.solvable)
            assertEquals(puzzle.arrows.size, solve.solutionOrder.size)

            if (lvl in samplePrintLevels) {
                println(
                    "Lv %-4d | %-16s | %2dx%-2d | arrows=%3d | initFree=%2d | avgFree=%.2f | depth=%2d | 1c=%.1f%%"
                        .format(
                            lvl,
                            puzzle.shape.name,
                            puzzle.width,
                            puzzle.height,
                            puzzle.arrows.size,
                            puzzle.initialFreeCount,
                            puzzle.averageFreeCount,
                            puzzle.maxDependencyDepth,
                            puzzle.oneCellPercentage
                        )
                )
            }
        }

        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        println("Generated and verified 1500 levels in ${elapsedMs}ms (${elapsedMs / 1500.0}ms/level avg)")
    }
}
