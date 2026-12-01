package com.nafis.calories.ui.scan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nafis.calories.domain.model.PendingScan
import com.nafis.calories.domain.model.PendingScanStatus
import com.nafis.calories.ui.theme.DangerColor
import com.nafis.calories.ui.theme.Primary
import com.nafis.calories.utils.DateFormat

@Composable
fun PendingScansCard(
    pendingScans: List<PendingScan>,
    onReview: (Long) -> Unit,
    onDiscard: (Long) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Foto Menunggu Analisis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Foto yang diambil saat offline dianalisis otomatis begitu internet tersedia. Tinjau hasilnya sebelum dicatat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
            )
            pendingScans.forEach { scan ->
                PendingScanRow(scan = scan, onReview = { onReview(scan.id) }, onDiscard = { onDiscard(scan.id) })
            }
        }
    }
}

@Composable
private fun PendingScanRow(scan: PendingScan, onReview: () -> Unit, onDiscard: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Foto ${DateFormat.shortWeekday(scan.capturedAt)}, ${DateFormat.time(scan.capturedAt)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when (scan.status) {
                    PendingScanStatus.WAITING -> "Menunggu internet"
                    PendingScanStatus.READY -> "Siap ditinjau"
                    PendingScanStatus.FAILED -> "Tidak dapat dianalisis"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (scan.status == PendingScanStatus.FAILED) DangerColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (scan.status == PendingScanStatus.READY) {
            TextButton(onClick = onReview) { Text("Tinjau", color = Primary, fontWeight = FontWeight.Bold) }
        }
        TextButton(onClick = onDiscard) { Text("Hapus", color = DangerColor) }
    }
}