package com.yourname.arrowblast.game.model

import kotlin.math.max
import kotlin.math.min

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    RIGHT(1, 0),
    DOWN(0, 1),
    LEFT(-1, 0);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        RIGHT -> LEFT
        DOWN -> UP
        LEFT -> RIGHT
    }

    fun cw(): Direction = when (this) {
        UP -> RIGHT
        RIGHT -> DOWN
        DOWN -> LEFT
        LEFT -> UP
    }

    fun ccw(): Direction = when (this) {
        UP -> LEFT
        RIGHT -> UP
        DOWN -> RIGHT
        LEFT -> DOWN
    }

    companion object {
        fun fromDelta(dx: Int, dy: Int): Direction? = when {
            dx == 0 && dy == -1 -> UP
            dx == 1 && dy == 0 -> RIGHT
            dx == 0 && dy == 1 -> DOWN
            dx == -1 && dy == 0 -> LEFT
            else -> null
        }
    }
}

data class Cell(val x: Int, val y: Int) {
    operator fun plus(dir: Direction): Cell = Cell(x + dir.dx, y + dir.dy)
}

data class Arrow(
    val id: Int,
    val cells: List<Cell>,
    val explicitDirection: Direction? = null,
    val colorIndex: Int = 0
) {
    init {
        require(cells.isNotEmpty()) { "Arrow $id cannot have empty cells" }
    }

    val length: Int get() = cells.size
    val tail: Cell get() = cells.first()
    val head: Cell get() = cells.last()

    val headDirection: Direction
        get() = if (cells.size >= 2) {
            val prev = cells[cells.size - 2]
            val h = cells.last()
            Direction.fromDelta(h.x - prev.x, h.y - prev.y)
                ?: explicitDirection
                ?: Direction.RIGHT
        } else {
            explicitDirection ?: Direction.RIGHT
        }

    val minX: Int = cells.minOf { it.x }
    val maxX: Int = cells.maxOf { it.x }
    val minY: Int = cells.minOf { it.y }
    val maxY: Int = cells.maxOf { it.y }

    fun withColor(colorIndex: Int): Arrow = copy(colorIndex = colorIndex)
}

data class LevelShape(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val mask: BooleanArray,
    val isBoss: Boolean = false
) {
    val activeCellCount: Int by lazy { mask.count { it } }

    fun isInside(x: Int, y: Int): Boolean =
        x in 0 until width && y in 0 until height && mask[y * width + x]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LevelShape) return false
        return id == other.id && width == other.width && height == other.height &&
            isBoss == other.isBoss && mask.contentEquals(other.mask)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + isBoss.hashCode()
        result = 31 * result + mask.contentHashCode()
        return result
    }
}

data class PuzzleLevel(
    val levelNumber: Int,
    val seed: Long,
    val shape: LevelShape,
    val arrows: List<Arrow>,
    val solutionOrder: List<Int>,
    val isBoss: Boolean,
    val initialFreeCount: Int,
    val averageFreeCount: Double,
    val maxDependencyDepth: Int,
    val generatorVersion: Int
) {
    val width: Int get() = shape.width
    val height: Int get() = shape.height
    val oneCellArrowCount: Int get() = arrows.count { it.length == 1 }
    val oneCellPercentage: Double
        get() = if (arrows.isEmpty()) 0.0 else (oneCellArrowCount * 100.0) / arrows.size
}

data class BoardMetrics(
    val cellSizePx: Float,
    val offsetX: Float,
    val offsetY: Float,
    val boardWidthPx: Float,
    val boardHeightPx: Float
) {
    fun cellCenterX(col: Int): Float = offsetX + (col + 0.5f) * cellSizePx
    fun cellCenterY(row: Int): Float = offsetY + (row + 0.5f) * cellSizePx

    fun worldToGridCol(wx: Float): Int = kotlin.math.floor(((wx - offsetX) / cellSizePx).toDouble()).toInt()
    fun worldToGridRow(wy: Float): Int = kotlin.math.floor(((wy - offsetY) / cellSizePx).toDouble()).toInt()
}

data class FlyingArrowState(
    val arrow: Arrow,
    val startTimeNs: Long,
    val durationNs: Long,
    val trajectory: com.yourname.arrowblast.render.SnakeExitTrajectory
)

data class BlockedArrowState(
    val arrow: Arrow,
    val blockerCell: Cell?,
    val startTimeNs: Long,
    val durationNs: Long = 320_000_000L
)

data class HintHighlightState(
    val arrowId: Int,
    val startTimeNs: Long,
    val durationNs: Long = 2_400_000_000L
)

data class LevelRecord(
    val levelNumber: Int,
    val stars: Int,
    val bestTimeSeconds: Int,
    val completed: Boolean
)

