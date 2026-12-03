package io.github.itsmikefan.profit.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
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
import io.github.itsmikefan.profit.core.Body
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Daily weigh-ins as dots, the 7-day average as a line, and the target gain band shaded behind. */
@Composable
fun WeightChart(
    points: List<Pair<LocalDate, Double>>,
    bandStart: Pair<LocalDate, Double>?,
    format: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val dot = MaterialTheme.colorScheme.outline
    val line = MaterialTheme.colorScheme.primary
    val band = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val average = Body.movingAverage(points)
    val first = points.first().first
    val last = points.last().first
    val bandAt = { d: LocalDate -> bandStart?.let { Body.band(it.first, it.second, d) } }
    val values = points.map { it.second } + listOfNotNull(bandAt(first), bandAt(last)).flatMap { listOf(it.first, it.second) }
    val minV = values.min()
    val maxV = values.max()
    val spanDays = ChronoUnit.DAYS.between(first, last).coerceAtLeast(1)
    Column(modifier) {
        Text(format(maxV), style = MaterialTheme.typography.labelSmall)
        Canvas(
            Modifier.fillMaxWidth().height(180.dp).semantics {
                contentDescription = "Weight from ${format(points.first().second)} to ${format(points.last().second)}"
            },
        ) {
            val range = (maxV - minV).takeIf { it > 0 } ?: 1.0
            fun x(d: LocalDate) = if (points.size == 1) size.width / 2 else ChronoUnit.DAYS.between(first, d) / spanDays.toFloat() * size.width
            fun y(v: Double) = size.height - ((v - minV) / range).toFloat() * size.height * 0.9f - size.height * 0.05f
            val lo0 = bandAt(first)
            val lo1 = bandAt(last)
            if (lo0 != null && lo1 != null) {
                drawPath(
                    Path().apply {
                        moveTo(x(first), y(lo0.first)); lineTo(x(last), y(lo1.first))
                        lineTo(x(last), y(lo1.second)); lineTo(x(first), y(lo0.second)); close()
                    },
                    band,
                )
            }
            points.forEach { drawCircle(dot, 3.dp.toPx(), Offset(x(it.first), y(it.second))) }
            val path = Path()
            average.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.first), y(p.second)) else path.lineTo(x(p.first), y(p.second)) }
            drawPath(path, line, style = Stroke(width = 3.dp.toPx()))
        }
        Text(format(minV), style = MaterialTheme.typography.labelSmall)
    }
}
