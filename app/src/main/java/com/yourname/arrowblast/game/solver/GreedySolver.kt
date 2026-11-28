package com.yourname.arrowblast.game.solver

import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.Cell
import com.yourname.arrowblast.game.model.Direction
import kotlin.math.max

data class SolveResult(
    val solvable: Boolean,
    val solutionOrder: List<Int>,
    val initialFreeCount: Int,
    val averageFreeCount: Double,
    val maxDependencyDepth: Int,
    val remainingBlockedIds: Set<Int>
)

data class ExitCheck(
    val isFree: Boolean,
    val firstBlockerId: Int?,
    val blockerCell: Cell?,
    val cellsToBoardEdge: Int,
    val distanceToBlocker: Int
)

object GreedySolver {

    fun buildOwnerGrid(arrows: Collection<Arrow>, width: Int, height: Int): IntArray {
        val grid = IntArray(width * height) { -1 }
        for (arrow in arrows) {
            for (cell in arrow.cells) {
                if (cell.x in 0 until width && cell.y in 0 until height) {
                    grid[cell.y * width + cell.x] = arrow.id
                }
            }
        }
        return grid
    }

    fun checkExit(
        arrow: Arrow,
        ownerGrid: IntArray,
        width: Int,
        height: Int
    ): ExitCheck {
        val dir = arrow.headDirection
        var x = arrow.head.x + dir.dx
        var y = arrow.head.y + dir.dy
        var steps = 0

        while (x in 0 until width && y in 0 until height) {
            steps++
            val owner = ownerGrid[y * width + x]
            if (owner != -1) {
                return ExitCheck(
                    isFree = false,
                    firstBlockerId = owner,
                    blockerCell = Cell(x, y),
                    cellsToBoardEdge = countStepsToEdge(arrow.head, dir, width, height),
                    distanceToBlocker = steps
                )
            }
            x += dir.dx
            y += dir.dy
        }

        return ExitCheck(
            isFree = true,
            firstBlockerId = null,
            blockerCell = null,
            cellsToBoardEdge = steps + 1,
            distanceToBlocker = steps + 1
        )
    }

    private fun countStepsToEdge(head: Cell, dir: Direction, width: Int, height: Int): Int = when (dir) {
        Direction.UP -> head.y + 1
        Direction.DOWN -> height - head.y
        Direction.LEFT -> head.x + 1
        Direction.RIGHT -> width - head.x
    }

    fun findFreeArrowIds(
        arrows: Collection<Arrow>,
        width: Int,
        height: Int
    ): Set<Int> {
        val ownerGrid = buildOwnerGrid(arrows, width, height)
        val free = LinkedHashSet<Int>()
        for (arrow in arrows) {
            if (checkExit(arrow, ownerGrid, width, height).isFree) {
                free.add(arrow.id)
            }
        }
        return free
    }

