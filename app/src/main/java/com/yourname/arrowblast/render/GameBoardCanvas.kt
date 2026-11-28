package com.yourname.arrowblast.render

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.BlockedArrowState
import com.yourname.arrowblast.game.model.BoardMetrics
import com.yourname.arrowblast.game.model.Cell
import com.yourname.arrowblast.game.model.Direction
import com.yourname.arrowblast.game.model.FlyingArrowState
import com.yourname.arrowblast.game.model.HintHighlightState
import com.yourname.arrowblast.game.model.LevelShape
import com.yourname.arrowblast.game.solver.ExitCheck
import com.yourname.arrowblast.game.solver.GreedySolver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private class SnakeDrawScratch {
    val xs = FloatArray(512)
    val ys = FloatArray(512)
    val modulatedXs = FloatArray(512)
    val modulatedYs = FloatArray(512)
    val wakeXs = FloatArray(128)
    val wakeYs = FloatArray(128)
    val bodyPath = Path()
    val glowPath = Path()
    val shadowPath = Path()
    val highlightPath = Path()
    val headLightPath = Path()
    val headDarkPath = Path()
    val headTriPath = Path()
}

private class BoardDrawScratch {
    val bodyPath = Path()
    val shadowPath = Path()
    val highlightPath = Path()
    val glowPath = Path()
    val headLightPath = Path()
    val headDarkPath = Path()
    val headTriPath = Path()
}

private data class GuidancePreview(
    val arrow: Arrow,
    val exitCheck: ExitCheck
)

