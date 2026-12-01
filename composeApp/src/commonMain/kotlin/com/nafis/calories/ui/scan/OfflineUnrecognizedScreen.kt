package com.nafis.calories.ui.scan

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nafis.calories.ui.components.PrimaryButton
import com.nafis.calories.ui.components.SecondaryButton
import com.nafis.calories.ui.components.rememberImageBitmap
import com.nafis.calories.ui.theme.Spacing

@Composable
fun OfflineUnrecognizedScreen(
    capturedImage: ByteArray,
    supportedFoods: List<String>,
    onAnalyzeLater: () -> Unit,
    onRetry: () -> Unit,
    onDiscard: () -> Unit
) {
    val image = rememberImageBitmap(capturedImage)
    val canRecognizeOffline = supportedFoods.isNotEmpty()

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
                text = if (canRecognizeOffline) "Makanan belum dikenali" else "Analisis offline belum tersedia",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Anda sedang tidak terhubung ke internet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.sectionMedium))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier.padding(Spacing.componentLarge),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.componentMedium))
                    Column {
                        Text(
                            text = if (canRecognizeOffline) {
                                "Tanpa internet, aplikasi hanya dapat mengenali beberapa jenis makanan. " +
                                    "Makanan di foto ini belum termasuk atau kurang jelas terlihat."
                            } else {
                                "Data untuk mengenali makanan tanpa internet belum tersedia di aplikasi ini."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (canRecognizeOffline) {
                            Spacer(modifier = Modifier.height(Spacing.componentSmall))
                            Text(
                                text = "Dapat dikenali saat offline:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(Spacing.componentExtraTiny))
                            Text(
                                text = supportedFoods.joinToString(", "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(Spacing.componentSmall))
                        Text(
                            text = "Pilih Analisis Saat Online untuk menyimpan foto ini. Foto akan dianalisis otomatis " +
                                "begitu internet tersedia, dan hasilnya muncul di Beranda untuk Anda tinjau sebelum dicatat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.sectionLarge))

            PrimaryButton(text = "Analisis Saat Online", onClick = onAnalyzeLater, icon = Icons.Outlined.Schedule)
            Spacer(modifier = Modifier.height(Spacing.componentSmall))
            SecondaryButton(text = "Coba Lagi", onClick = onRetry, icon = Icons.Filled.Refresh)
            Spacer(modifier = Modifier.height(Spacing.componentSmall))
            SecondaryButton(text = "Buang Foto", onClick = onDiscard)

            Spacer(modifier = Modifier.height(Spacing.screenBottom))
        }
    }
}