package com.nafis.calories.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nafis.calories.domain.model.AnalysisState

@Composable
fun AnalysisStateLabel(state: AnalysisState, modifier: Modifier = Modifier) {
    val text = when (state) {
        AnalysisState.OFFLINE_PENDING -> "Offline · menunggu analisis"
        AnalysisState.OFFLINE_FINAL -> "Perkiraan offline"
        AnalysisState.REANALYZED -> "Diperbarui otomatis"
        AnalysisState.SERVER -> return
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = if (state == AnalysisState.REANALYZED) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}