    /**
     * Finds all remaining arrows whose exit ray hits [arrow] or any other remaining arrow
     * in a dependency chain, and evaluates the greedy solve trajectory.
     */
    fun solve(arrows: List<Arrow>, width: Int, height: Int): SolveResult {
        if (arrows.isEmpty()) {
            return SolveResult(
                solvable = true,
                solutionOrder = emptyList(),
                initialFreeCount = 0,
                averageFreeCount = 0.0,
                maxDependencyDepth = 0,
                remainingBlockedIds = emptySet()
            )
        }

        val byId = LinkedHashMap<Int, Arrow>(arrows.size * 2)
        for (a in arrows) byId[a.id] = a

        val ownerGrid = buildOwnerGrid(arrows, width, height)

        // Precompute full dependency set: arrow A depends on every arrow B along A's exit ray.
        // We compute remaining blockers per step using ownerGrid directly for 100% fidelity.
        val remaining = LinkedHashMap<Int, Arrow>(byId)
        val order = ArrayList<Int>(arrows.size)
        val depthMap = HashMap<Int, Int>(arrows.size * 2)

        // Track last blocker depth along ray for chain depth calculation
        val directBlockers = HashMap<Int, Set<Int>>(arrows.size * 2)
        val reverseBlockers = HashMap<Int, MutableList<Int>>(arrows.size * 2)
        for (a in arrows) {
            val blockers = HashSet<Int>()
            val dir = a.headDirection
            var x = a.head.x + dir.dx
            var y = a.head.y + dir.dy
            while (x in 0 until width && y in 0 until height) {
                val occ = ownerGrid[y * width + x]
                if (occ != -1) {
                    if (occ == a.id) {
                        // Self-blocking arrow is never solvable
                        return SolveResult(
                            solvable = false,
                            solutionOrder = emptyList(),
                            initialFreeCount = 0,
                            averageFreeCount = 0.0,
                            maxDependencyDepth = 0,
                            remainingBlockedIds = byId.keys.toSet()
                        )
                    }
                    blockers.add(occ)
                    reverseBlockers.getOrPut(occ) { ArrayList() }.add(a.id)
                }
                x += dir.dx
                y += dir.dy
            }
            directBlockers[a.id] = blockers
        }

        var initialFreeCount = -1
        var totalFreeAcrossSteps = 0L
        var stepCount = 0
        var maxDepth = 0

        while (remaining.isNotEmpty()) {
            val freeBatch = ArrayList<Arrow>()
            for (a in remaining.values) {
                val blockers = directBlockers[a.id] ?: emptySet()
                var blocked = false
                for (bId in blockers) {
                    if (remaining.containsKey(bId)) {
                        blocked = true
                        break
                    }
                }
                if (!blocked) {
                    freeBatch.add(a)
                }
            }

            if (initialFreeCount == -1) {
                initialFreeCount = freeBatch.size
            }

            if (freeBatch.isEmpty()) {
                return SolveResult(
                    solvable = false,
                    solutionOrder = order,
                    initialFreeCount = initialFreeCount.coerceAtLeast(0),
                    averageFreeCount = if (stepCount == 0) 0.0 else totalFreeAcrossSteps.toDouble() / stepCount,
                    maxDependencyDepth = maxDepth,
                    remainingBlockedIds = remaining.keys.toSet()
                )
            }

            // Pick a single free arrow deterministically (prefer shortest-unblocking or lowest id)
            // to accurately track per-tap average free count across the solve.
            totalFreeAcrossSteps += freeBatch.size
            stepCount++

            // Choose the free arrow that unlocks the most downstream arrows to model realistic player progression
            var chosen = freeBatch.first()
            var bestUnblocks = -1
            for (candidate in freeBatch) {
                val dependents = reverseBlockers[candidate.id]
                var unblocks = 0
                if (dependents != null) {
                    for (i in dependents.indices) {
                        if (remaining.containsKey(dependents[i])) unblocks++
                    }
                }
                if (unblocks > bestUnblocks) {
                    bestUnblocks = unblocks
                    chosen = candidate
                }
            }

            val blockersOfChosen = directBlockers[chosen.id] ?: emptySet()
            var d = 1
            for (bId in blockersOfChosen) {
                val bd = depthMap[bId] ?: 0
                if (bd + 1 > d) d = bd + 1
            }
            depthMap[chosen.id] = d
            if (d > maxDepth) maxDepth = d

            order.add(chosen.id)
            remaining.remove(chosen.id)
        }

        return SolveResult(
            solvable = true,
            solutionOrder = order,
            initialFreeCount = initialFreeCount.coerceAtLeast(0),
            averageFreeCount = if (stepCount == 0) 0.0 else totalFreeAcrossSteps.toDouble() / stepCount,
            maxDependencyDepth = maxDepth,
            remainingBlockedIds = emptySet()
        )
    }

    /**
     * Picks a currently FREE arrow that lies on the longest remaining dependency chain,
     * i.e. removing it enables the deepest downstream cascade of removals.
     */
    fun pickHintArrow(arrows: List<Arrow>, width: Int, height: Int): Arrow? {
        if (arrows.isEmpty()) return null
        val ownerGrid = buildOwnerGrid(arrows, width, height)
        val freeArrows = arrows.filter { checkExit(it, ownerGrid, width, height).isFree }
        if (freeArrows.isEmpty()) return null
        if (freeArrows.size == 1) return freeArrows.first()

        // Build reverse dependency graph: blockerId -> list of arrowIds whose exit ray hits blockerId
        val unlocks = HashMap<Int, MutableList<Int>>(arrows.size * 2)
        val remainingIds = arrows.map { it.id }.toHashSet()
        for (a in arrows) {
            val dir = a.headDirection
            var x = a.head.x + dir.dx
            var y = a.head.y + dir.dy
            while (x in 0 until width && y in 0 until height) {
                val occ = ownerGrid[y * width + x]
                if (occ != -1 && occ != a.id && remainingIds.contains(occ)) {
                    unlocks.getOrPut(occ) { ArrayList() }.add(a.id)
                }
                x += dir.dx
                y += dir.dy
            }
        }

        // Longest chain length starting from each node via memoized DFS
        val memo = HashMap<Int, Int>(arrows.size * 2)
        val visiting = HashSet<Int>()

        fun chainDepth(id: Int): Int {
            memo[id]?.let { return it }
            if (!visiting.add(id)) return 1
            var bestChild = 0
            val children = unlocks[id]
            if (children != null) {
                for (child in children) {
                    bestChild = max(bestChild, chainDepth(child))
                }
            }
            visiting.remove(id)
            val res = 1 + bestChild
            memo[id] = res
            return res
        }

        var bestArrow = freeArrows.first()
        var bestScore = -1
        for (candidate in freeArrows) {
            val depth = chainDepth(candidate.id)
            val directFanout = unlocks[candidate.id]?.size ?: 0
            val score = depth * 100 + directFanout * 10 + candidate.length
            if (score > bestScore) {
                bestScore = score
                bestArrow = candidate
            }
        }
        return bestArrow
    }

