package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.MonitorSnapshotEntity
import com.example.model.ChangeDirection
import com.example.model.MonitorTarget
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VodafoneCrimson
import com.example.util.TimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private enum class ChartTimeWindow(val label: String) {
    ALL("الكل"),
    LAST_24H("٢٤ ساعة"),
    LAST_1H("آخر ساعة"),
    LAST_20("آخر ٢٠"),
}

private enum class ChartPlotStyle(val label: String) {
    STEPPED("متدرج"),
    LINEAR("متصل"),
}

private data class ChartPoint(
    val timestampMs: Long,
    val count: Int,
    val delta: Int,
    val direction: ChangeDirection,
    val isLiveTail: Boolean = false,
)

private data class AxisBounds(
    val minTick: Int,
    val maxTick: Int,
    val ticks: List<Int>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelemetrySparklineCard(
    points: List<MonitorSnapshotEntity>,
    lastKnownCount: Int? = null,
    lastCheckTimestampMs: Long? = null,
    modifier: Modifier = Modifier,
) {
    var selectedWindow by remember { mutableStateOf(ChartTimeWindow.ALL) }
    var plotStyle by remember { mutableStateOf(ChartPlotStyle.STEPPED) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val validSnapshots = remember(points) {
        points.filter { it.currentCount != null }.sortedBy { it.timestampMs }
    }

    val chartPoints = remember(validSnapshots, selectedWindow, plotStyle, lastKnownCount, lastCheckTimestampMs) {
        val windowed = filterSnapshotsByWindow(validSnapshots, selectedWindow)
        val base = windowed.map {
            ChartPoint(
                timestampMs = it.timestampMs,
                count = it.currentCount ?: 0,
                delta = it.delta,
                direction = it.direction,
            )
        }
        val last = base.lastOrNull()
        if (
            last != null &&
            lastKnownCount != null &&
            lastCheckTimestampMs != null &&
            lastCheckTimestampMs > last.timestampMs + 2_000L
        ) {
            base + ChartPoint(
                timestampMs = lastCheckTimestampMs,
                count = lastKnownCount,
                delta = lastKnownCount - last.count,
                direction = when {
                    lastKnownCount > last.count -> ChangeDirection.INCREASED
                    lastKnownCount < last.count -> ChangeDirection.DECREASED
                    else -> ChangeDirection.UNCHANGED
                },
                isLiveTail = true,
            )
        } else {
            base
        }
    }

    val safeSelectedIndex = selectedIndex?.takeIf { it in chartPoints.indices }
    val inspectedPoint = safeSelectedIndex?.let { chartPoints[it] }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("telemetry_chart_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShowChart,
                        contentDescription = null,
                        tint = VodafoneCrimson,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.trend_chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (chartPoints.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "${chartPoints.size} قراءة",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (validSnapshots.size >= 2) {
                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ChartTimeWindow.entries.forEach { window ->
                        FilterChip(
                            selected = selectedWindow == window,
                            onClick = {
                                selectedWindow = window
                                selectedIndex = null
                            },
                            label = {
                                Text(
                                    text = window.label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.testTag("chart_window_${window.name.lowercase()}"),
                        )
                    }
                    ChartPlotStyle.entries.forEach { style ->
                        FilterChip(
                            selected = plotStyle == style,
                            onClick = { plotStyle = style },
                            label = {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.testTag("chart_style_${style.name.lowercase()}"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (chartPoints.size < 2) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "سيظهر المخطط البياني الدقيق بمجرد تسجيل قراءتين على الأقل في هذا النطاق.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val values = chartPoints.map { it.count }
                val rawMin = values.min()
                val rawMax = values.max()
                val avg = values.average()
                val netDelta = chartPoints.last().count - chartPoints.first().count
                val bounds = remember(rawMin, rawMax) { computeNiceAxisBounds(rawMin, rawMax) }

                // Inspected Point Banner
                if (inspectedPoint != null) {
                    PointInspectorBanner(
                        point = inspectedPoint,
                        onDismiss = { selectedIndex = null },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Text(
                        text = "المس أو اسحب على المخطط لعرض القراءة الدقيقة والوقت لكل نقطة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Precision Interactive Canvas (LTR coordinate system for chronological left->right accuracy)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    PrecisionTelemetryCanvas(
                        points = chartPoints,
                        bounds = bounds,
                        avg = avg,
                        plotStyle = plotStyle,
                        selectedIndex = safeSelectedIndex,
                        onSelectIndex = { selectedIndex = it },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Legend row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = SignalEmerald, label = "زيادة")
                    LegendDot(color = SignalAmber, label = "تناقص")
                    LegendDot(color = VodafoneCrimson, label = "تنبيه (>3) / خط")
                    LegendDot(color = MaterialTheme.colorScheme.primary, label = "المتوسط")
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Summary Strip
                val avgFormatted = if (avg % 1.0 == 0.0) {
                    avg.roundToInt().toString()
                } else {
                    String.format(Locale.US, "%.1f", avg)
                }
                val netStr = when {
                    netDelta > 0 -> "+$netDelta"
                    else -> netDelta.toString()
                }
                val netColor = when {
                    netDelta > 0 -> SignalEmerald
                    netDelta < 0 -> SignalAmber
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChartSummaryPill(
                        label = "الأعلى",
                        value = rawMax.toString(),
                        valueColor = SignalEmerald,
                        modifier = Modifier.weight(1f),
                    )
                    ChartSummaryPill(
                        label = "الأدنى",
                        value = rawMin.toString(),
                        valueColor = SignalAmber,
                        modifier = Modifier.weight(1f),
                    )
                    ChartSummaryPill(
                        label = "المتوسط",
                        value = avgFormatted,
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    ChartSummaryPill(
                        label = "الصافي",
                        value = netStr,
                        valueColor = netColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PrecisionTelemetryCanvas(
    points: List<ChartPoint>,
    bounds: AxisBounds,
    avg: Double,
    plotStyle: ChartPlotStyle,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val avgLineColor = primaryColor.copy(alpha = 0.72f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

    val axisTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = axisLabelColor,
    )
    val avgBadgeStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )

    val maxLabelWidthPx = remember(bounds, axisTextStyle) {
        bounds.ticks.maxOfOrNull { tick ->
            textMeasurer.measure(tick.toString(), axisTextStyle).size.width
        } ?: 28
    }

    val minTimeMs = points.first().timestampMs
    val maxTimeMs = points.last().timestampMs
    val timeSpanMs = (maxTimeMs - minTimeMs).coerceAtLeast(0L)
    val spansOverDay = timeSpanMs > 24 * 3600_000L

    var cachedCoords by remember { mutableStateOf<List<Offset>>(emptyList()) }

    fun selectNearest(touchX: Float) {
        if (cachedCoords.isEmpty()) return
        var bestIdx = 0
        var bestDist = Float.MAX_VALUE
        cachedCoords.forEachIndexed { idx, offset ->
            val d = abs(offset.x - touchX)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        onSelectIndex(bestIdx)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(196.dp)
            .testTag("telemetry_precision_canvas")
            .pointerInput(points) {
                detectTapGestures { offset ->
                    selectNearest(offset.x)
                }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    selectNearest(change.position.x)
                }
            },
    ) {
        val leftPad = maxLabelWidthPx + 10.dp.toPx()
        val rightPad = 12.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 24.dp.toPx()

        val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val range = (bounds.maxTick - bounds.minTick).toFloat().coerceAtLeast(1f)

        fun yForValue(v: Float): Float {
            val norm = ((v - bounds.minTick) / range).coerceIn(0f, 1f)
            return topPad + (1f - norm) * usableH
        }

        // 1. Horizontal grid lines + Y-axis labels
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        bounds.ticks.forEach { tick ->
            val y = yForValue(tick.toFloat())
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect,
            )
            val layout = textMeasurer.measure(tick.toString(), axisTextStyle)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    x = (leftPad - layout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - layout.size.height / 2f).coerceIn(0f, size.height - bottomPad - layout.size.height),
                ),
            )
        }

        // 2. Average horizontal reference line
        val avgY = yForValue(avg.toFloat())
        drawLine(
            color = avgLineColor,
            start = Offset(leftPad, avgY),
            end = Offset(size.width - rightPad, avgY),
            strokeWidth = 1.25.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
        )
        val avgLabel = if (avg % 1.0 == 0.0) "${avg.roundToInt()}" else String.format(Locale.US, "%.1f", avg)
        val avgLayout = textMeasurer.measure("μ $avgLabel", avgBadgeStyle)
        drawText(
            textLayoutResult = avgLayout,
            topLeft = Offset(
                x = (size.width - rightPad - avgLayout.size.width - 2.dp.toPx()).coerceAtLeast(leftPad),
                y = (avgY - avgLayout.size.height - 2.dp.toPx()).coerceAtLeast(0f),
            ),
        )

        // 3. Time-proportional coordinates
        val coords = points.mapIndexed { idx, pt ->
            val normX = if (timeSpanMs > 0L) {
                (pt.timestampMs - minTimeMs).toFloat() / timeSpanMs.toFloat()
            } else {
                idx.toFloat() / (points.size - 1).coerceAtLeast(1)
            }
            Offset(
                x = leftPad + normX * usableW,
                y = yForValue(pt.count.toFloat()),
            )
        }
        cachedCoords = coords

        // 4. Area fill under curve
        val fillPath = Path().apply {
            coords.forEachIndexed { idx, pt ->
                if (idx == 0) {
                    moveTo(pt.x, pt.y)
                } else {
                    if (plotStyle == ChartPlotStyle.STEPPED) {
                        lineTo(pt.x, coords[idx - 1].y)
                    }
                    lineTo(pt.x, pt.y)
                }
            }
            lineTo(coords.last().x, topPad + usableH)
            lineTo(coords.first().x, topPad + usableH)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    VodafoneCrimson.copy(alpha = 0.24f),
                    VodafoneCrimson.copy(alpha = 0.02f),
                ),
                startY = topPad,
                endY = topPad + usableH,
            ),
        )

        // 5. Color-coded segments for trend precision
        val strokeWidth = 2.6.dp.toPx()
        for (i in 0 until coords.lastIndex) {
            val a = coords[i]
            val b = coords[i + 1]
            val nextPt = points[i + 1]
            val segColor = when {
                nextPt.count > points[i].count && nextPt.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA -> VodafoneCrimson
                nextPt.count > points[i].count -> SignalEmerald
                nextPt.count < points[i].count -> SignalAmber
                else -> VodafoneCrimson.copy(alpha = 0.65f)
            }
            val segPath = Path().apply {
                moveTo(a.x, a.y)
                if (plotStyle == ChartPlotStyle.STEPPED) {
                    lineTo(b.x, a.y)
                }
                lineTo(b.x, b.y)
            }
            drawPath(
                path = segPath,
                color = segColor,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        // 6. Selected crosshair line
        if (selectedIndex != null && selectedIndex in coords.indices) {
            val selPt = coords[selectedIndex]
            drawLine(
                color = crosshairColor,
                start = Offset(selPt.x, topPad),
                end = Offset(selPt.x, topPad + usableH),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
            )
        }

        // 7. Data point markers (skip excessive overcrowding while keeping extremes + selected)
        val denseMode = coords.size > 45
        coords.forEachIndexed { idx, pt ->
            val item = points[idx]
            val isSelected = idx == selectedIndex
            val isImportant = isSelected ||
                idx == 0 ||
                idx == coords.lastIndex ||
                item.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA ||
                item.direction == ChangeDirection.DECREASED

            if (!denseMode || isImportant) {
                val dotColor = when {
                    item.isLiveTail -> primaryColor
                    item.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA -> VodafoneCrimson
                    item.direction == ChangeDirection.INCREASED -> SignalEmerald
                    item.direction == ChangeDirection.DECREASED -> SignalAmber
                    else -> VodafoneCrimson
                }

                if (isSelected || item.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA) {
                    drawCircle(
                        color = dotColor.copy(alpha = if (isSelected) 0.30f else 0.20f),
                        radius = if (isSelected) 10.dp.toPx() else 7.5.dp.toPx(),
                        center = pt,
                    )
                }

                val baseRadius = when {
                    isSelected -> 5.5.dp.toPx()
                    denseMode -> 3.dp.toPx()
                    else -> 4.dp.toPx()
                }
                drawCircle(
                    color = dotColor,
                    radius = baseRadius,
                    center = pt,
                )
                drawCircle(
                    color = surfaceColor,
                    radius = (baseRadius * 0.45f),
                    center = pt,
                )
            }
        }

        // 8. X-axis 12-hour time labels (start, mid, end)
        val axisY = topPad + usableH + 6.dp.toPx()
        val formatAxisTime: (Long) -> String = { ts ->
            if (spansOverDay) TimeFormatter.formatDateShortTime12h(ts)
            else TimeFormatter.formatShortTime12h(ts)
        }
        val startLayout = textMeasurer.measure(formatAxisTime(minTimeMs), axisTextStyle)
        drawText(
            textLayoutResult = startLayout,
            topLeft = Offset(leftPad, axisY),
        )

        val endLayout = textMeasurer.measure(formatAxisTime(maxTimeMs), axisTextStyle)
        val endX = (size.width - rightPad - endLayout.size.width).coerceAtLeast(leftPad + startLayout.size.width + 8.dp.toPx())
        if (endX + endLayout.size.width <= size.width) {
            drawText(
                textLayoutResult = endLayout,
                topLeft = Offset(endX, axisY),
            )
        }

        if (timeSpanMs > 60_000L) {
            val midMs = minTimeMs + timeSpanMs / 2L
            val midLayout = textMeasurer.measure(formatAxisTime(midMs), axisTextStyle)
            val midX = leftPad + usableW / 2f - midLayout.size.width / 2f
            val fitsBetween = midX > leftPad + startLayout.size.width + 10.dp.toPx() &&
                midX + midLayout.size.width < endX - 10.dp.toPx()
            if (fitsBetween) {
                drawText(
                    textLayoutResult = midLayout,
                    topLeft = Offset(midX, axisY),
                )
            }
        }
    }
}

@Composable
private fun PointInspectorBanner(
    point: ChartPoint,
    onDismiss: () -> Unit,
) {
    val deltaText = when {
        point.isLiveTail && point.delta == 0 -> "آخر فحص (ثابت)"
        point.direction == ChangeDirection.BASELINE -> "قراءة مرجعية"
        point.delta > 0 -> "+${point.delta}"
        point.delta < 0 -> "${point.delta}"
        else -> "ثابت"
    }
    val deltaColor = when {
        point.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA -> VodafoneCrimson
        point.delta > 0 -> SignalEmerald
        point.delta < 0 -> SignalAmber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_point_inspector"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, deltaColor.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = point.count.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = deltaColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = deltaText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = deltaColor,
                        )
                    }
                }
                Text(
                    text = TimeFormatter.formatDateTime12h(point.timestampMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "إغلاق المعاينة",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChartSummaryPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun filterSnapshotsByWindow(
    sorted: List<MonitorSnapshotEntity>,
    window: ChartTimeWindow,
): List<MonitorSnapshotEntity> {
    if (sorted.isEmpty()) return emptyList()
    val now = System.currentTimeMillis()
    return when (window) {
        ChartTimeWindow.ALL -> sorted
        ChartTimeWindow.LAST_20 -> sorted.takeLast(20)
        ChartTimeWindow.LAST_24H -> filterSinceWithAnchor(sorted, now - 24 * 3600_000L)
        ChartTimeWindow.LAST_1H -> filterSinceWithAnchor(sorted, now - 3600_000L)
    }
}

private fun filterSinceWithAnchor(
    sorted: List<MonitorSnapshotEntity>,
    cutoffMs: Long,
): List<MonitorSnapshotEntity> {
    val firstInsideIdx = sorted.indexOfFirst { it.timestampMs >= cutoffMs }
    if (firstInsideIdx == -1) {
        return emptyList()
    }
    val startIdx = (firstInsideIdx - 1).coerceAtLeast(0)
    return sorted.subList(startIdx, sorted.size)
}

private fun computeNiceAxisBounds(minVal: Int, maxVal: Int): AxisBounds {
    if (minVal == maxVal) {
        val low = (minVal - 2).coerceAtLeast(0)
        val high = low + 4
        val mid = (low + high) / 2
        return AxisBounds(
            minTick = low,
            maxTick = high,
            ticks = listOf(low, mid, high).distinct(),
        )
    }

    val rawSpan = (maxVal - minVal).toDouble()
    val rawStep = rawSpan / 3.0
    val mag = 10.0.pow(floor(log10(rawStep)))
    val normalized = rawStep / mag
    val niceFactor = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    val step = (niceFactor * mag).roundToInt().coerceAtLeast(1)

    val axisMin = (floor(minVal.toDouble() / step) * step).roundToInt().let {
        if (minVal >= 0) it.coerceAtLeast(0) else it
    }
    val axisMax = (ceil(maxVal.toDouble() / step) * step).roundToInt().coerceAtLeast(axisMin + step)

    val ticks = mutableListOf<Int>()
    var cur = axisMin
    while (cur <= axisMax && ticks.size < 6) {
        ticks += cur
        cur += step
    }
    if (ticks.last() < axisMax) {
        ticks += axisMax
    }

    return AxisBounds(
        minTick = ticks.first(),
        maxTick = ticks.last(),
        ticks = ticks,
    )
}