fun computeDifficultyTarget(levelNumber: Int): DifficultyProfile {
    val lvl = max(1, levelNumber)
    val isBoss = lvl % 25 == 0

    // Preserve exact Levels 1..30 tuning so original layouts and difficulty remain unchanged
    if (lvl <= 30) {
        val baseGrid = min(40, 18 + (lvl - 1) / 3)
        val gridLongSide = if (isBoss) min(40, baseGrid + 4) else baseGrid

        val progress = ((lvl - 1).coerceAtMost(99)) / 99.0
        val minLen = (4 + (progress * 5.0).toInt()).coerceIn(4, 9)
        val maxLen = (14 + (progress * 46.0).toInt()).coerceIn(14, 60)

        val maxAvgFree = if (lvl <= 10) 2.6 else 2.1
        val minDepth = when {
            lvl <= 2 -> 3
            lvl <= 5 -> 5
            lvl <= 15 -> 8
            else -> 12
        }

        return DifficultyProfile(
            levelNumber = lvl,
            isBoss = isBoss,
            gridLongSide = gridLongSide,
            minLen = minLen,
            maxLen = maxLen,
            targetInitialFreeMin = 1,
            targetInitialFreeMax = if (lvl <= 3) 4 else 3,
            targetMaxAverageFree = maxAvgFree,
            targetMinDepth = minDepth
        )
    }

    // Levels 31..150 progressive escalation across Medium-Hard -> Hard -> Very Hard -> Extreme -> Apex
    val (baseGrid, minLen, maxLen, initFreeMax, maxAvgFree, minDepth) = when {
        lvl <= 50 -> {
            // Medium to Hard
            val t = (lvl - 31) / 19.0
            DifficultyParams(
                grid = 29 + (t * 6.0).toInt(),
                minLen = 6 + if (lvl >= 42) 1 else 0,
                maxLen = 30 + (t * 12.0).toInt(),
                initFreeMax = 3,
                maxAvgFree = 1.70 - t * 0.12,
                minDepth = 14 + (t * 4.0).toInt()
            )
        }
        lvl <= 70 -> {
            // Hard
            val t = (lvl - 51) / 19.0
            DifficultyParams(
                grid = 34 + (t * 4.0).toInt(),
                minLen = 6 + if (lvl >= 60) 2 else 1,
                maxLen = 38 + (t * 12.0).toInt(),
                initFreeMax = 2,
                maxAvgFree = 1.52 - t * 0.12,
                minDepth = 18 + (t * 4.0).toInt()
            )
        }
        lvl <= 90 -> {
            // Very Hard
            val t = (lvl - 71) / 19.0
            DifficultyParams(
                grid = 37 + (t * 3.0).toInt(),
                minLen = 7 + if (lvl >= 80) 2 else 1,
                maxLen = 46 + (t * 10.0).toInt(),
                initFreeMax = 2,
                maxAvgFree = 1.38 - t * 0.10,
                minDepth = 22 + (t * 5.0).toInt()
            )
        }
        lvl <= 120 -> {
            // Extreme (91..120)
            val t = (lvl - 91) / 29.0
            DifficultyParams(
                grid = 39,
                minLen = 8,
                maxLen = 52 + (t * 10.0).toInt(),
                initFreeMax = 1,
                maxAvgFree = 1.20 - t * 0.10,
                minDepth = 28 + (t * 6.0).toInt()
            )
        }
        else -> {
            // Apex Extreme (121..150+)
            val t = ((lvl - 121).coerceAtMost(29)) / 29.0
            DifficultyParams(
                grid = 40,
                minLen = 8,
                maxLen = 64,
                initFreeMax = 1,
                maxAvgFree = 1.08 - t * 0.06,
                minDepth = 34 + (t * 8.0).toInt()
            )
        }
    }

    val gridLongSide = if (isBoss) min(40, baseGrid + 3) else min(40, baseGrid)

    return DifficultyProfile(
        levelNumber = lvl,
        isBoss = isBoss,
        gridLongSide = gridLongSide,
        minLen = minLen,
        maxLen = maxLen,
        targetInitialFreeMin = 1,
        targetInitialFreeMax = initFreeMax,
        targetMaxAverageFree = maxAvgFree,
        targetMinDepth = minDepth
    )
}

private data class DifficultyParams(
    val grid: Int,
    val minLen: Int,
    val maxLen: Int,
    val initFreeMax: Int,
    val maxAvgFree: Double,
    val minDepth: Int
)

data class DifficultyProfile(
    val levelNumber: Int,
    val isBoss: Boolean,
    val gridLongSide: Int,
    val minLen: Int,
    val maxLen: Int,
    val targetInitialFreeMin: Int,
    val targetInitialFreeMax: Int,
    val targetMaxAverageFree: Double,
    val targetMinDepth: Int
)
