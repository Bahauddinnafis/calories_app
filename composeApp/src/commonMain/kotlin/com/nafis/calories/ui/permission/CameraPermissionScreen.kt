package com.nafis.calories.ui.permission

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nafis.calories.ui.components.PrimaryButton
import com.nafis.calories.ui.components.SecondaryButton
import com.nafis.calories.ui.scan.GlassIconButton
import com.nafis.calories.ui.theme.CameraColors
import com.nafis.calories.ui.theme.Spacing

@Composable
fun CameraPermissionContent(
    permanentlyDenied: Boolean,
    onRequest: () -> Unit,
    onPickGallery: () -> Unit,
    onClose: () -> Unit
) {
    CameraNotice(
        icon = Icons.Filled.CameraAlt,
        title = if (permanentlyDenied) "Akses kamera dinonaktifkan" else "Izinkan akses kamera",
        message = if (permanentlyDenied) {
            "Aktifkan melalui Pengaturan → Izin → Kamera agar Anda bisa memotret makanan."
        } else {
            "Calories memakai kamera untuk memotret makanan, lalu menghitung kalori dan kandungan gizinya."
        },
        primaryLabel = if (permanentlyDenied) "Buka Pengaturan" else "Izinkan Kamera",
        primaryIcon = if (permanentlyDenied) Icons.Outlined.Settings else Icons.Filled.CameraAlt,
        onPrimary = onRequest,
        secondaryLabel = "Pilih dari Galeri",
        onSecondary = onPickGallery,
        onClose = onClose
    ) {
        BenefitRow(Icons.Outlined.Bolt, "Kalori dan gizi terhitung dalam hitungan detik")
        BenefitRow(Icons.Outlined.Lock, "Foto hanya dipakai untuk analisis gizi")
        BenefitRow(Icons.Outlined.PhotoLibrary, "Tanpa kamera pun Anda tetap bisa memakai foto dari galeri")
    }
}

@Composable
fun CameraNotice(
    icon: ImageVector,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    onClose: () -> Unit,
    primaryIcon: ImageVector? = null,
    details: @Composable ColumnScope.() -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(CameraColors.Accent.copy(alpha = 0.10f), CameraColors.Background))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        GlassIconButton(
            icon = Icons.Filled.Close,
            contentDescription = "Tutup",
            onClick = onClose,
            modifier = Modifier.padding(Spacing.componentLarge)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.screenHorizontal)
                .padding(top = 72.dp, bottom = Spacing.screenBottom)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                NoticeIcon(icon)
                Spacer(modifier = Modifier.height(Spacing.sectionLarge))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = CameraColors.Content,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(Spacing.componentSmall))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CameraColors.ContentMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(Spacing.sectionLarge))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.componentMedium),
                    content = details
                )
            }

            PrimaryButton(text = primaryLabel, onClick = onPrimary, icon = primaryIcon)
            Spacer(modifier = Modifier.height(Spacing.componentMedium))
            SecondaryButton(text = secondaryLabel, onClick = onSecondary, icon = Icons.Outlined.PhotoLibrary)
        }
    }
}

@Composable
private fun NoticeIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(112.dp)
            .clip(CircleShape)
            .background(CameraColors.Accent.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(CameraColors.Accent.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = CameraColors.Accent, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun BenefitRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(CameraColors.Glass.copy(alpha = 0.08f))
            .padding(Spacing.componentMedium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.componentMedium)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(CameraColors.Accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = CameraColors.Accent, modifier = Modifier.size(20.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = CameraColors.Content
        )
    }
}