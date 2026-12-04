package io.github.itsmikefan.profit.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ProFitShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp), // buttons, fields, set rows, keypad keys
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp), // cards
    extraLarge = RoundedCornerShape(28.dp), // sheets, dialogs
)

/** Tabular figures everywhere so weights, reps and macros don't jitter as they change. */
private fun TextStyle.tnum(weight: FontWeight? = fontWeight) = copy(fontFeatureSettings = "tnum", fontWeight = weight)

val ProFitType = Typography().run {
    copy(
        displayLarge = displayLarge.tnum(), displayMedium = displayMedium.tnum(),
        displaySmall = displaySmall.copy(fontSize = 40.sp, lineHeight = 46.sp).tnum(FontWeight.SemiBold),
        headlineLarge = headlineLarge.tnum(), headlineMedium = headlineMedium.tnum(),
        headlineSmall = headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp).tnum(FontWeight.SemiBold),
        titleLarge = titleLarge.tnum(FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontSize = 17.sp).tnum(FontWeight.SemiBold),
        titleSmall = titleSmall.tnum(),
        bodyLarge = bodyLarge.tnum(), bodyMedium = bodyMedium.copy(fontSize = 15.sp).tnum(), bodySmall = bodySmall.tnum(),
        labelLarge = labelLarge.tnum(), labelMedium = labelMedium.tnum(), labelSmall = labelSmall.tnum(),
    )
}

/** Flat card: surface colour, 1 dp hairline border, no shadow. Depth comes from tones, not elevation. */
@Composable
fun ProFitCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 0.dp, focusedElevation = 0.dp, hoveredElevation = 0.dp)
    if (onClick == null) {
        Card(modifier = modifier, shape = MaterialTheme.shapes.large, colors = colors, elevation = elevation, border = border, content = content)
    } else {
        Card(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, colors = colors, elevation = elevation, border = border, content = content)
    }
}
