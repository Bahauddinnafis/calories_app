package com.nafis.calories.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nafis.calories.domain.model.WorkoutIntensity
import com.nafis.calories.domain.model.WorkoutRecommendation

@Composable
fun WorkoutSuggestionSection(
    suggestions: WorkoutSuggestions,
    isAvailable: (String) -> Boolean,
    onSelectMinutes: (Int) -> Unit,
    onStart: (String) -> Unit,
    onRetry: () -> Unit
) {
    SectionTitle("Saran untuk hari ini")
    Text(
        text = "Waktu luang",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WorkoutSuggestions.MINUTE_OPTIONS.forEach { minutes ->
            FilterChip(
                selected = minutes == suggestions.minutes,
                onClick = { onSelectMinutes(minutes) },
                label = { Text("$minutes mnt") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WorkoutAccent.copy(alpha = 0.16f),
                    selectedLabelColor = WorkoutAccent
                )
            )
        }
    }
    Spacer(modifier = Modifier.height(10.dp))

    when (val state = suggestions.state) {
        SuggestionState.Loading -> Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = WorkoutAccent)
        }
        is SuggestionState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) { Text("Coba lagi") }
        }
        is SuggestionState.Loaded -> {
            val items = state.data.items.filter { isAvailable(it.workoutType) }
            if (state.data.recoveryMode) {
                SoftNote("Hari pemulihan: kamu baru saja berolahraga intens, jadi pilih aktivitas ringan dulu.")
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (items.isEmpty()) {
                Text(
                    text = "Belum ada saran untuk saat ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.forEach { item -> SuggestionCard(item, onStart = { onStart(item.workoutType) }) }
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(item: WorkoutRecommendation, onStart: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WorkoutIconBadge(item.workoutType, size = 40)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.durationMin} menit · ± ${WorkoutFormat.kcal(item.estimatedKcal)} kkal (perkiraan)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IntensityBadge(item.intensity)
            }
            item.reason?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(onClick = onStart, modifier = Modifier.align(Alignment.End)) {
                Text("Mulai")
            }
        }
    }
}

@Composable
private fun IntensityBadge(intensity: WorkoutIntensity) {
    val color = when (intensity) {
        WorkoutIntensity.LOW -> Color(0xFF16A34A)
        WorkoutIntensity.MODERATE -> WorkoutAccent
        WorkoutIntensity.HIGH -> Color(0xFFDC2626)
    }
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f)) {
        Text(
            text = intensity.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}