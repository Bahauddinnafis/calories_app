package com.nafis.calories.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.PauseKind
import com.nafis.calories.domain.model.SpeedFormula
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.ui.components.PrimaryButton
import com.nafis.calories.ui.theme.DangerColor
import com.nafis.calories.ui.theme.HeroCardAccent
import com.nafis.calories.ui.theme.HeroCardBackground
import com.nafis.calories.ui.theme.HeroCardMuted
import com.nafis.calories.ui.theme.HeroCardText
import com.nafis.calories.ui.theme.Spacing
import com.nafis.calories.utils.DateFormat

@Composable
fun WorkoutSummaryScreen(
    session: WorkoutSession,
    type: WorkoutType?,
    fromHistory: Boolean,
    onDone: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val metrics = session.metrics

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.screenHorizontal)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            IconButton(onClick = onDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Text(
                text = if (fromHistory) "Detail sesi" else "Sesi selesai",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (fromHistory) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus sesi", tint = DangerColor)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = HeroCardBackground)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WorkoutIconBadge(session.workoutType, size = 40, tint = HeroCardAccent, background = HeroCardText.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(session.workoutName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = HeroCardText)
                            Text(
                                text = "${DateFormat.weekdayDayMonth(session.startedAt)} · ${DateFormat.time(session.startedAt)}–${DateFormat.time(session.endedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroCardMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "± ${WorkoutFormat.kcal(session.activeKcal)} kkal",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HeroCardAccent
                    )
                    Text("perkiraan kalori aktif yang terbakar", style = MaterialTheme.typography.labelMedium, color = HeroCardMuted)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                val stats = buildList {
                    add("Durasi" to WorkoutFormat.clock(session.displayDurationS))
                    add("Waktu bergerak" to WorkoutFormat.clock(metrics.activeDurationS))
                    metrics.steps?.let { add("Langkah" to it.toString()) }
                    metrics.distanceM?.let { distance ->
                        add("Jarak" to WorkoutFormat.distance(distance))
                        val average = WorkoutFormat.averageSpeedKmh(distance, metrics.activeDurationS)
                        if (type != null) {
                            add("${WorkoutFormat.movementLabel(type)} rata-rata" to WorkoutFormat.movement(type, average))
                        }
                    }
                    add("MET" to WorkoutFormat.decimal(session.metUsed, 1))
                }
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    stats.chunked(2).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            row.forEach { (label, value) -> WorkoutStat(label, value, modifier = Modifier.weight(1f)) }
                            if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            TimeBreakdownCard(session)
            Spacer(modifier = Modifier.height(16.dp))

            SoftNote(methodNote(session, type))
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (!fromHistory) {
            PrimaryButton(text = "Selesai", onClick = onDone, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus sesi ini?") },
            text = { Text("Sesi ${session.workoutName} akan dihapus dari riwayat.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Hapus", color = DangerColor) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun TimeBreakdownCard(session: WorkoutSession) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rincian waktu", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            BreakdownRow("Waktu bergerak", WorkoutFormat.clock(session.metrics.activeDurationS), "dasar perhitungan kalori")
            if (session.pauses.isEmpty()) {
                if (session.metrics.pausedDurationS > 0) {
                    BreakdownRow("Jeda", WorkoutFormat.clock(session.metrics.pausedDurationS), null)
                }
                return@Column
            }
            val mid = session.midSessionPauses
            BreakdownRow(
                "Berhenti di tengah sesi",
                WorkoutFormat.clock(session.midSessionPauseS),
                if (mid.isEmpty()) "tidak ada" else "${mid.size}×"
            )
            val edges = session.beforeMovingS + session.afterMovingS
            if (edges > 0) {
                BreakdownRow("Persiapan & penutupan", WorkoutFormat.clock(edges), "sebelum langkah pertama & sebelum menekan Selesai")
            }

            Spacer(modifier = Modifier.height(4.dp))
            var showPauseDetails by rememberSaveable { mutableStateOf(false) }
            Text(
                text = if (showPauseDetails) "Sembunyikan rincian jeda" else "Lihat rincian jeda (${session.pauses.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { showPauseDetails = !showPauseDetails }
                    .padding(vertical = 4.dp)
            )
            if (showPauseDetails) {
                session.pauses.forEach { pause ->
                    Text(
                        text = "${DateFormat.time(pause.startMs)}–${DateFormat.time(pause.endMs)} · " +
                            "${WorkoutFormat.clock(pause.durationS)} · ${pauseLabel(pause.kind)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownRow(label: String, value: String, note: String?) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

private fun pauseLabel(kind: PauseKind): String = when (kind) {
    PauseKind.BEFORE_MOVING -> "sebelum mulai bergerak"
    PauseKind.AUTO -> "berhenti otomatis"
    PauseKind.MANUAL -> "dijeda manual"
    PauseKind.AFTER_MOVING -> "setelah berhenti terakhir"
}

private const val LEGACY_CALC_VERSION = "met_v1"

private fun methodNote(session: WorkoutSession, type: WorkoutType?): String {
    val isLegacyCalc = session.calcVersion == LEGACY_CALC_VERSION
    val speedBased = type != null &&
        CalorieBurnCalculator.speedKmh(session.metrics) != null &&
        if (isLegacyCalc) type.speedFormula != SpeedFormula.NONE else type.speedMets.isNotEmpty()
    val met = WorkoutFormat.decimal(session.metUsed, 1)
    val source = when {
        !speedBased -> "MET $met dari Compendium of Physical Activities 2024" +
            (type?.compendiumCode?.let { " (kode $it)" } ?: "") + "."
        isLegacyCalc -> "MET $met dihitung dari kecepatan GPS rata-rata (persamaan metabolik ACSM)."
        session.metrics.distanceSource == MetricSource.MANUAL ->
            "MET $met dari kecepatan rata-rata menurut jarak treadmill, mengikuti tabel kecepatan Compendium 2024."
        else -> "MET $met dari kecepatan GPS rata-rata, mengikuti tabel kecepatan Compendium 2024."
    }
    val gpsMissing = type?.tracking?.usesGps == true && session.metrics.distanceM == null
    val gpsPartial = session.metrics.distanceSource == MetricSource.ESTIMATED
    return buildString {
        append(source)
        append(" Rumus: (MET − 1) × berat ${WorkoutFormat.decimal(session.weightKg, 1)} kg (dari profil) × waktu bergerak.")
        if (gpsMissing) append(" Sinyal GPS tidak cukup stabil, jadi jarak tidak dicatat.")
        if (gpsPartial) append(" Sinyal GPS sering terputus, jadi jarak hanya perkiraan dan kalori memakai MET rata-rata.")
        append(" Angka ini perkiraan dan tidak menambah jatah makan harian.")
    }
}