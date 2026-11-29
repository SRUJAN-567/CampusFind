package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.FoundBadgeGreen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DayActivityPoint(
    val dateKey: String,
    val shortLabel: String,
    val milestonePoints: Int,
    val itemsContributed: Int
)

fun buildLast7DaysChartData(
    milestonePointsByDate: Map<String, Int>,
    itemsCountByDate: Map<String, Int>
): List<DayActivityPoint> {
    val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -6)
    return (0..6).map { offset ->
        val date = cal.time
        val key = keyFmt.format(date)
        val label = labelFmt.format(date).take(3)
        cal.add(Calendar.DAY_OF_YEAR, 1)
        DayActivityPoint(
            dateKey = key,
            shortLabel = label,
            milestonePoints = milestonePointsByDate[key] ?: 0,
            itemsContributed = itemsCountByDate[key] ?: 0
        )
    }
}

@Composable
fun InteractiveActivityChart(
    data: List<DayActivityPoint>,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember(data) { mutableIntStateOf(data.lastIndex.coerceAtLeast(0)) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = FoundBadgeGreen
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val accentLineColor = AmberGold

    val maxPoints = (data.maxOfOrNull { it.milestonePoints + it.itemsContributed * 25 } ?: 100).coerceAtLeast(100)
    val selectedDay = data.getOrNull(selectedIndex)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "7-Day Impact & Milestones",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any day bar to inspect activity",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedDay != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${selectedDay.shortLabel}: ${selectedDay.milestonePoints} pts · ${selectedDay.itemsContributed} posts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(data) {
                        detectTapGestures { offset ->
                            if (data.isNotEmpty()) {
                                val slotW = size.width / data.size.toFloat()
                                val tapped = (offset.x / slotW).toInt().coerceIn(0, data.lastIndex)
                                selectedIndex = tapped
                            }
                        }
                    }
            ) {
                if (data.isEmpty()) return@Canvas
                val slotWidth = size.width / data.size
                val barWidth = (slotWidth * 0.42f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height - 16.dp.toPx()

                // Horizontal baseline & mid guide
                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 1.5.dp.toPx()
                )

                val linePath = Path()
                data.forEachIndexed { idx, point ->
                    val centerX = slotWidth * idx + slotWidth * 0.5f
                    val totalScore = (point.milestonePoints + point.itemsContributed * 25).toFloat()
                    val ratio = (totalScore / maxPoints.toFloat()).coerceIn(0.06f, 1f)
                    val barHeight = chartHeight * ratio
                    val topY = chartHeight - barHeight

                    // Background track pill
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.5f),
                        topLeft = Offset(centerX - barWidth / 2f, 4.dp.toPx()),
                        size = Size(barWidth, chartHeight - 4.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )

                    // Active bar
                    val barColor = if (idx == selectedIndex) primaryColor else secondaryColor.copy(alpha = 0.78f)
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(centerX - barWidth / 2f, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )

                    if (idx == 0) {
                        linePath.moveTo(centerX, topY)
                    } else {
                        linePath.lineTo(centerX, topY)
                    }
                }

                // Trend line
                drawPath(
                    path = linePath,
                    color = accentLineColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                data.forEachIndexed { idx, point ->
                    val centerX = slotWidth * idx + slotWidth * 0.5f
                    val totalScore = (point.milestonePoints + point.itemsContributed * 25).toFloat()
                    val ratio = (totalScore / maxPoints.toFloat()).coerceIn(0.06f, 1f)
                    val topY = chartHeight - chartHeight * ratio
                    drawCircle(
                        color = if (idx == selectedIndex) primaryColor else accentLineColor,
                        radius = if (idx == selectedIndex) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = Offset(centerX, topY)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                data.forEachIndexed { idx, point ->
                    val isSelected = idx == selectedIndex
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = primaryColor, label = "Selected Day")
                LegendChip(color = secondaryColor, label = "Daily Progress")
                LegendChip(color = accentLineColor, label = "Momentum")
            }
        }
    }
}

@Composable
private fun LegendChip(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
