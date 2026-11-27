package com.yourname.arrowblast.game.generator

import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.Cell
import com.yourname.arrowblast.game.model.DifficultyProfile
import com.yourname.arrowblast.game.model.Direction
import com.yourname.arrowblast.game.model.LevelShape
import com.yourname.arrowblast.game.model.PuzzleLevel
import com.yourname.arrowblast.game.model.computeDifficultyTarget
import com.yourname.arrowblast.game.shapes.ShapeLibrary
import com.yourname.arrowblast.game.solver.GreedySolver
import com.yourname.arrowblast.game.solver.SolveResult
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object LevelGenerator {

    const val GENERATOR_VERSION = 1

    fun levelSeed(levelNumber: Int): Long {
        var x = levelNumber.toLong() + 0x9E3779B97F4A7C15uL.toLong()
        x = (x xor (x ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        x = (x xor (x ushr 27)) * 0x94D049BB133111EBuL.toLong()
        return x xor (x ushr 31)
    }

    fun generate(levelNumber: Int, previousBaseShapeId: String? = null): PuzzleLevel {
        val profile = computeDifficultyTarget(levelNumber)
        val baseIdPrev = previousBaseShapeId ?: if (levelNumber > 1) {
            val prevProfile = computeDifficultyTarget(levelNumber - 1)
            val prevShape = ShapeLibrary.shapeForLevel(levelNumber - 1, prevProfile.gridLongSide, prevProfile.isBoss)
            ShapeLibrary.baseIdOf(prevShape.id)
        } else null

        val shape = ShapeLibrary.shapeForLevel(
            levelNumber = levelNumber,
            targetLongSide = profile.gridLongSide,
            isBoss = profile.isBoss,
            previousBaseId = baseIdPrev
        )

        val seed = levelSeed(levelNumber)
        val bestPuzzle = generateFromShape(levelNumber, seed, shape, profile)
        val coloredArrows = GreedySolver.assignDistinctColors(
            bestPuzzle.arrows,
            shape.width,
            shape.height,
            paletteSize = 6
        )
        return bestPuzzle.copy(arrows = coloredArrows)
    }

    private fun generateFromShape(
        levelNumber: Int,
        seed: Long,
        shape: LevelShape,
        profile: DifficultyProfile
    ): PuzzleLevel {
        var bestPuzzle: PuzzleLevel? = null
        var bestScore = Double.NEGATIVE_INFINITY

        val attempts = when {
            shape.activeCellCount > 700 -> 5
            levelNumber >= 31 -> 10
            else -> 8
        }
        for (attempt in 0 until attempts) {
            val rng = Random(seed + attempt * 1_000_003L)
            val arrows = constructReverseTiling(shape, profile, rng, attempt)
            if (arrows.isEmpty()) continue
            val solve = GreedySolver.solve(arrows, shape.width, shape.height)
            if (!solve.solvable) continue

            val oneCells = arrows.count { it.length == 1 }
            val onePct = if (arrows.isEmpty()) 0.0 else (oneCells * 100.0) / arrows.size
            val score = scoreCandidate(solve, onePct, arrows.size, profile)

            val candidate = PuzzleLevel(
                levelNumber = levelNumber,
                seed = seed,
                shape = shape,
                arrows = arrows,
                solutionOrder = solve.solutionOrder,
                isBoss = profile.isBoss,
                initialFreeCount = solve.initialFreeCount,
                averageFreeCount = solve.averageFreeCount,
                maxDependencyDepth = solve.maxDependencyDepth,
                generatorVersion = GENERATOR_VERSION
            )

            if (score > bestScore) {
                bestScore = score
                bestPuzzle = candidate
            }

            // Early accept if candidate strictly hits all target constraints cleanly
            if (onePct <= 1.0 &&
                solve.initialFreeCount in profile.targetInitialFreeMin..profile.targetInitialFreeMax &&
                solve.averageFreeCount <= profile.targetMaxAverageFree &&
                solve.maxDependencyDepth >= profile.targetMinDepth
            ) {
                break
            }
        }

        if (bestPuzzle != null) return bestPuzzle

        // Guaranteed deterministic fallback using pure peelable spiral/layered generation
        val fallbackArrows = buildGuaranteedFallback(shape, profile, Random(seed xor 0x517CC1B727220A95L))
        val fallbackSolve = GreedySolver.solve(fallbackArrows, shape.width, shape.height)
        return PuzzleLevel(
            levelNumber = levelNumber,
            seed = seed,
            shape = shape,
            arrows = fallbackArrows,
            solutionOrder = fallbackSolve.solutionOrder,
            isBoss = profile.isBoss,
            initialFreeCount = fallbackSolve.initialFreeCount,
            averageFreeCount = fallbackSolve.averageFreeCount,
            maxDependencyDepth = fallbackSolve.maxDependencyDepth,
            generatorVersion = GENERATOR_VERSION
        )
    }

    private fun scoreCandidate(
        solve: SolveResult,
        onePct: Double,
        arrowCount: Int,
        profile: DifficultyProfile
    ): Double {
        var score = 0.0
        // Strongly reward <= 1% 1-cell arrows
        score -= max(0.0, onePct - 1.0) * 120.0
        if (onePct == 0.0) score += 20.0

        // Reward initialFreeCount in [1..3]
        if (solve.initialFreeCount in profile.targetInitialFreeMin..profile.targetInitialFreeMax) {
            score += 80.0
        } else {
            val dist = if (solve.initialFreeCount < profile.targetInitialFreeMin) {
                profile.targetInitialFreeMin - solve.initialFreeCount
            } else {
                solve.initialFreeCount - profile.targetInitialFreeMax
            }
            score -= dist * 25.0
        }

        // Reward tight averageFreeCount
        if (solve.averageFreeCount <= profile.targetMaxAverageFree) {
            score += 70.0 + (profile.targetMaxAverageFree - solve.averageFreeCount) * 20.0
        } else {
            score -= (solve.averageFreeCount - profile.targetMaxAverageFree) * 40.0
        }

        // Reward deep dependency chains
        score += min(45, solve.maxDependencyDepth) * 3.0
        score += min(250, arrowCount) * 0.25
        return score
    }

    /**
     * Reverse-construction generator:
     * Places arrows in reverse tap order (LAST-tapped interior arrows placed first,
     * FIRST-tapped outer arrows placed last).
     * At every step, a candidate arrow is placed only if:
     *  - Its exit ray from `head` in `headDirection` passes over ZERO already-placed cells,
     *  - Its body does not intersect its own exit ray,
     *  - Growing its tail prefers Warnsdorff low-degree neighbors inside the unfilled region
     *    and stays close to the already-placed core so unfilled stays on the exterior.
     */
    private fun constructReverseTiling(
        shape: LevelShape,
        profile: DifficultyProfile,
        rng: Random,
        attempt: Int
    ): List<Arrow> {
        val w = shape.width
        val h = shape.height
        val total = w * h

        val inMask = shape.mask
        val placed = BooleanArray(total)
        val activeIndices = ArrayList<Int>(shape.activeCellCount)
        for (i in 0 until total) if (inMask[i]) activeIndices.add(i)

        // Precompute interior depth (BFS distance from exterior air)
        val airDist = computeAirDistance(inMask, w, h)

        val arrows = ArrayList<Arrow>()
        var nextId = 1
        var remainingCount = activeIndices.size

        // Strategy: in reverse construction, placed grows from deep interior outward.
        // We compute neighbors dynamically.
        val dirs = Direction.entries.toTypedArray()

        fun isValidUnfilled(x: Int, y: Int): Boolean {
            if (x !in 0 until w || y !in 0 until h) return false
            val idx = y * w + x
            return inMask[idx] && !placed[idx]
        }

        fun rayClearsPlaced(hx: Int, hy: Int, dir: Direction): Pair<Boolean, Int> {
            var rx = hx + dir.dx
            var ry = hy + dir.dy
            var crossedUnfilled = 0
            while (rx in 0 until w && ry in 0 until h) {
                val rIdx = ry * w + rx
                if (placed[rIdx]) return false to crossedUnfilled
                if (inMask[rIdx]) crossedUnfilled++
                rx += dir.dx
                ry += dir.dy
            }
            return true to crossedUnfilled
        }

        fun rayCellsSet(hx: Int, hy: Int, dir: Direction): HashSet<Int> {
            val set = HashSet<Int>()
            var rx = hx + dir.dx
            var ry = hy + dir.dy
            while (rx in 0 until w && ry in 0 until h) {
                set.add(ry * w + rx)
                rx += dir.dx
                ry += dir.dy
            }
            return set
        }

        fun unfilledNeighborsCount(idx: Int): Int {
            val x = idx % w
            val y = idx / w
            var c = 0
            if (isValidUnfilled(x - 1, y)) c++
            if (isValidUnfilled(x + 1, y)) c++
            if (isValidUnfilled(x, y - 1)) c++
            if (isValidUnfilled(x, y + 1)) c++
            return c
        }

        // Track remaining unfilled cells and group by airDist for fast deepest-first selection
        val unfilledSet = LinkedHashSet<Int>(activeIndices)
        val maxAirDist = activeIndices.maxOfOrNull { airDist[it] } ?: 1
        val depthBuckets = Array(maxAirDist + 1) { ArrayList<Int>() }
        for (idx in activeIndices) {
            depthBuckets[airDist[idx].coerceIn(0, maxAirDist)].add(idx)
        }
        var currentMaxBucket = maxAirDist

        while (unfilledSet.isNotEmpty()) {
            while (currentMaxBucket > 0) {
                val b = depthBuckets[currentMaxBucket]
                if (b.any { !placed[it] }) break
                currentMaxBucket--
            }

            var bestHead = -1
            var bestDir = Direction.RIGHT
            var bestHeadScore = Double.NEGATIVE_INFINITY

            // Gather up to 72 unfilled candidates:
            // 1) All unfilled cells touching placed cells (most likely to lose escape rays)
            // 2) Deepest unfilled cells from top depth buckets
            val candidateSet = LinkedHashSet<Int>(72)
            for (idx in unfilledSet) {
                val x = idx % w
                val y = idx / w
                val touchesPlaced =
                    (x > 0 && placed[idx - 1]) ||
                        (x + 1 < w && placed[idx + 1]) ||
                        (y > 0 && placed[idx - w]) ||
                        (y + 1 < h && placed[idx + w])
                if (touchesPlaced) {
                    candidateSet.add(idx)
                    if (candidateSet.size >= 40) break
                }
            }
            var dScan = currentMaxBucket
            while (dScan >= 0 && candidateSet.size < 72) {
                val bucket = depthBuckets[dScan]
                for (i in bucket.indices) {
                    val idx = bucket[i]
                    if (!placed[idx]) {
                        candidateSet.add(idx)
                        if (candidateSet.size >= 72) break
                    }
                }
                dScan--
            }

            val cxCenter = w * 0.5
            val cyCenter = h * 0.5

            for (idx in candidateSet) {
                val hx = idx % w
                val hy = idx / w
                val deg = unfilledNeighborsCount(idx)

                // Count total clear rays from this cell so we rescue cells with 1 or 2 remaining exits!
                var clearDirCount = 0
                for (d in dirs) {
                    if (rayClearsPlaced(hx, hy, d).first) clearDirCount++
                }
                if (clearDirCount == 0) continue

                val urgencyBonus = when (clearDirCount) {
                    1 -> 1200.0
                    2 -> 240.0
                    3 -> 40.0
                    else -> 0.0
                }

                for (dir in dirs) {
                    val nx = hx - dir.dx
                    val ny = hy - dir.dy
                    val hasNeck = isValidUnfilled(nx, ny)
                    if (!hasNeck && deg > 0 && clearDirCount > 1) continue

                    val (clear, crossedUnfilled) = rayClearsPlaced(hx, hy, dir)
                    if (!clear) continue

                    val distFromCenter = abs(hx - cxCenter) + abs(hy - cyCenter)
                    val interiorBonus = airDist[idx] * 12.0 - distFromCenter * 0.45
                    val chainBonus = if (crossedUnfilled == 0) -3.0 else min(10, crossedUnfilled) * 1.6
                    val noise = rng.nextDouble() * 1.8

                    val score = urgencyBonus + interiorBonus + chainBonus + noise
                    if (score > bestHeadScore) {
                        bestHeadScore = score
                        bestHead = idx
                        bestDir = dir
                    }
                }
            }

            if (bestHead == -1) {
                for (idx in unfilledSet) {
                    val hx = idx % w
                    val hy = idx / w
                    for (dir in dirs) {
                        val (clear, _) = rayClearsPlaced(hx, hy, dir)
                        if (clear) {
                            bestHead = idx
                            bestDir = dir
                            break
                        }
                    }
                    if (bestHead != -1) break
                }
            }

            if (bestHead == -1) {
                // Break cleanly and let caller handle / merge or fallback
                return emptyList()
            }

            val hx = bestHead % w
            val hy = bestHead / w
            val headDepth = airDist[bestHead]
            val rayBlocked = rayCellsSet(hx, hy, bestDir)

            // Grow snake backward from head: [..., neck, head]
            val targetLen = if (remainingCount <= profile.minLen) {
                remainingCount
            } else {
                val span = max(1, profile.maxLen - profile.minLen + 1)
                (profile.minLen + rng.nextInt(span)).coerceAtMost(remainingCount)
            }

            val revCells = ArrayList<Cell>(targetLen)
            val usedInSnake = HashSet<Int>(targetLen * 2)
            revCells.add(Cell(hx, hy))
            usedInSnake.add(bestHead)

            // First step backward MUST align with bestDir.opposite() if available so headDirection == bestDir!
            val neckX = hx - bestDir.dx
            val neckY = hy - bestDir.dy
            val neckIdx = neckY * w + neckX
            if (targetLen >= 2 && isValidUnfilled(neckX, neckY) && !rayBlocked.contains(neckIdx)) {
                revCells.add(Cell(neckX, neckY))
                usedInSnake.add(neckIdx)

                var curX = neckX
                var curY = neckY
                var prevDir = bestDir.opposite()

                while (revCells.size < targetLen) {
                    var chosenNext = -1
                    var chosenNextScore = Double.NEGATIVE_INFINITY
                    var chosenMoveDir = prevDir

                    for (d in dirs) {
                        val tx = curX + d.dx
                        val ty = curY + d.dy
                        if (!isValidUnfilled(tx, ty)) continue
                        val tIdx = ty * w + tx
                        if (usedInSnake.contains(tIdx) || rayBlocked.contains(tIdx)) continue

                        // Keep concentric core intact: avoid streaking out to shallow border while interior remains
                        val cellDepth = airDist[tIdx]
                        if (headDepth >= 4 && cellDepth < headDepth - 2) continue

                        var freeDeg = 0
                        var touchedPlaced = 0
                        for (nd in dirs) {
                            val ax = tx + nd.dx
                            val ay = ty + nd.dy
                            if (ax in 0 until w && ay in 0 until h) {
                                val aIdx = ay * w + ax
                                if (placed[aIdx]) touchedPlaced++
                                else if (inMask[aIdx] && !usedInSnake.contains(aIdx)) freeDeg++
                            }
                        }

                        val bendBonus = if (d != prevDir) 1.4 else 0.8
                        val warnsdorff = -freeDeg * 2.2
                        val coreBonus = touchedPlaced * 1.1 + cellDepth * 1.5
                        val isolatePenalty = if (freeDeg == 0 && revCells.size + 1 < remainingCount) -4.0 else 0.0
                        val s = bendBonus + warnsdorff + coreBonus + isolatePenalty + rng.nextDouble() * 1.2

                        if (s > chosenNextScore) {
                            chosenNextScore = s
                            chosenNext = tIdx
                            chosenMoveDir = d
                        }
                    }

                    if (chosenNext == -1) break
                    curX = chosenNext % w
                    curY = chosenNext / w
                    revCells.add(Cell(curX, curY))
                    usedInSnake.add(chosenNext)
                    prevDir = chosenMoveDir
                }
            }

            // Convert reverse list [head, neck, ..., tail] to [tail, ..., neck, head]
            val snakeCells = revCells.asReversed()
            for (c in snakeCells) {
                val cIdx = c.y * w + c.x
                placed[cIdx] = true
                unfilledSet.remove(cIdx)
            }
            remainingCount = unfilledSet.size

            arrows.add(
                Arrow(
                    id = nextId++,
                    cells = snakeCells,
                    explicitDirection = if (snakeCells.size == 1) bestDir else null
                )
            )
        }

        // Absorb excessive 1-cell arrows if > 1% while preserving 100% solvability
        return reduceOneCellArrows(arrows, w, h)
    }

    /**
     * Merges any isolated 1-cell arrows into adjacent arrows (extending tail or head)
     * only when doing so keeps the arrow simple, valid, and keeps the full board 100% solvable.
     */
    private fun reduceOneCellArrows(arrows: List<Arrow>, w: Int, h: Int): List<Arrow> {
        val current = arrows.toMutableList()
        val maxAllowedOneCells = max(1, (current.size * 0.01).toInt())
        if (current.count { it.length == 1 } <= maxAllowedOneCells) return current

        val singleIds = current.filter { it.length == 1 }.map { it.id }
        for (singleId in singleIds) {
            if (current.count { it.length == 1 } <= maxAllowedOneCells) break
            val single = current.find { it.id == singleId } ?: continue
            if (single.length != 1) continue
            val sc = single.head

            // Try prepending `sc` to an adjacent arrow's tail (safe because tail extension doesn't change headDirection!)
            var merged = false
            for (i in current.indices) {
                val other = current[i]
                if (other.id == singleId) continue
                val dist = abs(other.tail.x - sc.x) + abs(other.tail.y - sc.y)
                if (dist == 1) {
                    val extended = other.copy(cells = listOf(sc) + other.cells, explicitDirection = null)
                    // Ensure `sc` is not on `extended`'s exit ray (check via fast solve)
                    val backup = current.toList()
                    current[i] = extended
                    current.removeAll { it.id == singleId }
                    if (GreedySolver.solve(current, w, h).solvable) {
                        merged = true
                        break
                    } else {
                        current.clear()
                        current.addAll(backup)
                    }
                }
            }
            if (merged) continue

            // Or try appending `sc` to an adjacent arrow's head if new head direction has a clear solve
            for (i in current.indices) {
                val other = current[i]
                if (other.id == singleId) continue
                val dist = abs(other.head.x - sc.x) + abs(other.head.y - sc.y)
                if (dist == 1) {
                    val extended = other.copy(cells = other.cells + sc, explicitDirection = null)
                    val backup = current.toList()
                    current[i] = extended
                    current.removeAll { it.id == singleId }
                    if (GreedySolver.solve(current, w, h).solvable) {
                        break
                    } else {
                        current.clear()
                        current.addAll(backup)
                    }
                }
            }
        }

        // Re-index cleanly 1..N
        return current.mapIndexed { idx, a -> a.copy(id = idx + 1) }
    }

    /**
     * Guaranteed-solvable deterministic fallback:
     * Splits the silhouette across the vertical midpoint into left-pointing (x < midX)
     * and right-pointing (x >= midX) horizontal runs placed from center outward.
     * In reverse construction, inner runs are placed first while outer cells are still
     * unfilled, so every arrow's outward exit ray is mathematically guaranteed clear.
     */
    private fun buildGuaranteedFallback(
        shape: LevelShape,
        profile: DifficultyProfile,
        rng: Random
    ): List<Arrow> {
        val w = shape.width
        val h = shape.height
        val mask = shape.mask
        val midX = w / 2
        val arrows = ArrayList<Arrow>()
        var nextId = 1

        for (y in 0 until h) {
            // Left half: cells [0 until midX], placed inner -> outer, pointing LEFT
            run {
                var x = midX - 1
                while (x >= 0) {
                    if (!mask[y * w + x]) {
                        x--
                        continue
                    }
                    // Gather contiguous active cells moving outward (leftward) up to targetLen
                    val targetLen = rng.nextInt(profile.minLen, profile.maxLen + 1)
                    val runCells = ArrayList<Cell>()
                    var cx = x
                    while (cx >= 0 && mask[y * w + cx] && runCells.size < targetLen) {
                        runCells.add(Cell(cx, y))
                        cx--
                    }
                    // runCells[0] is rightmost (tail), runCells.last() is leftmost (head pointing LEFT)
                    arrows.add(
                        Arrow(
                            id = nextId++,
                            cells = runCells,
                            explicitDirection = if (runCells.size == 1) Direction.LEFT else null
                        )
                    )
                    x = cx
                }
            }

            // Right half: cells [midX until w], placed inner -> outer, pointing RIGHT
            run {
                var x = midX
                while (x < w) {
                    if (!mask[y * w + x]) {
                        x++
                        continue
                    }
                    val targetLen = rng.nextInt(profile.minLen, profile.maxLen + 1)
                    val runCells = ArrayList<Cell>()
                    var cx = x
                    while (cx < w && mask[y * w + cx] && runCells.size < targetLen) {
                        runCells.add(Cell(cx, y))
                        cx++
                    }
                    // runCells[0] is leftmost (tail), runCells.last() is rightmost (head pointing RIGHT)
                    arrows.add(
                        Arrow(
                            id = nextId++,
                            cells = runCells,
                            explicitDirection = if (runCells.size == 1) Direction.RIGHT else null
                        )
                    )
                    x = cx
                }
            }
        }
        return arrows
    }

    private fun computeAirDistance(mask: BooleanArray, w: Int, h: Int): IntArray {
        val dist = IntArray(w * h) { Int.MAX_VALUE }
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        // Loop 1: enqueue all exterior air cells (dist = 0) before any border cells (dist = 1)
        for (idx in 0 until w * h) {
            if (!mask[idx]) {
                dist[idx] = 0
                queue[tail++] = idx
            }
        }
        // Loop 2: enqueue active border cells (dist = 1)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (mask[idx] && (x == 0 || y == 0 || x == w - 1 || y == h - 1)) {
                    dist[idx] = 1
                    queue[tail++] = idx
                }
            }
        }

        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % w
            val cy = cur / w
            val nextD = dist[cur] + 1
            if (cx > 0) {
                val ni = cur - 1
                if (dist[ni] > nextD) { dist[ni] = nextD; queue[tail++] = ni }
            }
            if (cx + 1 < w) {
                val ni = cur + 1
                if (dist[ni] > nextD) { dist[ni] = nextD; queue[tail++] = ni }
            }
            if (cy > 0) {
                val ni = cur - w
                if (dist[ni] > nextD) { dist[ni] = nextD; queue[tail++] = ni }
            }
            if (cy + 1 < h) {
                val ni = cur + w
                if (dist[ni] > nextD) { dist[ni] = nextD; queue[tail++] = ni }
            }
        }
        return dist
    }
}
