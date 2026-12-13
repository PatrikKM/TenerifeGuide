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
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.data.transport.gtfs.StopGroupingHelper
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import cz.tenerife.guide.feature.lines.JourneyLeg
import cz.tenerife.guide.feature.lines.RouteDiagramStop
import cz.tenerife.guide.feature.lines.TenerifeGeoProjection
import cz.tenerife.guide.feature.lines.TitsaIslandNetworkData
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

/**
 * Interactive pinch-zoomable and pannable route diagram displaying one bus route OR
 * a multi-leg transfer journey, including all small intermediate stops and `(T)` hubs.
 */
@Composable
fun SelectedRouteMapCanvas(
    legs: List<JourneyLeg>,
    modifier: Modifier = Modifier,
    transferStopNames: List<String> = emptyList(),
    selectedStopId: String? = null,
    onSelectStop: (RouteDiagramStop) -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null
) {
    val colors = TenerifeGuideTheme.colors
    var scale by remember(legs) { mutableFloatStateOf(1f) }
    var offset by remember(legs) { mutableStateOf(Offset.Zero) }

    val plottedLegs = remember(legs) {
        buildPlottedLegs(legs)
    }
    val hasGeographicCoords = remember(legs) {
        legs.flatMap { it.stops }.count { it.x != null && it.y != null } >= 2
    }
    val bounds = remember(plottedLegs, hasGeographicCoords) {
        if (!hasGeographicCoords) {
            GeoViewportBounds(0f, 1f, 0f, 1f)
        } else {
            val allPts = plottedLegs.flatMap { it.points }
            val rawMinX = allPts.minOfOrNull { it.x } ?: 0.05f
            val rawMaxX = allPts.maxOfOrNull { it.x } ?: 0.95f
            val rawMinY = allPts.minOfOrNull { it.y } ?: 0.08f
            val rawMaxY = allPts.maxOfOrNull { it.y } ?: 0.92f
            val spanX = max(rawMaxX - rawMinX, 0.12f)
            val spanY = max(rawMaxY - rawMinY, 0.12f)
            val centerX = (rawMinX + rawMaxX) / 2f
            val centerY = (rawMinY + rawMaxY) / 2f
            val halfSpan = max(spanX, spanY) * 0.62f
            GeoViewportBounds(
                minX = centerX - halfSpan,
                maxX = centerX + halfSpan,
                minY = centerY - halfSpan,
                maxY = centerY + halfSpan
            )
        }
    }

    val transferKeys = remember(transferStopNames) {
        transferStopNames.map { StopGroupingHelper.normalizeForSiblingMatch(it) }.toSet()
    }

    val badgePaint = remember(colors) {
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
        shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(12.dp),
        border = if (isFullscreen) null else BorderStroke(1.dp, colors.boardBorder)
    ) {
        val boxModifier = if (isFullscreen) {
            Modifier.fillMaxSize().clipToBounds()
        } else {
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(12.dp))
                .clipToBounds()
        }

        Box(modifier = boxModifier) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(legs) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, ROUTE_MAX_ZOOM)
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
                    .pointerInput(plottedLegs, bounds, scale, offset) {
                        detectTapGestures { tapOffset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val canvasTap = Offset(
                                x = (tapOffset.x - offset.x - center.x) / scale + center.x,
                                y = (tapOffset.y - offset.y - center.y) / scale + center.y
                            )
                            val pad = 28.dp.toPx()
                            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                            val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
                            val threshold = 24.dp.toPx() / scale.pow(0.55f)

                            var bestStop: RouteDiagramStop? = null
                            var bestDist = Float.MAX_VALUE
                            for (plotted in plottedLegs) {
                                for (pt in plotted.points) {
                                    val px = pad + ((pt.x - bounds.minX) / bounds.spanX) * usableW
                                    val py = pad + ((pt.y - bounds.minY) / bounds.spanY) * usableH
                                    val dist = hypot(canvasTap.x - px, canvasTap.y - py)
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        bestStop = pt.stop
                                    }
                                }
                            }
                            if (bestStop != null && bestDist <= threshold) {
                                onSelectStop(bestStop)
                            }
                        }
                    }
            ) {
                val pad = 28.dp.toPx()
                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
                val inverseDetailScale = 1f / scale.pow(0.52f)

                fun project(gx: Float, gy: Float): Offset = Offset(
                    x = pad + ((gx - bounds.minX) / bounds.spanX) * usableW,
                    y = pad + ((gy - bounds.minY) / bounds.spanY) * usableH
                )

                withTransform({
                    translate(left = offset.x, top = offset.y)
                    scale(scaleX = scale, scaleY = scale, pivot = center)
                }) {
                    if (hasGeographicCoords) {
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
                            drawPath(path = islandPath, color = colors.boardSurface)
                            drawPath(
                                path = islandPath,
                                color = colors.boardBorder.copy(alpha = 0.7f),
                                style = Stroke(
                                    width = 1.4.dp.toPx() * inverseDetailScale,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Draw route polylines per leg
                    for (plotted in plottedLegs) {
                        val legColor = Color(plotted.leg.colorHex)
                        val pts = plotted.points
                        for (i in 0 until pts.lastIndex) {
                            drawLine(
                                color = legColor.copy(alpha = 0.92f),
                                start = project(pts[i].x, pts[i].y),
                                end = project(pts[i + 1].x, pts[i + 1].y),
                                strokeWidth = 3.2.dp.toPx() * inverseDetailScale,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Draw stops per leg (endpoints, transfer stops, hubs, and small intermediate stops)
                    val occupiedRects = ArrayList<RectF>()
                    plottedLegs.forEachIndexed { legIdx, plotted ->
                        val legColor = Color(plotted.leg.colorHex)
                        val pts = plotted.points
                        pts.forEachIndexed { stopIdx, pt ->
                            val stop = pt.stop
                            val pos = project(pt.x, pt.y)
                            val isSelected = stop.stopId == selectedStopId
                            val isOriginOfJourney = legIdx == 0 && stopIdx == 0
                            val isDestOfJourney = legIdx == plottedLegs.lastIndex && stopIdx == pts.lastIndex
                            val isTransferPoint =
                                (plottedLegs.size > 1 && (stopIdx == pts.lastIndex && legIdx < plottedLegs.lastIndex ||
                                    stopIdx == 0 && legIdx > 0)) ||
                                StopGroupingHelper.normalizeForSiblingMatch(stop.name) in transferKeys
                            val isMajor = isOriginOfJourney || isDestOfJourney || isTransferPoint || stop.isTransferHub

                            if (isMajor) {
                                val r = (if (isSelected) 10.5.dp else if (isTransferPoint || stop.isTransferHub) 8.5.dp else 7.5.dp)
                                    .toPx() * inverseDetailScale
                                if (isSelected || isTransferPoint) {
                                    drawCircle(
                                        color = colors.accentAmber.copy(alpha = 0.30f),
                                        radius = r * 1.65f,
                                        center = pos
                                    )
                                }
                                drawCircle(
                                    color = if (isTransferPoint || stop.isTransferHub) colors.accentAmber else legColor,
                                    radius = r,
                                    center = pos
                                )
                                drawCircle(
                                    color = colors.boardBackground,
                                    radius = r,
                                    center = pos,
                                    style = Stroke(width = 1.5.dp.toPx() * inverseDetailScale)
                                )
                                val badgeGlyph = when {
                                    isTransferPoint || stop.isTransferHub -> "T"
                                    isOriginOfJourney -> "A"
                                    isDestOfJourney -> "B"
                                    else -> ""
                                }
                                if (badgeGlyph.isNotEmpty()) {
                                    badgePaint.textSize = r * 1.25f
                                    val textY = pos.y - (badgePaint.descent() + badgePaint.ascent()) / 2f
                                    drawContext.canvas.nativeCanvas.drawText(badgeGlyph, pos.x, textY, badgePaint)
                                }
                            } else {
                                val r = (if (isSelected) 6.dp else 3.8.dp).toPx() * inverseDetailScale
                                if (isSelected) {
                                    drawCircle(
                                        color = colors.accentAmber.copy(alpha = 0.28f),
                                        radius = r * 1.8f,
                                        center = pos
                                    )
                                }
                                drawCircle(
                                    color = colors.boardSurface,
                                    radius = r,
                                    center = pos
                                )
                                drawCircle(
                                    color = if (isSelected) colors.accentAmber else legColor,
                                    radius = r,
                                    center = pos,
                                    style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale)
                                )
                            }

                            val showLabel = isSelected ||
                                isOriginOfJourney ||
                                isDestOfJourney ||
                                isTransferPoint ||
                                stop.isTransferHub ||
                                scale >= (if (isFullscreen) 1.25f else 1.70f)

                            if (showLabel) {
                                val text = TenerifeGeoProjection.shortStopLabel(stop.name, maxChars = 20)
                                val textPx = (if (isMajor || isSelected) 9.8.dp else 8.2.dp).toPx() * inverseDetailScale
                                val yOffset = (if (isMajor) 16.dp else 11.dp).toPx() * inverseDetailScale
                                labelStrokePaint.textSize = textPx
                                labelStrokePaint.strokeWidth = 3.dp.toPx() * inverseDetailScale
                                labelStrokePaint.typeface = if (isMajor || isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                labelStrokePaint.textAlign = Paint.Align.CENTER

                                val w = labelStrokePaint.measureText(text)
                                val ly = pos.y + yOffset
                                val rect = RectF(
                                    pos.x - w / 2f - 4f * inverseDetailScale,
                                    ly - textPx,
                                    pos.x + w / 2f + 4f * inverseDetailScale,
                                    ly + textPx * 0.35f
                                )
                                val forceDraw = isSelected || isOriginOfJourney || isDestOfJourney || isTransferPoint
                                if (forceDraw || occupiedRects.none { RectF.intersects(it, rect) }) {
                                    occupiedRects.add(rect)
                                    labelFillPaint.textSize = textPx
                                    labelFillPaint.color = when {
                                        isSelected || isTransferPoint -> colors.accentAmber.toArgb()
                                        isMajor -> colors.textPrimary.toArgb()
                                        else -> colors.textSecondary.toArgb()
                                    }
                                    labelFillPaint.typeface = labelStrokePaint.typeface
                                    labelFillPaint.textAlign = Paint.Align.CENTER
                                    drawContext.canvas.nativeCanvas.drawText(text, pos.x, ly, labelStrokePaint)
                                    drawContext.canvas.nativeCanvas.drawText(text, pos.x, ly, labelFillPaint)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.boardSurfaceElevated.copy(alpha = 0.92f))
                    .border(1.dp, colors.boardBorder, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scale = (scale * 1.4f).coerceAtMost(ROUTE_MAX_ZOOM) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = tr("Přiblížit", "Zoom in"),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(17.dp)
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
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = tr("Oddálit", "Zoom out"),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                if (scale > 1.02f) {
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = tr("Obnovit pohled", "Reset view"),
                            tint = colors.accentAmber,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                if (onToggleFullscreen != null) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(34.dp)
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
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            val totalStops = plottedLegs.sumOf { it.points.size }
            Text(
                text = if (isFullscreen) {
                    tr(
                        "Přiblížit prsty ($totalStops zastávek) · Klepnutím zobrazíte detail zastávky",
                        "Pinch to zoom ($totalStops stops) · Tap stop for details"
                    )
                } else {
                    tr(
                        "Mapa trasy ($totalStops zastávek)",
                        "Route map ($totalStops stops)"
                    )
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.boardSurfaceElevated.copy(alpha = 0.88f))
                    .border(1.dp, colors.boardBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private data class PlottedPoint(
    val stop: RouteDiagramStop,
    val x: Float,
    val y: Float
)

private data class PlottedLeg(
    val leg: JourneyLeg,
    val points: List<PlottedPoint>
)

private data class GeoViewportBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float
) {
    val spanX: Float get() = (maxX - minX).coerceAtLeast(0.05f)
    val spanY: Float get() = (maxY - minY).coerceAtLeast(0.05f)
}

private fun buildPlottedLegs(legs: List<JourneyLeg>): List<PlottedLeg> {
    val allStops = legs.flatMap { it.stops }
    val geoCount = allStops.count { it.x != null && it.y != null }
    if (geoCount >= 2) {
        return legs.map { leg ->
            val pts = leg.stops.mapIndexedNotNull { idx, stop ->
                val sx = stop.x
                val sy = stop.y
                if (sx != null && sy != null) {
                    PlottedPoint(stop, sx, sy)
                } else {
                    // Interpolate linearly between nearest geo neighbors if one intermediate pole lacks coords
                    val prev = leg.stops.take(idx).lastOrNull { it.x != null && it.y != null }
                    val next = leg.stops.drop(idx + 1).firstOrNull { it.x != null && it.y != null }
                    when {
                        prev != null && next != null -> PlottedPoint(stop, (prev.x!! + next.x!!) / 2f, (prev.y!! + next.y!!) / 2f)
                        prev != null -> PlottedPoint(stop, prev.x!!, prev.y!!)
                        next != null -> PlottedPoint(stop, next.x!!, next.y!!)
                        else -> null
                    }
                }
            }
            PlottedLeg(leg, pts)
        }
    }

    // Fallback linear serpentine layout when geographic coordinates are unavailable
    val flatTotal = allStops.size.coerceAtLeast(1)
    var globalIdx = 0
    return legs.map { leg ->
        val pts = leg.stops.map { stop ->
            val frac = if (flatTotal <= 1) 0.5f else globalIdx.toFloat() / (flatTotal - 1)
            globalIdx++
            PlottedPoint(
                stop = stop,
                x = 0.08f + frac * 0.84f,
                y = 0.50f
            )
        }
        PlottedLeg(leg, pts)
    }
}

private const val ROUTE_MAX_ZOOM = 8f
