package com.nafis.calories.ui.workout

import androidx.compose.foundation.background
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
                    add("Durasi aktif" to WorkoutFormat.clock(metrics.activeDurationS))
                    if (metrics.pausedDurationS > 0) add("Jeda" to WorkoutFormat.clock(metrics.pausedDurationS))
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

private fun methodNote(session: WorkoutSession, type: WorkoutType?): String {
    val speedBased = type != null &&
        type.speedFormula != SpeedFormula.NONE &&
        CalorieBurnCalculator.hasReliableGps(session.metrics)
    val source = if (speedBased) {
        "MET ${WorkoutFormat.decimal(session.metUsed, 1)} dihitung dari kecepatan GPS rata-rata (persamaan metabolik ACSM)."
    } else {
        "MET ${WorkoutFormat.decimal(session.metUsed, 1)} dari Compendium of Physical Activities 2024" +
            (type?.compendiumCode?.let { " (kode $it)" } ?: "") + "."
    }
    val gpsMissing = type?.tracking?.usesGps == true && session.metrics.distanceM == null
    return buildString {
        append(source)
        append(" Rumus: (MET − 1) × berat ${WorkoutFormat.decimal(session.weightKg, 1)} kg × durasi aktif.")
        if (gpsMissing) append(" Sinyal GPS tidak cukup stabil, jadi jarak tidak dicatat.")
        append(" Angka ini perkiraan dan tidak menambah jatah makan harian.")
    }
}