    /**
     * Graph-colors arrows using DSATUR so adjacent or blocking arrows never share a color.
     */
    fun assignDistinctColors(
        arrows: List<Arrow>,
        width: Int,
        height: Int,
        paletteSize: Int = 6
    ): List<Arrow> {
        if (arrows.isEmpty()) return emptyList()
        val ownerGrid = buildOwnerGrid(arrows, width, height)
        val adj = HashMap<Int, HashSet<Int>>(arrows.size * 2)
        for (a in arrows) adj[a.id] = HashSet()

        val dirs = Direction.entries
        for (a in arrows) {
            val aNeighbors = adj.getValue(a.id)
            for (c in a.cells) {
                for (d in dirs) {
                    val nx = c.x + d.dx
                    val ny = c.y + d.dy
                    if (nx in 0 until width && ny in 0 until height) {
                        val occ = ownerGrid[ny * width + nx]
                        if (occ != -1 && occ != a.id) {
                            aNeighbors.add(occ)
                            adj.getValue(occ).add(a.id)
                        }
                    }
                }
            }
            // Also separate arrow color from its first blocker for visual clarity
            val exit = checkExit(a, ownerGrid, width, height)
            val blocker = exit.firstBlockerId
            if (blocker != null && blocker != a.id) {
                aNeighbors.add(blocker)
                adj.getValue(blocker).add(a.id)
            }
        }

        val assigned = HashMap<Int, Int>(arrows.size * 2)
        val uncolored = arrows.map { it.id }.toMutableSet()

        while (uncolored.isNotEmpty()) {
            // DSATUR: pick vertex with max distinct neighbor colors, tie-break by degree
            var pickId = -1
            var maxSat = -1
            var maxDeg = -1
            for (id in uncolored) {
                val nSet = adj.getValue(id)
                val usedColors = HashSet<Int>()
                for (n in nSet) {
                    assigned[n]?.let { usedColors.add(it) }
                }
                val sat = usedColors.size
                val deg = nSet.size
                if (sat > maxSat || (sat == maxSat && deg > maxDeg)) {
                    maxSat = sat
                    maxDeg = deg
                    pickId = id
                }
            }

            val neighborColors = HashSet<Int>()
            val colorCounts = IntArray(paletteSize)
            for (n in adj.getValue(pickId)) {
                assigned[n]?.let { c ->
                    neighborColors.add(c)
                }
            }
            for (c in assigned.values) {
                if (c in 0 until paletteSize) colorCounts[c]++
            }

            // Pick lowest-used available color not used by any neighbor; if all used, pick least-conflicting
            var chosenColor = -1
            var lowestGlobalUse = Int.MAX_VALUE
            for (c in 0 until paletteSize) {
                if (!neighborColors.contains(c) && colorCounts[c] < lowestGlobalUse) {
                    lowestGlobalUse = colorCounts[c]
                    chosenColor = c
                }
            }
            if (chosenColor == -1) {
                // Fallback: least frequent among neighbors
                val neighborFreq = IntArray(paletteSize)
                for (n in adj.getValue(pickId)) {
                    assigned[n]?.let { neighborFreq[it]++ }
                }
                chosenColor = (0 until paletteSize).minByOrNull { neighborFreq[it] } ?: 0
            }

            assigned[pickId] = chosenColor
            uncolored.remove(pickId)
        }

        return arrows.map { a -> a.withColor(assigned[a.id] ?: 0) }
    }
}
