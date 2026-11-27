package com.yourname.arrowblast

import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.BoardMetrics
import com.yourname.arrowblast.game.model.Cell
import com.yourname.arrowblast.game.solver.GreedySolver
import com.yourname.arrowblast.render.HitDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HitDetectionAndHintTest {

    @Test
    fun hitDetectorFindsExactAndNearbyTappedArrow() {
        val a1 = Arrow(1, listOf(Cell(0, 0), Cell(1, 0), Cell(2, 0)))
        val a2 = Arrow(2, listOf(Cell(0, 3), Cell(1, 3), Cell(2, 3)))
        val metrics = BoardMetrics(
            cellSizePx = 40f,
            offsetX = 100f,
            offsetY = 100f,
            boardWidthPx = 200f,
            boardHeightPx = 200f
        )

        // Exact tap on middle cell of arrow 1 -> center at x = 100 + 1.5*40 = 160, y = 100 + 0.5*40 = 120
        val hit1 = HitDetector.findTappedArrow(listOf(a1, a2), metrics, 160f, 120f, 1f)
        assertEquals(1, hit1?.id)

        // Slightly off-center tap within touch tolerance on arrow 2 -> center y = 100 + 3.5*40 = 240
        val hit2 = HitDetector.findTappedArrow(listOf(a1, a2), metrics, 145f, 255f, 1f)
        assertEquals(2, hit2?.id)
    }

    @Test
    fun hintPicksFreeArrowOnLongestDependencyChain() {
        // Arrow 1 (free pointing RIGHT) blocks Arrow 2 (pointing DOWN), which blocks Arrow 3 (pointing RIGHT).
        // Arrow 4 (free pointing UP) unblocks nothing.
        // Expected hint: Arrow 1 (chain length 3) rather than Arrow 4 (chain length 1).
        val a1 = Arrow(1, listOf(Cell(2, 2), Cell(3, 2))) // head (3,2) RIGHT -> free
        val a2 = Arrow(2, listOf(Cell(2, 0), Cell(2, 1))) // head (2,1) DOWN -> ray hits (2,2) owned by a1!
        val a3 = Arrow(3, listOf(Cell(0, 0), Cell(1, 0))) // head (1,0) RIGHT -> ray hits (2,0) owned by a2!
        val a4 = Arrow(4, listOf(Cell(4, 1), Cell(4, 0))) // head (4,0) UP -> free, unlocks nothing

        val arrows = listOf(a1, a2, a3, a4)
        val freeIds = GreedySolver.findFreeArrowIds(arrows, 5, 5)
        assertTrue(freeIds.contains(1))
        assertTrue(freeIds.contains(4))

        val picked = GreedySolver.pickHintArrow(arrows, 5, 5)
        assertNotNull(picked)
        assertEquals(1, picked?.id)
        assertTrue(freeIds.contains(picked!!.id))
    }
}
