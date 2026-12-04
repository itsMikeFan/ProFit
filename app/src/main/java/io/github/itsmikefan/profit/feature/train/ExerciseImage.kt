package io.github.itsmikefan.profit.feature.train

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.itsmikefan.profit.data.Exercise

// shortcut: images load from the free-exercise-db GitHub repo and are cached by Coil; bundle them for offline first-view later.
private const val DATASET_IMAGES = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/"

fun imageUrl(path: String): String =
    if (path.startsWith("/") || path.contains("://")) path else DATASET_IMAGES + path

@Composable
fun ExerciseThumbnail(exercise: Exercise, size: Dp = 56.dp) {
    val shape = RoundedCornerShape(8.dp)
    val first = exercise.images.firstOrNull()
    Box(
        Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (first == null) {
            Icon(Icons.Rounded.FitnessCenter, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            AsyncImage(
                model = imageUrl(first),
                contentDescription = exercise.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        }
    }
}
