package com.nafis.calories.ui.scan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nafis.calories.domain.model.OfflineCandidate
import com.nafis.calories.domain.model.formatKcalInt
import com.nafis.calories.ui.components.SecondaryButton
import com.nafis.calories.ui.components.rememberImageBitmap
import com.nafis.calories.ui.theme.Spacing
import kotlin.math.roundToInt

@Composable
fun OfflineConfirmationScreen(
    capturedImage: ByteArray,
    candidates: List<OfflineCandidate>,
    onConfirm: (OfflineCandidate) -> Unit,
    onNoneMatch: () -> Unit
) {
    val image = rememberImageBitmap(capturedImage)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        image?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                contentScale = ContentScale.Crop
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screenHorizontal)
        ) {
            Spacer(modifier = Modifier.height(Spacing.sectionSmall))

            Text(
                text = "Apakah ini salah satu makanan berikut?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.componentExtraTiny))
            Text(
                text = "Anda sedang offline dan aplikasi belum yakin dengan makanan di foto ini. " +
                    "Pilih yang sesuai untuk mencatatnya dengan perkiraan porsi standar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.sectionMedium))

            candidates.forEach { candidate ->
                CandidateOption(candidate = candidate, onClick = { onConfirm(candidate) })
                Spacer(modifier = Modifier.height(Spacing.componentSmall))
            }

            Spacer(modifier = Modifier.height(Spacing.sectionSmall))
            SecondaryButton(text = "Bukan Semuanya", onClick = onNoneMatch)

            Spacer(modifier = Modifier.height(Spacing.screenBottom))
        }
    }
}

@Composable
private fun CandidateOption(candidate: OfflineCandidate, onClick: () -> Unit) {
    val food = candidate.food
    val servingKcal = food.nutritionPer100g.energyKcal?.times(food.servingWeightG / 100.0).formatKcalInt()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = food.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "1 ${food.servingUnitName} standar (${food.servingWeightG.roundToInt()} g) · ±$servingKcal kkal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}