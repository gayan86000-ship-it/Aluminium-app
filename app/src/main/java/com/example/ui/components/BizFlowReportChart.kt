package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.max

data class BizFlowChartPoint(val label: String, val value: Double)

enum class BizFlowChartStyle { COLUMN, BAR, LINE, DONUT, PIE, WATERFALL }

@Composable
fun BizFlowReportChart(
    title: String,
    points: List<BizFlowChartPoint>,
    style: BizFlowChartStyle,
    modifier: Modifier = Modifier
) {
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    )
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (points.isEmpty() || points.none { it.value != 0.0 }) {
                Text("No chart data available for this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                    val positiveMax = max(1.0, points.maxOf { kotlin.math.abs(it.value) })
                    when (style) {
                        BizFlowChartStyle.COLUMN, BizFlowChartStyle.WATERFALL -> {
                            val slot = size.width / points.size
                            val barWidth = slot * 0.56f
                            val baseline = if (style == BizFlowChartStyle.WATERFALL && points.any { it.value < 0 }) size.height * 0.48f else size.height - 8.dp.toPx()
                            drawLine(outlineColor, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
                            points.forEachIndexed { index, point ->
                                val h = (kotlin.math.abs(point.value) / positiveMax * (size.height * 0.78f)).toFloat()
                                val x = slot * index + (slot - barWidth) / 2f
                                val top = if (point.value < 0) baseline else baseline - h
                                drawRoundRect(
                                    color = colors[index % colors.size],
                                    topLeft = Offset(x, top),
                                    size = Size(barWidth, h.coerceAtLeast(2f)),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
                                )
                            }
                        }
                        BizFlowChartStyle.BAR -> {
                            val slot = size.height / points.size
                            points.forEachIndexed { index, point ->
                                val y = slot * index + slot * 0.2f
                                val w = (kotlin.math.abs(point.value) / positiveMax * (size.width * 0.88f)).toFloat()
                                drawRoundRect(colors[index % colors.size], Offset(0f, y), Size(w.coerceAtLeast(2f), slot * 0.58f), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                            }
                        }
                        BizFlowChartStyle.LINE -> {
                            val maxValue = max(1.0, points.maxOf { it.value })
                            val minValue = points.minOf { it.value }.coerceAtLeast(0.0)
                            val range = (maxValue - minValue).coerceAtLeast(1.0)
                            val path = Path()
                            points.forEachIndexed { index, point ->
                                val x = if (points.size == 1) size.width / 2f else index * size.width / (points.size - 1)
                                val y = size.height - ((point.value - minValue) / range).toFloat() * (size.height * 0.82f) - 8.dp.toPx()
                                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                drawCircle(colors[0], radius = 5.dp.toPx(), center = Offset(x, y))
                            }
                            drawPath(path, colors[0], style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                        }
                        BizFlowChartStyle.PIE, BizFlowChartStyle.DONUT -> {
                            val total = points.sumOf { it.value.coerceAtLeast(0.0) }.coerceAtLeast(1.0)
                            val diameter = minOf(size.height, size.width * 0.72f)
                            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                            var start = -90f
                            points.forEachIndexed { index, point ->
                                val sweep = (point.value.coerceAtLeast(0.0) / total * 360.0).toFloat()
                                drawArc(colors[index % colors.size], start, sweep, false, topLeft, Size(diameter, diameter), style = if (style == BizFlowChartStyle.DONUT) Stroke(width = diameter * 0.24f) else androidx.compose.ui.graphics.drawscope.Fill)
                                start += sweep
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    points.take(7).forEachIndexed { index, point ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.padding(1.dp).height(10.dp).fillMaxWidth(0.035f).background(colors[index % colors.size], RoundedCornerShape(4.dp)))
                            Text(point.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(point.value.toLong().toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