@Composable
fun GameBoardCanvas(
    shape: LevelShape,
    arrows: List<Arrow>,
    flyingArrows: List<FlyingArrowState>,
    blockedArrows: List<BlockedArrowState>,
    hintHighlight: HintHighlightState?,
    theme: GameTheme,
    isColorfulMode: Boolean,
    is3DMode: Boolean,
    showGrid: Boolean,
    performanceMode: Boolean,
    resetCameraSignal: Int,
    onArrowTapped: (Arrow) -> Unit,
    onAutoEnablePerformanceMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentArrows by rememberUpdatedState(arrows)
    val currentOnTap by rememberUpdatedState(onArrowTapped)
    val currentOnPerf by rememberUpdatedState(onAutoEnablePerformanceMode)

    // Using State<Offset> read only inside the Canvas draw pass eliminates 60Hz recomposition of GameBoardCanvas
    val tiltState = rememberParallaxTiltState(enabled = is3DMode && !performanceMode)
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current

    var zoom by remember { mutableFloatStateOf(1f) }
    val panX = remember { Animatable(0f) }
    val panY = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPanX by remember { mutableFloatStateOf(0f) }
    var dragPanY by remember { mutableFloatStateOf(0f) }

    var nowNs by remember { mutableLongStateOf(System.nanoTime()) }
    var guidance by remember { mutableStateOf<GuidancePreview?>(null) }
    val snakeScratch = remember { SnakeDrawScratch() }
    val boardScratch = remember { BoardDrawScratch() }

    // Camera reset on new level or button press
    LaunchedEffect(shape.id, resetCameraSignal) {
        zoom = 1f
        isDragging = false
        dragPanX = 0f
        dragPanY = 0f
        panX.snapTo(0f)
        panY.snapTo(0f)
        guidance = null
    }

    // Animation ticker while effects are active or while monitoring 3D FPS
    val hasActiveAnims = flyingArrows.isNotEmpty() || blockedArrows.isNotEmpty() || hintHighlight != null || guidance != null
    LaunchedEffect(hasActiveAnims, is3DMode, performanceMode) {
        var slowFrames = 0
        var lastFrameNs = 0L
        while (hasActiveAnims || (is3DMode && !performanceMode)) {
            withFrameNanos { frameTime ->
                nowNs = frameTime
                if (lastFrameNs != 0L && is3DMode && !performanceMode) {
                    val dtMs = (frameTime - lastFrameNs) / 1_000_000L
                    if (dtMs > 34L) {
                        slowFrames++
                        if (slowFrames >= 20) {
                            currentOnPerf()
                            slowFrames = 0
                        }
                    } else {
                        slowFrames = 0
                    }
                }
                lastFrameNs = frameTime
            }
            if (!hasActiveAnims && !(is3DMode && !performanceMode)) break
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("game_board_canvas")
            .semantics {
                contentDescription = "Puzzle board with ${arrows.size} remaining arrows"
            }
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val metrics = remember(shape.width, shape.height, widthPx, heightPx) {
            val pad = min(widthPx, heightPx) * 0.045f
            val availW = (widthPx - pad * 2f).coerceAtLeast(1f)
            val availH = (heightPx - pad * 2f).coerceAtLeast(1f)
            val cellSize = min(availW / shape.width, availH / shape.height)
            val boardW = cellSize * shape.width
            val boardH = cellSize * shape.height
            BoardMetrics(
                cellSizePx = cellSize,
                offsetX = (widthPx - boardW) * 0.5f,
                offsetY = (heightPx - boardH) * 0.5f,
                boardWidthPx = boardW,
                boardHeightPx = boardH
            )
        }

        val currentMetrics by rememberUpdatedState(metrics)

        fun clampPan(tx: Float, ty: Float, targetZoom: Float): Offset {
            if (targetZoom <= 1.0f) return Offset.Zero
            val maxPanX = (widthPx * (targetZoom - 1f) * 0.5f) + metrics.boardWidthPx * 0.25f
            val maxPanY = (heightPx * (targetZoom - 1f) * 0.5f) + metrics.boardHeightPx * 0.25f
            return Offset(
                tx.coerceIn(-maxPanX, maxPanX),
                ty.coerceIn(-maxPanY, maxPanY)
            )
        }

        fun screenToWorld(sx: Float, sy: Float): Offset {
            val cx = widthPx * 0.5f
            val cy = heightPx * 0.5f
            val currentPanX = if (isDragging) dragPanX else panX.value
            val currentPanY = if (isDragging) dragPanY else panY.value
            val wx = (sx - cx - currentPanX) / zoom + cx
            val wy = (sy - cy - currentPanY) / zoom + cy
            return Offset(wx, wy)
        }

        var lastTapTimeMs by remember { mutableLongStateOf(0L) }
        var lastTapPos by remember { mutableStateOf(Offset.Zero) }

        val gestureModifier = Modifier.pointerInput(shape.id, widthPx, heightPx) {
            val touchSlop = viewConfig.touchSlop
            val longPressMs = viewConfig.longPressTimeoutMillis

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                scope.launch {
                    panX.stop()
                    panY.stop()
                }
                dragPanX = panX.value
                dragPanY = panY.value
                isDragging = false

                val downPos = down.position
                var movedBeyondSlop = false
                var isMultiTouch = false
                var longPressTriggered = false
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                val longPressJob: Job = scope.launch {
                    delay(longPressMs)
                    if (!movedBeyondSlop && !isMultiTouch) {
                        val world = screenToWorld(downPos.x, downPos.y)
                        val hit = HitDetector.findTappedArrow(
                            currentArrows,
                            currentMetrics,
                            world.x,
                            world.y,
                            zoom
                        )
                        if (hit != null) {
                            val owner = GreedySolver.buildOwnerGrid(
                                currentArrows,
                                shape.width,
                                shape.height
                            )
                            val exit = GreedySolver.checkExit(hit, owner, shape.width, shape.height)
                            guidance = GuidancePreview(hit, exit)
                            longPressTriggered = true
                        }
                    }
                }

                var lastChange: PointerInputChange = down
                do {
                    val event = awaitPointerEvent()
                    val activePointers = event.changes.count { it.pressed }
                    if (activePointers > 1) {
                        isMultiTouch = true
                        longPressJob.cancel()
                        guidance = null
                    }

                    val zoomChange = event.calculateZoom()
                    val panChange = event.calculatePan()

                    if (zoomChange != 1f || panChange != Offset.Zero) {
                        val totalDist = (event.changes.first().position - downPos).getDistance()
                        if (totalDist > touchSlop || isMultiTouch) {
                            movedBeyondSlop = true
                            longPressJob.cancel()
                            guidance = null
                        }

                        if (movedBeyondSlop) {
                            val oldZoom = zoom
                            val newZoom = (oldZoom * zoomChange).coerceIn(1f, 5f)
                            val cx = widthPx * 0.5f
                            val cy = heightPx * 0.5f

                            // Focal-point zoom preservation
                            val centroid = if (activePointers > 1) {
                                var sum = Offset.Zero
                                var cnt = 0
                                for (c in event.changes) {
                                    if (c.pressed) {
                                        sum += c.position
                                        cnt++
                                    }
                                }
                                if (cnt > 0) sum / cnt.toFloat() else Offset(cx, cy)
                            } else {
                                Offset(cx, cy)
                            }

                            val scaleRatio = newZoom / oldZoom
                            val basePanX = if (isDragging) dragPanX else panX.value
                            val basePanY = if (isDragging) dragPanY else panY.value
                            val nextPanX = (basePanX + (cx - centroid.x)) * scaleRatio - (cx - centroid.x) + panChange.x
                            val nextPanY = (basePanY + (cy - centroid.y)) * scaleRatio - (cy - centroid.y) + panChange.y

                            zoom = newZoom
                            val clamped = clampPan(nextPanX, nextPanY, newZoom)
                            dragPanX = clamped.x
                            dragPanY = clamped.y
                            isDragging = true
                        }
                    }

                    for (c in event.changes) {
                        if (c.positionChanged()) {
                            lastChange = c
                            velocityTracker.addPosition(c.uptimeMillis, c.position)
                        }
                        if (movedBeyondSlop) c.consume()
                    }
                } while (event.changes.any { it.pressed })

                longPressJob.cancel()
                if (longPressTriggered) {
                    guidance = null
                } else if (!movedBeyondSlop && !isMultiTouch) {
                    // Single tap or double-tap reset
                    val tapTime = System.currentTimeMillis()
                    val tapPos = lastChange.position
                    val isDoubleTap = (tapTime - lastTapTimeMs) < 280L &&
                        (tapPos - lastTapPos).getDistance() < touchSlop * 4f

                    val world = screenToWorld(tapPos.x, tapPos.y)
                    val hitArrow = HitDetector.findTappedArrow(
                        currentArrows,
                        currentMetrics,
                        world.x,
                        world.y,
                        zoom
                    )

                    if (hitArrow != null) {
                        currentOnTap(hitArrow)
                        lastTapTimeMs = 0L
                    } else if (isDoubleTap) {
                        if (zoom > 1.15f) {
                            zoom = 1f
                            scope.launch {
                                launch { panX.animateTo(0f) }
                                launch { panY.animateTo(0f) }
                            }
                        } else {
                            zoom = 2.4f
                            val cx = widthPx * 0.5f
                            val cy = heightPx * 0.5f
                            val targetPan = clampPan((cx - tapPos.x) * 1.4f, (cy - tapPos.y) * 1.4f, 2.4f)
                            scope.launch {
                                launch { panX.animateTo(targetPan.x) }
                                launch { panY.animateTo(targetPan.y) }
                            }
                        }
                        lastTapTimeMs = 0L
                    } else {
                        lastTapTimeMs = tapTime
                        lastTapPos = tapPos
                    }
                } else if (isDragging) {
                    val finalX = dragPanX
                    val finalY = dragPanY
                    isDragging = false
                    if (movedBeyondSlop && !isMultiTouch && zoom > 1.0f) {
                        val vel = velocityTracker.calculateVelocity()
                        if (abs(vel.x) > 150f || abs(vel.y) > 150f) {
                            val decay = exponentialDecay<Float>(frictionMultiplier = 2.6f)
                            val maxX = (widthPx * (zoom - 1f) * 0.5f) + metrics.boardWidthPx * 0.25f
                            val maxY = (heightPx * (zoom - 1f) * 0.5f) + metrics.boardHeightPx * 0.25f
                            scope.launch {
                                panX.updateBounds(lowerBound = -maxX, upperBound = maxX)
                                panY.updateBounds(lowerBound = -maxY, upperBound = maxY)
                                panX.snapTo(finalX)
                                panY.snapTo(finalY)
                                launch { panX.animateDecay(vel.x, decay) }
                                launch { panY.animateDecay(vel.y, decay) }
                            }
                        } else {
                            scope.launch {
                                panX.snapTo(finalX)
                                panY.snapTo(finalY)
                            }
                        }
                    } else {
                        scope.launch {
                            panX.snapTo(finalX)
                            panY.snapTo(finalY)
                        }
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureModifier)
        ) {
            val tilt = tiltState.value
            val pivot = Offset(size.width * 0.5f, size.height * 0.5f)
            val currentPanX = if (isDragging) dragPanX else panX.value
            val currentPanY = if (isDragging) dragPanY else panY.value
            withTransform({
                translate(left = currentPanX, top = currentPanY)
                scale(scaleX = zoom, scaleY = zoom, pivot = pivot)
            }) {
                drawBoardGridAndBackdrop(shape, metrics, theme, showGrid)

                val use3D = is3DMode && !performanceMode
                val blockedMap = blockedArrows.associateBy { it.arrow.id }

                // Draw active arrows with theme-accurate colors (classic espresso or colorful palette)
                for (arrow in arrows) {
                    val color = if (isColorfulMode) {
                        theme.arrowPalette[arrow.colorIndex % theme.arrowPalette.size]
                    } else {
                        theme.classicArrow
                    }

                    val blockedState = blockedMap[arrow.id]
                    val isHint = hintHighlight?.arrowId == arrow.id

                    var finalColor = color
                    var shakeOffset = Offset.Zero

                    if (blockedState != null) {
                        val elapsed = (nowNs - blockedState.startTimeNs).coerceAtLeast(0L)
                        val t = (elapsed.toFloat() / blockedState.durationNs.toFloat()).coerceIn(0f, 1f)
                        val shakeAmp = metrics.cellSizePx * 0.18f * (1f - t)
                        val shakeWave = sin(t * PI * 6.0).toFloat()
                        val dir = arrow.headDirection
                        shakeOffset = Offset(dir.dx * shakeWave * shakeAmp, dir.dy * shakeWave * shakeAmp)
                        val redMix = (1f - t).coerceIn(0f, 1f)
                        finalColor = lerp(color, GameTheme.ErrorRed, redMix * 0.85f)
                    }

                    if (isHint && hintHighlight != null) {
                        val elapsed = (nowNs - hintHighlight.startTimeNs).coerceAtLeast(0L)
                        val pulse = 0.5f + 0.5f * sin((elapsed / 1e9) * PI * 4.0).toFloat()
                        drawHintGlow(arrow, metrics, GameTheme.HintGold, pulse, boardScratch)
                    }

                    drawSnakeArrow(
                        arrow = arrow,
                        metrics = metrics,
                        baseColor = finalColor,
                        extraOffset = shakeOffset,
                        alpha = 1f,
                        use3D = use3D,
                        tilt = tilt,
                        scratch = boardScratch
                    )
                }

                // Draw flying arrows using distance-based serpentine snake path following
                for (fly in flyingArrows) {
                    val elapsed = (nowNs - fly.startTimeNs).coerceAtLeast(0L)
                    val t = (elapsed.toFloat() / fly.durationNs.toFloat()).coerceIn(0f, 1f)
                    val baseColor = if (isColorfulMode) {
                        theme.arrowPalette[fly.arrow.colorIndex % theme.arrowPalette.size]
                    } else {
                        theme.classicArrow
                    }
                    drawSlitheringSnakeArrow(
                        fly = fly,
                        t = t,
                        metrics = metrics,
                        baseColor = baseColor,
                        use3D = use3D,
                        tilt = tilt,
                        performanceMode = performanceMode,
                        scratch = snakeScratch
                    )
                }

                // Draw blocker impact rings on blocked cells
                for (b in blockedArrows) {
                    val cell = b.blockerCell ?: continue
                    val elapsed = (nowNs - b.startTimeNs).coerceAtLeast(0L)
                    val t = (elapsed.toFloat() / b.durationNs.toFloat()).coerceIn(0f, 1f)
                    val cx = metrics.cellCenterX(cell.x)
                    val cy = metrics.cellCenterY(cell.y)
                    val r = metrics.cellSizePx * (0.38f + 0.35f * t)
                    drawCircle(
                        color = GameTheme.ErrorRed.copy(alpha = (1f - t) * 0.9f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = (metrics.cellSizePx * 0.1f).coerceAtLeast(2f))
                    )
                }

                // Draw long-press Guidance dashed ray
                guidance?.let { preview ->
                    drawGuidanceRay(preview.arrow, preview.exitCheck, metrics, shape)
                }
            }
        }
    }
}

private fun DrawScope.drawBoardGridAndBackdrop(
    shape: LevelShape,
    metrics: BoardMetrics,
    theme: GameTheme,
    showGrid: Boolean
) {
    val cs = metrics.cellSizePx
    val corner = CornerRadius(cs * 0.22f, cs * 0.22f)
    val cellTint = theme.boardCellTint.copy(alpha = 0.65f)
    val dotColor = theme.gridDot.copy(alpha = 0.72f)
    val dotRadius = (cs * 0.085f).coerceIn(1.2f, 3.6f)

    for (y in 0 until shape.height) {
        for (x in 0 until shape.width) {
            if (!shape.isInside(x, y)) continue
            val left = metrics.offsetX + x * cs
            val top = metrics.offsetY + y * cs
            drawRoundRect(
                color = cellTint,
                topLeft = Offset(left + cs * 0.03f, top + cs * 0.03f),
                size = Size(cs * 0.94f, cs * 0.94f),
                cornerRadius = corner
            )
            if (showGrid) {
                drawCircle(
                    color = dotColor,
                    radius = dotRadius,
                    center = Offset(left + cs * 0.5f, top + cs * 0.5f)
                )
            }
        }
    }
}

private fun DrawScope.drawHintGlow(
    arrow: Arrow,
    metrics: BoardMetrics,
    glowColor: Color,
    pulse: Float,
    scratch: BoardDrawScratch
) {
    val path = buildArrowBodyPath(arrow, metrics, Offset.Zero, scratch.glowPath)
    val strokeW = metrics.cellSizePx * (0.58f + 0.18f * pulse)
    drawPath(
        path = path,
        color = glowColor.copy(alpha = 0.35f + 0.25f * pulse),
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    val hx = metrics.cellCenterX(arrow.head.x)
    val hy = metrics.cellCenterY(arrow.head.y)
    drawCircle(
        color = glowColor.copy(alpha = 0.45f * (1f - pulse * 0.4f)),
        radius = metrics.cellSizePx * (0.55f + 0.25f * pulse),
        center = Offset(hx, hy),
        style = Stroke(width = (metrics.cellSizePx * 0.09f).coerceAtLeast(2f))
    )
}

private fun DrawScope.drawSlitheringSnakeArrow(
    fly: FlyingArrowState,
    t: Float,
    metrics: BoardMetrics,
    baseColor: Color,
    use3D: Boolean,
    tilt: Offset,
    performanceMode: Boolean,
    scratch: SnakeDrawScratch
) {
    val traj = fly.trajectory
    val cs = metrics.cellSizePx
    val strokeWidth = (cs * 0.28f).coerceAtLeast(2.2f)

    // Responsive initial impulse + smooth acceleration off-board
    val eased = (0.22f * t + 0.78f * t * t).coerceIn(0f, 1f)
    val headArc = traj.bodyArcLength + eased * (traj.totalArcLength - traj.bodyArcLength)
    val tailArc = (headArc - traj.bodyArcLength).coerceAtLeast(0f)

    val count = traj.sampleSpineRange(tailArc, headArc, scratch.xs, scratch.ys)
    if (count < 2) return

    val headSample = traj.evaluateAtArc(headArc)
    val tailSample = traj.evaluateAtArc(tailArc)
    val alpha = (1f - ((t - 0.78f) / 0.22f).coerceIn(0f, 1f))
    if (alpha <= 0.01f) return

    // Apply subtle organic secondary slither undulation strictly to segments that have entered exit path
    val phaseBase = (fly.arrow.id * 1.17f) + t * (PI.toFloat() * 4.5f)
    val span = (headArc - tailArc).coerceAtLeast(1e-4f)
    val denom = (count - 1).coerceAtLeast(1)

    for (i in 0 until count) {
        val rawX = scratch.xs[i]
        val rawY = scratch.ys[i]
        val u = i.toFloat() / denom.toFloat()
        val approxArc = tailArc + u * span
        val pastExit = ((approxArc - traj.exitStartArc) / 1.4f).coerceIn(0f, 1f)

        if (i == 0 || i == count - 1 || pastExit <= 0.01f) {
            scratch.modulatedXs[i] = rawX
            scratch.modulatedYs[i] = rawY
        } else {
            val tx = scratch.xs[i + 1] - scratch.xs[i - 1]
            val ty = scratch.ys[i + 1] - scratch.ys[i - 1]
            val tLen = hypot(tx, ty).coerceAtLeast(1e-4f)
            val nx = -ty / tLen
            val ny = tx / tLen
            // Taper secondary wiggle smoothly toward head & tail so neck and tip stay crisp
            val endEnvelope = sin(u * PI).toFloat()
            val wobble = 0.032f * pastExit * endEnvelope * sin(phaseBase - u * 5.2f)
            scratch.modulatedXs[i] = rawX + nx * wobble
            scratch.modulatedYs[i] = rawY + ny * wobble
        }
    }

    // 1. Soft trailing glow wake behind the moving snake
    if (!performanceMode) {
        val wakeStartArc = (tailArc - 1.55f).coerceAtLeast(0f)
        val wakeEndArc = (tailArc + traj.bodyArcLength * 0.55f).coerceAtMost(headArc)
        val wakeCount = traj.sampleSpineRange(wakeStartArc, wakeEndArc, scratch.wakeXs, scratch.wakeYs)
        if (wakeCount >= 2) {
            val gp = scratch.glowPath
            gp.reset()
            gp.moveTo(
                metrics.offsetX + scratch.wakeXs[0] * cs,
                metrics.offsetY + scratch.wakeYs[0] * cs
            )
            for (i in 1 until wakeCount) {
                gp.lineTo(
                    metrics.offsetX + scratch.wakeXs[i] * cs,
                    metrics.offsetY + scratch.wakeYs[i] * cs
                )
            }
            drawPath(
                path = gp,
                color = lerp(baseColor, Color.White, 0.25f).copy(alpha = 0.24f * alpha * (1f - t * 0.35f)),
                style = Stroke(width = strokeWidth * 1.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    // Helper to fill a Path with grid-to-pixel coords + optional pixel shift, stopping 0.05f*cs behind head tip
    fun buildPixelSpine(target: Path, shiftX: Float, shiftY: Float) {
        target.reset()
        target.moveTo(
            metrics.offsetX + scratch.modulatedXs[0] * cs + shiftX,
            metrics.offsetY + scratch.modulatedYs[0] * cs + shiftY
        )
        for (i in 1 until count) {
            val px = metrics.offsetX + scratch.modulatedXs[i] * cs + shiftX
            val py = metrics.offsetY + scratch.modulatedYs[i] * cs + shiftY
            if (i == count - 1) {
                target.lineTo(
                    px - headSample.dirX * cs * 0.05f,
                    py - headSample.dirY * cs * 0.05f
                )
            } else {
                target.lineTo(px, py)
            }
        }
    }

    buildPixelSpine(scratch.bodyPath, 0f, 0f)

    // Slight organic squash/stretch thickness accent on sharp bends
    val turnBoost = 1f + headSample.curvature * 0.06f

    // 2. 3D drop shadow & dark tube underside
    if (use3D) {
        val shadowShiftX = (tilt.x * 2.5f + 1.8f) * (cs / 24f).coerceIn(0.6f, 1.8f)
        val shadowShiftY = (tilt.y * 2.5f + 2.4f) * (cs / 24f).coerceIn(0.6f, 1.8f)
        buildPixelSpine(scratch.shadowPath, shadowShiftX, shadowShiftY)
        drawPath(
            path = scratch.shadowPath,
            color = Color.Black.copy(alpha = 0.22f * alpha),
            style = Stroke(width = strokeWidth * 1.12f * turnBoost, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val darkTone = lerp(baseColor, Color.Black, 0.34f)
        drawPath(
            path = scratch.bodyPath,
            color = darkTone.copy(alpha = alpha),
            style = Stroke(width = strokeWidth * 1.15f * turnBoost, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 3. Main connected body spine
    drawPath(
        path = scratch.bodyPath,
        color = baseColor.copy(alpha = alpha),
        style = Stroke(width = strokeWidth * turnBoost, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 4. Glossy 3D highlight ridge along the slithering spine
    if (use3D) {
        val hlShiftX = -tilt.x * 1.1f - cs * 0.03f
        val hlShiftY = -tilt.y * 1.1f - cs * 0.035f
        buildPixelSpine(scratch.highlightPath, hlShiftX, hlShiftY)
        drawPath(
            path = scratch.highlightPath,
            color = lerp(baseColor, Color.White, 0.58f).copy(alpha = 0.72f * alpha),
            style = Stroke(width = strokeWidth * 0.32f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 5. Small fading sparkle particles trailing near the tail as it moves
    if (!performanceMode && alpha > 0.08f) {
        val tailPx = metrics.offsetX + tailSample.x * cs
        val tailPy = metrics.offsetY + tailSample.y * cs
        val backX = -tailSample.dirX
        val backY = -tailSample.dirY
        val sideX = -tailSample.dirY
        val sideY = tailSample.dirX
        val particleEnv = sin(t * PI).toFloat().coerceIn(0f, 1f) * alpha
        val particleColor = lerp(baseColor, Color.White, 0.55f)

        for (p in 0 until 6) {
            val seed = ((fly.arrow.id * 37 + p * 73) % 100) / 100f
            val localLife = ((t * 1.6f + seed) % 1f)
            val driftBack = (0.18f + localLife * 0.95f) * cs
            val driftSide = (seed - 0.5f) * (0.45f + localLife * 0.7f) * cs
            val px = tailPx + backX * driftBack + sideX * driftSide
            val py = tailPy + backY * driftBack + sideY * driftSide
            val radius = (cs * 0.075f * (1f - localLife)).coerceAtLeast(1.2f)
            val pAlpha = (1f - localLife) * particleEnv * 0.75f
            if (pAlpha > 0.03f) {
                drawCircle(
                    color = particleColor.copy(alpha = pAlpha),
                    radius = radius,
                    center = Offset(px, py)
                )
            }
        }
    }

    // 6. Rotated arrowhead aligned cleanly with instantaneous spline movement direction
    drawRotatedArrowHead(
        centerX = metrics.offsetX + headSample.x * cs,
        centerY = metrics.offsetY + headSample.y * cs,
        fwdX = headSample.dirX,
        fwdY = headSample.dirY,
        cs = cs,
        color = baseColor,
        alpha = alpha,
        use3D = use3D,
        lightPath = scratch.headLightPath,
        darkPath = scratch.headDarkPath,
        triPath = scratch.headTriPath
    )
}

private fun DrawScope.drawSnakeArrow(
    arrow: Arrow,
    metrics: BoardMetrics,
    baseColor: Color,
    extraOffset: Offset,
    alpha: Float,
    use3D: Boolean,
    tilt: Offset,
    scratch: BoardDrawScratch
) {
    val cs = metrics.cellSizePx
    val strokeWidth = (cs * 0.28f).coerceAtLeast(2.2f)
    val path = buildArrowBodyPath(arrow, metrics, extraOffset, scratch.bodyPath)

    if (use3D) {
        val shadowShift = Offset(
            (tilt.x * 2.5f + 1.8f) * (cs / 24f).coerceIn(0.6f, 1.8f),
            (tilt.y * 2.5f + 2.4f) * (cs / 24f).coerceIn(0.6f, 1.8f)
        )
        // Drop shadow
        val shadowPath = buildArrowBodyPath(arrow, metrics, extraOffset + shadowShift, scratch.shadowPath)
        drawPath(
            path = shadowPath,
            color = Color.Black.copy(alpha = 0.22f * alpha),
            style = Stroke(width = strokeWidth * 1.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Dark tube underside
        val darkTone = lerp(baseColor, Color.Black, 0.34f)
        drawPath(
            path = path,
            color = darkTone.copy(alpha = alpha),
            style = Stroke(width = strokeWidth * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // Core body stroke
    if (arrow.cells.size >= 2) {
        drawPath(
            path = path,
            color = baseColor.copy(alpha = alpha),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    } else {
        // 1-cell arrow short stem
        val cx = metrics.cellCenterX(arrow.head.x) + extraOffset.x
        val cy = metrics.cellCenterY(arrow.head.y) + extraOffset.y
        val dir = arrow.headDirection
        drawLine(
            color = baseColor.copy(alpha = alpha),
            start = Offset(cx - dir.dx * cs * 0.18f, cy - dir.dy * cs * 0.18f),
            end = Offset(cx + dir.dx * cs * 0.08f, cy + dir.dy * cs * 0.08f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }

    if (use3D && arrow.cells.size >= 2) {
        // Glossy specular ridge shifted gently with tilt
        val highlightShift = Offset(-tilt.x * 1.1f - cs * 0.03f, -tilt.y * 1.1f - cs * 0.035f)
        val highlightPath = buildArrowBodyPath(arrow, metrics, extraOffset + highlightShift, scratch.highlightPath)
        drawPath(
            path = highlightPath,
            color = lerp(baseColor, Color.White, 0.58f).copy(alpha = 0.72f * alpha),
            style = Stroke(width = strokeWidth * 0.32f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // Arrowhead at head cell (reusing scratch paths to avoid allocations)
    drawArrowHead(
        head = arrow.head,
        dir = arrow.headDirection,
        metrics = metrics,
        color = baseColor,
        extraOffset = extraOffset,
        alpha = alpha,
        use3D = use3D,
        lightPath = scratch.headLightPath,
        darkPath = scratch.headDarkPath,
        triPath = scratch.headTriPath
    )
}

private fun buildArrowBodyPath(
    arrow: Arrow,
    metrics: BoardMetrics,
    offset: Offset,
    target: Path
): Path {
    target.reset()
    val cells = arrow.cells
    if (cells.isEmpty()) return target
    val first = cells[0]
    target.moveTo(metrics.cellCenterX(first.x) + offset.x, metrics.cellCenterY(first.y) + offset.y)
    val dir = arrow.headDirection
    val headCutoffX = dir.dx * metrics.cellSizePx * 0.05f
    val headCutoffY = dir.dy * metrics.cellSizePx * 0.05f
    for (i in 1 until cells.size) {
        val c = cells[i]
        // Stop slightly short at final head point so triangle head tip sits cleanly inside head cell
        if (i == cells.lastIndex) {
            val hx = metrics.cellCenterX(c.x) + offset.x - headCutoffX
            val hy = metrics.cellCenterY(c.y) + offset.y - headCutoffY
            target.lineTo(hx, hy)
        } else {
            target.lineTo(metrics.cellCenterX(c.x) + offset.x, metrics.cellCenterY(c.y) + offset.y)
        }
    }
    return target
}

private fun DrawScope.drawArrowHead(
    head: Cell,
    dir: Direction,
    metrics: BoardMetrics,
    color: Color,
    extraOffset: Offset,
    alpha: Float,
    use3D: Boolean,
    lightPath: Path,
    darkPath: Path,
    triPath: Path
) {
    drawRotatedArrowHead(
        centerX = metrics.cellCenterX(head.x) + extraOffset.x,
        centerY = metrics.cellCenterY(head.y) + extraOffset.y,
        fwdX = dir.dx.toFloat(),
        fwdY = dir.dy.toFloat(),
        cs = metrics.cellSizePx,
        color = color,
        alpha = alpha,
        use3D = use3D,
        lightPath = lightPath,
        darkPath = darkPath,
        triPath = triPath
    )
}

private fun DrawScope.drawRotatedArrowHead(
    centerX: Float,
    centerY: Float,
    fwdX: Float,
    fwdY: Float,
    cs: Float,
    color: Color,
    alpha: Float,
    use3D: Boolean,
    lightPath: Path,
    darkPath: Path,
    triPath: Path
) {
    val perpX = -fwdY
    val perpY = fwdX

    val tipLen = cs * 0.35f
    val backLen = cs * 0.14f
    val halfWidth = cs * 0.27f

    val tipX = centerX + fwdX * tipLen
    val tipY = centerY + fwdY * tipLen
    val leftX = centerX - fwdX * backLen + perpX * halfWidth
    val leftY = centerY - fwdY * backLen + perpY * halfWidth
    val rightX = centerX - fwdX * backLen - perpX * halfWidth
    val rightY = centerY - fwdY * backLen - perpY * halfWidth
    val baseMidX = centerX - fwdX * backLen * 0.7f
    val baseMidY = centerY - fwdY * backLen * 0.7f

    if (use3D) {
        lightPath.reset()
        lightPath.moveTo(tipX, tipY)
        lightPath.lineTo(leftX, leftY)
        lightPath.lineTo(baseMidX, baseMidY)
        lightPath.close()

        darkPath.reset()
        darkPath.moveTo(tipX, tipY)
        darkPath.lineTo(baseMidX, baseMidY)
        darkPath.lineTo(rightX, rightY)
        darkPath.close()

        drawPath(lightPath, color = lerp(color, Color.White, 0.25f).copy(alpha = alpha))
        drawPath(darkPath, color = lerp(color, Color.Black, 0.22f).copy(alpha = alpha))
    } else {
        triPath.reset()
        triPath.moveTo(tipX, tipY)
        triPath.lineTo(leftX, leftY)
        triPath.lineTo(rightX, rightY)
        triPath.close()
        drawPath(triPath, color = color.copy(alpha = alpha))
    }
}

private fun DrawScope.drawGuidanceRay(
    arrow: Arrow,
    exitCheck: ExitCheck,
    metrics: BoardMetrics,
    shape: LevelShape
) {
    val cs = metrics.cellSizePx
    val dir = arrow.headDirection
    val start = Offset(
        metrics.cellCenterX(arrow.head.x) + dir.dx * cs * 0.3f,
        metrics.cellCenterY(arrow.head.y) + dir.dy * cs * 0.3f
    )
    val end: Offset
    val rayColor: Color
    if (exitCheck.isFree) {
        rayColor = Color(0xFF2E7D32)
        val edgeSteps = when (dir) {
            Direction.UP -> arrow.head.y + 1
            Direction.DOWN -> shape.height - arrow.head.y
            Direction.LEFT -> arrow.head.x + 1
            Direction.RIGHT -> shape.width - arrow.head.x
        }
        end = Offset(
            metrics.cellCenterX(arrow.head.x) + dir.dx * cs * edgeSteps,
            metrics.cellCenterY(arrow.head.y) + dir.dy * cs * edgeSteps
        )
    } else {
        rayColor = GameTheme.ErrorRed
        val blocker = exitCheck.blockerCell ?: arrow.head
        end = Offset(metrics.cellCenterX(blocker.x), metrics.cellCenterY(blocker.y))
    }

    drawLine(
        color = rayColor.copy(alpha = 0.85f),
        start = start,
        end = end,
        strokeWidth = (cs * 0.11f).coerceAtLeast(2.5f),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(cs * 0.26f, cs * 0.18f), 0f)
    )

    if (!exitCheck.isFree) {
        val r = cs * 0.26f
        drawLine(
            color = GameTheme.ErrorRed,
            start = Offset(end.x - r, end.y - r),
            end = Offset(end.x + r, end.y + r),
            strokeWidth = (cs * 0.12f).coerceAtLeast(2.5f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = GameTheme.ErrorRed,
            start = Offset(end.x + r, end.y - r),
            end = Offset(end.x - r, end.y + r),
            strokeWidth = (cs * 0.12f).coerceAtLeast(2.5f),
            cap = StrokeCap.Round
        )
    }
}
