package io.github.itsmikefan.profit.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Minimal line chart: points over time, min and max labelled. Values carry their own unit in [format]. */
@Composable
fun LineChart(points: List<Pair<LocalDate, Double>>, format: (Double) -> String, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    val color = MaterialTheme.colorScheme.primary
    val minV = points.minOf { it.second }
    val maxV = points.maxOf { it.second }
    val first = points.first().first
    val spanDays = ChronoUnit.DAYS.between(first, points.last().first).coerceAtLeast(1)
    Column(modifier) {
        Text(format(maxV), style = MaterialTheme.typography.labelSmall)
        Canvas(
            Modifier.fillMaxWidth().height(160.dp).semantics {
                contentDescription = "From ${format(points.first().second)} to ${format(points.last().second)}"
            }
        ) {
            val range = (maxV - minV).takeIf { it > 0 } ?: 1.0
            fun at(p: Pair<LocalDate, Double>) = Offset(
                x = if (points.size == 1) size.width / 2 else ChronoUnit.DAYS.between(first, p.first) / spanDays.toFloat() * size.width,
                y = size.height - ((p.second - minV) / range).toFloat() * size.height * 0.9f - size.height * 0.05f,
            )
            val path = Path()
            points.forEachIndexed { i, p -> at(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
            points.forEach { drawCircle(color, 4.dp.toPx(), at(it)) }
        }
        Row {
            Text(format(minV), style = MaterialTheme.typography.labelSmall)
        }
    }
}
