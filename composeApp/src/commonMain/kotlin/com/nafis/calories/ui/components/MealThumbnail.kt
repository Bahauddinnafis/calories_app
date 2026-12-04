package com.nafis.calories.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nafis.calories.domain.model.MealEntry
import com.nafis.calories.domain.model.MealSource
import com.nafis.calories.ui.theme.Primary

@Composable
fun MealThumbnail(entry: MealEntry, modifier: Modifier = Modifier, iconSize: Dp = 20.dp) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = placeholderIcon(entry),
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(iconSize)
        )
        entry.imageFile?.let { file ->
            AsyncImage(
                model = file,
                contentDescription = entry.mealName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

private fun placeholderIcon(entry: MealEntry): ImageVector = when {
    (entry.hydrationMl ?: 0.0) > 0.0 -> Icons.Filled.WaterDrop
    entry.source == MealSource.PRODUCT -> Icons.Filled.Inventory2
    else -> Icons.Filled.Restaurant
}