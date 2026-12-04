package com.nafis.calories.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.ui.components.PrimaryButton
import com.nafis.calories.ui.platform.BatteryOptimizationState
import com.nafis.calories.ui.platform.WorkoutPermissionState
import com.nafis.calories.ui.theme.Primary
import com.nafis.calories.ui.theme.PrimaryAccent
import com.nafis.calories.ui.theme.Spacing

@Composable
fun WorkoutPrepareScreen(
    type: WorkoutType,
    permission: WorkoutPermissionState,
    gpsSignal: GpsSignal?,
    batteryOptimization: BatteryOptimizationState,
    startBlockedReason: String?,
    onStart: () -> Unit,
    onBack: () -> Unit
) {
    val usesSteps = type.tracking.usesSteps
    val usesGps = type.tracking.usesGps

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.screenHorizontal)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Text("Persiapan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                WorkoutIconBadge(type.key, size = 72)
                Spacer(modifier = Modifier.height(12.dp))
                Text(type.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = trackingDescription(type.tracking),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(24.dp))

            InfoCard(title = "Yang dicatat") {
                if (usesSteps || usesGps) {
                    Bullet("Durasi mulai berjalan saat kamu menekan Mulai. Kalori baru dihitung saat kamu mulai bergerak")
                    Bullet("Saat kamu berhenti di tengah sesi, durasi dan kalori otomatis berhenti dan lanjut lagi saat kamu bergerak (HP bergetar singkat)")
                } else {
                    Bullet("Durasi aktif (waktu jeda tidak dihitung). Gerakan aktivitas ini tidak bisa diukur HP, jadi kalori dihitung dari durasi")
                }
                if (usesSteps) Bullet("Jumlah langkah dari sensor langkah HP")
                if (usesGps) Bullet("Jarak dan kecepatan dari GPS, sebaiknya di area terbuka")
                if (type.acceptsManualDistance) Bullet("Saat selesai, isi jarak dari layar treadmill agar kalori mengikuti kecepatanmu")
                Bullet(
                    if (type.speedMets.isNotEmpty()) {
                        "Perkiraan kalori aktif dengan MET sesuai kecepatanmu (Compendium 2024). " +
                            "Jika kecepatan tidak terukur, dipakai MET rata-rata ${type.met}"
                    } else {
                        "Perkiraan kalori aktif dengan MET ${type.met}" +
                            (type.compendiumCode?.let { " (Compendium 2024, kode $it)" } ?: "")
                    }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            InfoCard(title = "Izin") {
                if (usesSteps) {
                    PermissionRow(
                        granted = permission.canCountSteps,
                        title = "Aktivitas fisik",
                        reason = "Untuk menghitung langkah. Tanpa izin ini langkah tidak tercatat."
                    )
                }
                if (usesGps) {
                    PermissionRow(
                        granted = permission.canUseGps,
                        title = "Lokasi akurat",
                        reason = "Untuk jarak dan kecepatan. Tanpa ini kalori memakai MET rata-rata."
                    )
                }
                PermissionRow(
                    granted = permission.canNotify,
                    title = "Notifikasi",
                    reason = "Agar sesi tetap terlihat dan bisa dijeda saat layar mati."
                )
                val missing = (usesSteps && !permission.canCountSteps) || (usesGps && !permission.canUseGps) || !permission.canNotify
                if (missing) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = permission::request) {
                        Text(if (permission.isPermanentlyDenied) "Buka Pengaturan" else "Berikan Izin")
                    }
                }
            }

            if (batteryOptimization.shouldSuggest) {
                Spacer(modifier = Modifier.height(12.dp))
                InfoCard(title = "Agar sesi tidak terputus") {
                    Text(
                        text = "Beberapa HP (misalnya Samsung, Xiaomi, Oppo, Vivo) bisa menghentikan aplikasi saat layar mati. " +
                            "Izinkan Calories berjalan tanpa pembatasan baterai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = batteryOptimization::openSettings) { Text("Buka Pengaturan") }
                        TextButton(onClick = batteryOptimization::dismiss) { Text("Nanti") }
                    }
                }
            }

            if (usesGps && permission.canUseGps && gpsSignal != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(gpsSignalColor(gpsSignal), CircleShape)
                    )
                    Text(
                        text = "  ${gpsSignalLabel(gpsSignal)}" +
                            if (gpsSignal != GpsSignal.GOOD) " · kamu tetap bisa mulai sekarang" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        startBlockedReason?.let { reason ->
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        PrimaryButton(
            text = "Mulai",
            onClick = onStart,
            enabled = startBlockedReason == null,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row {
        Text("•  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PermissionRow(granted: Boolean, title: String, reason: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Outlined.Info,
            contentDescription = if (granted) "Diizinkan" else "Belum diizinkan",
            tint = if (granted) Primary else PrimaryAccent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}