package cz.tenerife.guide.feature.lines.components

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.lines.BusCorridor
import cz.tenerife.guide.feature.lines.MinorMapStop
import cz.tenerife.guide.feature.lines.NetworkEdge
import cz.tenerife.guide.feature.lines.NetworkNode
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

/**
 * Interactive pinch-zoomable and pannable Tenerife bus-only schematic diagram.
 * Main overview displays only `(T)` transfer hubs and essential destination hubs/stops;
 * all minor intermediate stops are reserved for route/journey inspection diagrams.
 */
@Composable
fun IslandTransitDiagram(
    corridors: List<BusCorridor>,
    nodes: List<NetworkNode>,
    edges: List<NetworkEdge>,
    selectedCorridorId: String?,
    selectedNodeId: String,
    onSelectNode: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusedMinorStop: MinorMapStop? = null,
    focusTarget: Pair<Float, Float>? = null,
    stationWeatherMap: Map<String, StationWeatherInfo> = emptyMap(),
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val density = LocalDensity.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val nodeById = remember(nodes) { nodes.associateBy { it.id } }
    val corridorColorById = remember(corridors) {
        corridors.associate { it.id to Color(it.colorHex) }
    }
    val activeNodeIds = remember(edges, selectedCorridorId) {
        if (selectedCorridorId == null) {
            nodes.map { it.id }.toSet()
        } else {
            edges
                .filter { it.corridorId == selectedCorridorId }
                .flatMap { listOf(it.fromId, it.toId) }
                .toSet()
        }
    }

    LaunchedEffect(focusTarget, canvasSize) {
        val target = focusTarget ?: return@LaunchedEffect
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val targetScale = max(scale, 2.6f).coerceIn(1f, MAX_ZOOM)
        val padPx = with(density) { 28.dp.toPx() }
        val usableW = (canvasSize.width - padPx * 2f).coerceAtLeast(1f)
        val usableH = (canvasSize.height - padPx * 2f).coerceAtLeast(1f)
        val targetX = padPx + target.first * usableW
        val targetY = padPx + target.second * usableH
        val centerX = canvasSize.width / 2f
        val centerY = canvasSize.height / 2f
        val maxX = canvasSize.width * (targetScale - 1f) * 0.65f
        val maxY = canvasSize.height * (targetScale - 1f) * 0.65f
        scale = targetScale
        offset = Offset(
            x = ((centerX - targetX) * targetScale).coerceIn(-maxX, maxX),
            y = ((centerY - targetY) * targetScale).coerceIn(-maxY, maxY)
        )
    }

    val transferBadgePaint = remember(colors) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.boardBackground.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val labelStrokePaint = remember(colors) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.boardBackground.toArgb()
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }
    val labelFillPaint = remember(colors) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    Surface(
        modifier = if (isFullscreen) modifier.fillMaxSize() else modifier.fillMaxWidth(),
        color = colors.boardBackground,
        shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(14.dp),
        border = if (isFullscreen) null else BorderStroke(1.dp, colors.boardBorder)
    ) {
        val boxModifier = if (isFullscreen) {
            Modifier.fillMaxSize().clipToBounds()
        } else {
            Modifier
                .fillMaxWidth()
                .height(410.dp)
                .clip(RoundedCornerShape(14.dp))
                .clipToBounds()
        }

        Box(modifier = boxModifier) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                            scale = nextScale
                            if (nextScale <= 1.02f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val maxX = size.width * (nextScale - 1f) * 0.65f
                                val maxY = size.height * (nextScale - 1f) * 0.65f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            }
                        }
                    }
                    .pointerInput(nodes, scale, offset) {
                        detectTapGestures { tapOffset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val canvasTap = Offset(
                                x = (tapOffset.x - offset.x - center.x) / scale + center.x,
                                y = (tapOffset.y - offset.y - center.y) / scale + center.y
                            )
                            val padX = 28.dp.toPx()
                            val padY = 28.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                            val tapThreshold = 26.dp.toPx() / scale.pow(0.55f)

                            var bestNode: NetworkNode? = null
                            var bestDistance = Float.MAX_VALUE
                            for (node in nodes) {
                                val nx = padX + node.x * usableW
                                val ny = padY + node.y * usableH
                                val dist = hypot(canvasTap.x - nx, canvasTap.y - ny)
                                if (dist < bestDistance) {
                                    bestDistance = dist
                                    bestNode = node
                                }
                            }
                            if (bestNode != null && bestDistance <= tapThreshold) {
                                onSelectNode(bestNode.id)
                            }
                        }
                    }
            ) {
                val padX = 28.dp.toPx()
                val padY = 28.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val inverseDetailScale = 1f / scale.pow(0.52f)

                fun project(nx: Float, ny: Float): Offset = Offset(
                    x = padX + nx * usableW,
                    y = padY + ny * usableH
                )

                withTransform({
                    translate(left = offset.x, top = offset.y)
                    scale(scaleX = scale, scaleY = scale, pivot = center)
                }) {
                    val outline = TitsaIslandNetworkData.islandOutlinePoints
                    if (outline.isNotEmpty()) {
                        val islandPath = Path().apply {
                            val first = project(outline.first().first, outline.first().second)
                            moveTo(first.x, first.y)
                            for (idx in 1 until outline.size) {
                                val pt = project(outline[idx].first, outline[idx].second)
                                lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(
                            path = islandPath,
                            color = colors.boardSurface
                        )
                        drawPath(
                            path = islandPath,
                            color = colors.boardBorder.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 1.5.dp.toPx() * inverseDetailScale,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    for (edge in edges) {
                        val fromNode = nodeById[edge.fromId] ?: continue
                        val toNode = nodeById[edge.toId] ?: continue
                        val isHighlighted = selectedCorridorId == null || edge.corridorId == selectedCorridorId
                        val corridorColor = corridorColorById[edge.corridorId] ?: colors.accentAmber
                        drawLine(
                            color = corridorColor.copy(alpha = if (isHighlighted) 0.92f else 0.16f),
                            start = project(fromNode.x, fromNode.y),
                            end = project(toNode.x, toNode.y),
                            strokeWidth = (if (isHighlighted) 3.dp else 1.8.dp).toPx() * inverseDetailScale,
                            cap = StrokeCap.Round
                        )
                    }

                    val regularNodes = nodes.filter { !it.isTransferHub }
                    for (node in regularNodes) {
                        val pos = project(node.x, node.y)
                        val isSelected = focusedMinorStop == null && node.id == selectedNodeId
                        val inCorridor = node.id in activeNodeIds
                        val alpha = if (inCorridor || isSelected) 1f else 0.25f
                        val radius = (if (isSelected) 6.5.dp else 4.2.dp).toPx() * inverseDetailScale

                        if (isSelected) {
                            drawCircle(
                                color = colors.textPrimary.copy(alpha = 0.24f),
                                radius = radius * 1.9f,
                                center = pos
                            )
                        }
                        drawCircle(
                            color = colors.boardSurface,
                            radius = radius,
                            center = pos
                        )
                        drawCircle(
                            color = colors.textSecondary.copy(alpha = alpha),
                            radius = radius,
                            center = pos,
                            style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale)
                        )
                    }

                    val transferNodes = nodes.filter { it.isTransferHub }
                    for (node in transferNodes) {
                        val pos = project(node.x, node.y)
                        val isSelected = focusedMinorStop == null && node.id == selectedNodeId
                        val inCorridor = node.id in activeNodeIds
                        val alpha = if (inCorridor || isSelected) 1f else 0.28f
                        val outerRadius = (if (isSelected) 11.5.dp else 9.dp).toPx() * inverseDetailScale

                        if (isSelected) {
                            drawCircle(
                                color = colors.accentAmber.copy(alpha = 0.34f),
                                radius = outerRadius * 1.65f,
                                center = pos
                            )
                        } else if (inCorridor) {
                            drawCircle(
                                color = colors.accentAmber.copy(alpha = 0.18f),
                                radius = outerRadius * 1.32f,
                                center = pos
                            )
                        }

                        drawCircle(
                            color = colors.accentAmber.copy(alpha = alpha),
                            radius = outerRadius,
                            center = pos
                        )
                        drawCircle(
                            color = colors.boardBackground.copy(alpha = alpha),
                            radius = outerRadius,
                            center = pos,
                            style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale)
                        )

                        transferBadgePaint.textSize = outerRadius * 1.3f
                        transferBadgePaint.alpha = (255 * alpha).toInt()
                        val textY = pos.y - (transferBadgePaint.descent() + transferBadgePaint.ascent()) / 2f
                        drawContext.canvas.nativeCanvas.drawText("T", pos.x, textY, transferBadgePaint)
                    }

                    if (focusedMinorStop != null) {
                        val pos = project(focusedMinorStop.x, focusedMinorStop.y)
                        val selRadius = 6.5.dp.toPx() * inverseDetailScale
                        drawCircle(
                            color = colors.accentAmber.copy(alpha = 0.32f),
                            radius = selRadius * 1.9f,
                            center = pos
                        )
                        drawCircle(
                            color = colors.accentAmber,
                            radius = selRadius,
                            center = pos
                        )
                        drawCircle(
                            color = colors.boardBackground,
                            radius = selRadius,
                            center = pos,
                            style = Stroke(width = 1.5.dp.toPx() * inverseDetailScale)
                        )
                    }

                    val occupiedLabelRects = ArrayList<RectF>()

                    fun tryDrawLabel(
                        text: String,
                        pos: Offset,
                        textPx: Float,
                        yOffset: Float,
                        colorInt: Int,
                        bold: Boolean,
                        alpha: Float,
                        skipCollisionCheck: Boolean
                    ) {
                        labelStrokePaint.textSize = textPx
                        labelStrokePaint.strokeWidth = 3.2.dp.toPx() * inverseDetailScale
                        labelStrokePaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        labelStrokePaint.textAlign = Paint.Align.CENTER
                        labelStrokePaint.alpha = (240 * alpha).toInt()

                        val textWidth = labelStrokePaint.measureText(text)
                        val labelY = pos.y + yOffset
                        val rect = RectF(
                            pos.x - textWidth / 2f - 4f * inverseDetailScale,
                            labelY - textPx,
                            pos.x + textWidth / 2f + 4f * inverseDetailScale,
                            labelY + textPx * 0.35f
                        )
                        if (!skipCollisionCheck && occupiedLabelRects.any { RectF.intersects(it, rect) }) {
                            return
                        }
                        occupiedLabelRects.add(rect)

                        labelFillPaint.textSize = textPx
                        labelFillPaint.color = colorInt
                        labelFillPaint.typeface = labelStrokePaint.typeface
                        labelFillPaint.textAlign = Paint.Align.CENTER
                        labelFillPaint.alpha = (255 * alpha).toInt()

                        drawContext.canvas.nativeCanvas.drawText(text, pos.x, labelY, labelStrokePaint)
                        drawContext.canvas.nativeCanvas.drawText(text, pos.x, labelY, labelFillPaint)
                    }

                    if (focusedMinorStop != null) {
                        val pos = project(focusedMinorStop.x, focusedMinorStop.y)
                        tryDrawLabel(
                            text = localizeTransportText(focusedMinorStop.shortLabel, language),
                            pos = pos,
                            textPx = 10.5.dp.toPx() * inverseDetailScale,
                            yOffset = 15.dp.toPx() * inverseDetailScale,
                            colorInt = colors.accentAmber.toArgb(),
                            bold = true,
                            alpha = 1f,
                            skipCollisionCheck = true
                        )
                    }

                    for (node in nodes) {
                        val isSelected = focusedMinorStop == null && node.id == selectedNodeId
                        val inCorridor = node.id in activeNodeIds
                        val showLabel = node.isTransferHub || isSelected || scale >= 1.25f ||
                            (selectedCorridorId != null && inCorridor) || isFullscreen
                        if (!showLabel) continue

                        val pos = project(node.x, node.y)
                        val alpha = if (inCorridor || isSelected) 1f else 0.26f
                        val textPx = (if (node.isTransferHub || isSelected) 10.5.dp else 8.8.dp).toPx() * inverseDetailScale
                        val yOffset = (if (node.isTransferHub) 18.dp else 12.5.dp).toPx() * inverseDetailScale
                        val colorInt = when {
                            isSelected -> colors.accentAmber.toArgb()
                            node.isTransferHub -> colors.textPrimary.toArgb()
                            else -> colors.textSecondary.toArgb()
                        }

                        tryDrawLabel(
                            text = localizeTransportText(node.shortLabel, language),
                            pos = pos,
                            textPx = textPx,
                            yOffset = yOffset,
                            colorInt = colorInt,
                            bold = node.isTransferHub || isSelected,
                            alpha = alpha,
                            skipCollisionCheck = isSelected || node.isTransferHub
                        )

                        if (node.isTransferHub) {
                            val weather = stationWeatherMap[node.id]
                            if (weather != null && (isSelected || isFullscreen || scale >= 1.25f || inCorridor)) {
                                tryDrawLabel(
                                    text = "${weather.condition.compactGlyph}${weather.temperatureCelsius}°",
                                    pos = pos,
                                    textPx = 8.4.dp.toPx() * inverseDetailScale,
                                    yOffset = -12.dp.toPx() * inverseDetailScale,
                                    colorInt = colors.accentAmber.toArgb(),
                                    bold = true,
                                    alpha = alpha,
                                    skipCollisionCheck = isSelected
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.boardSurfaceElevated.copy(alpha = 0.92f))
                    .border(1.dp, colors.boardBorder, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scale = (scale * 1.4f).coerceAtMost(MAX_ZOOM) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = tr("Přiblížit", "Zoom in"),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val next = (scale / 1.4f).coerceAtLeast(1f)
                        scale = next
                        if (next <= 1.02f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = tr("Oddálit", "Zoom out"),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (scale > 1.02f) {
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = tr("Obnovit pohled", "Reset view"),
                            tint = colors.accentAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onToggleFullscreen != null) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) {
                                Icons.Outlined.FullscreenExit
                            } else {
                                Icons.Outlined.Fullscreen
                            },
                            contentDescription = if (isFullscreen) {
                                tr("Ukončit celou obrazovku", "Exit fullscreen")
                            } else {
                                tr("Celá obrazovka", "Fullscreen")
                            },
                            tint = colors.accentAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = tr(
                    "Hlavní uzly (T) a důležité cíle · Klepněte na bod",
                    "Transfer hubs (T) & key destinations · Tap a node"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.boardSurfaceElevated.copy(alpha = 0.88f))
                    .border(1.dp, colors.boardBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private const val MAX_ZOOM = 8f
