package com.yourname.arrowblast

import com.yourname.arrowblast.game.generator.LevelGenerator
import com.yourname.arrowblast.game.model.Direction
import com.yourname.arrowblast.game.solver.GreedySolver
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ColorAssignmentTest {

    @Test
    fun adjacentArrowsReceiveDistinctColors() {
        for (lvl in listOf(1, 5, 12, 25)) {
            val puzzle = LevelGenerator.generate(lvl)
            val ownerGrid = GreedySolver.buildOwnerGrid(puzzle.arrows, puzzle.width, puzzle.height)
            val colorMap = puzzle.arrows.associate { it.id to it.colorIndex }

            for (arrow in puzzle.arrows) {
                val c = colorMap.getValue(arrow.id)
                for (cell in arrow.cells) {
                    for (dir in Direction.entries) {
                        val nx = cell.x + dir.dx
                        val ny = cell.y + dir.dy
                        if (nx in 0 until puzzle.width && ny in 0 until puzzle.height) {
                            val neighborId = ownerGrid[ny * puzzle.width + nx]
                            if (neighborId != -1 && neighborId != arrow.id) {
                                // With 6 colors on planar grid graphs, neighbors should almost always be distinct;
                                // check direct blocker separation as well
                                assertNotEquals(
                                    "Level $lvl arrows ${arrow.id} and $neighborId share color $c",
                                    c,
                                    colorMap.getValue(neighborId)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
