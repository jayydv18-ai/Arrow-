package com.yourname.arrowblast

import com.yourname.arrowblast.game.shapes.ShapeLibrary
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeLibraryTest {

    @Test
    fun hasAtLeast64TemplatesAndAllShapesAreConnected() {
        assertTrue("Expected >= 64 templates, got ${ShapeLibrary.templateCount}", ShapeLibrary.templateCount >= 64)

        var prevBaseId: String? = null
        for (lvl in 1..200) {
            val isBoss = lvl % 25 == 0
            val shape = ShapeLibrary.shapeForLevel(lvl, targetLongSide = 24, isBoss = isBoss, previousBaseId = prevBaseId)
            val baseId = ShapeLibrary.baseIdOf(shape.id)

            assertTrue("Shape $baseId at level $lvl must be connected", ShapeLibrary.isConnected(shape.mask, shape.width, shape.height))
            assertTrue("Shape $baseId at level $lvl has too few cells", shape.activeCellCount >= 20)
            if (prevBaseId != null) {
                assertNotEquals("Consecutive repeat at level $lvl", prevBaseId, baseId)
            }
            prevBaseId = baseId
        }
    }
}
