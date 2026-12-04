package com.nafis.calories.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.ui.platform.LightSystemBarIconsEffect
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.ui.platform.indoorTrackingNeedsOpenApp
import com.nafis.calories.ui.theme.DangerColor
import com.nafis.calories.ui.theme.HeroCardAccent
import com.nafis.calories.ui.theme.HeroCardBackground
import com.nafis.calories.ui.theme.HeroCardMuted
import com.nafis.calories.ui.theme.HeroCardText
import com.nafis.calories.ui.theme.Primary

@Composable
fun WorkoutLiveScreen(
    workout: ActiveWorkout?,
    isStopping: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: (manualDistanceM: Double?) -> Unit,
    onMinimize: () -> Unit
) {
    LightSystemBarIconsEffect()
    val haptic = LocalHapticFeedback.current
    var confirmStop by rememberSaveable { mutableStateOf(false) }
    var distanceText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HeroCardBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            IconButton(onClick = onMinimize) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Kecilkan", tint = HeroCardText)
            }
            Text(
                text = workout?.type?.name ?: "Olahraga",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = HeroCardText,
                modifier = Modifier.weight(1f)
            )
            workout?.gpsSignal?.let { signal ->
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.08f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(8.dp).background(gpsSignalColor(signal), CircleShape))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(gpsSignalLabel(signal), style = MaterialTheme.typography.labelSmall, color = HeroCardText)
                    }
                }
            }
        }

        if (workout == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = HeroCardAccent)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Menyiapkan sesi…", color = HeroCardMuted)
                }
            }
            return@Column
        }

        val paused = workout.status == WorkoutStatus.PAUSED
        val status = liveStatus(workout)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = status.color
            )
            status.hint?.let { hint ->
                Text(text = hint, style = MaterialTheme.typography.labelSmall, color = HeroCardMuted)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = WorkoutFormat.clock(workout.durationS),
                style = TextStyle(
                    fontSize = 64.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (workout.isTimerRunning) HeroCardText else HeroCardMuted,
                    fontFeatureSettings = "tnum"
                )
            )
            Text("durasi", style = MaterialTheme.typography.labelMedium, color = HeroCardMuted)
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = WorkoutFormat.kcal(workout.activeKcal),
                style = TextStyle(
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HeroCardAccent,
                    fontFeatureSettings = "tnum"
                )
            )
            Text("kkal aktif (perkiraan)", style = MaterialTheme.typography.labelMedium, color = HeroCardMuted)
            Spacer(modifier = Modifier.height(32.dp))

            val stats = buildList {
                if (workout.type.tracking.usesSteps) add("Langkah" to (workout.steps?.toString() ?: "–"))
                workout.distanceM?.let { add("Jarak" to WorkoutFormat.distance(it)) }
                workout.currentSpeedKmh?.let { add(WorkoutFormat.movementLabel(workout.type) to WorkoutFormat.movement(workout.type, it)) }
            }
            if (stats.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    stats.forEach { (label, value) -> LiveStat(label, value) }
                }
            }
            val usesGps = workout.type.tracking.usesGps
            if (indoorTrackingNeedsOpenApp && (!usesGps || workout.gpsSignal == GpsSignal.NONE)) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = if (usesGps) {
                        "Sinyal lokasi belum ada. Biarkan aplikasi tetap terbuka agar waktu bergerak tercatat akurat."
                    } else {
                        "Biarkan aplikasi tetap terbuka agar waktu bergerak tercatat akurat. " +
                            "Layar akan tetap menyala selama sesi ini."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = HeroCardMuted,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundControl(
                icon = Icons.Filled.Stop,
                label = if (isStopping) "Menyimpan…" else "Selesai",
                container = Color.Transparent,
                content = DangerColor,
                enabled = !isStopping,
                size = 64,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    confirmStop = true
                }
            )
            RoundControl(
                icon = if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                label = if (paused) "Lanjutkan" else "Jeda",
                container = if (paused) Primary else HeroCardAccent,
                content = HeroCardBackground,
                enabled = !isStopping,
                size = 84,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (paused) onResume() else onPause()
                }
            )
        }
    }

    if (confirmStop) {
        val asksDistance = workout?.type?.acceptsManualDistance == true
        val manualDistanceM = WorkoutFormat.parseKmToMeters(distanceText)
        val distanceInvalid = distanceText.isNotBlank() && manualDistanceM == null
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Selesaikan sesi?") },
            text = {
                Column {
                    Text("Sesi akan disimpan beserta perkiraan kalori yang terbakar.")
                    if (asksDistance) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = distanceText,
                            onValueChange = { distanceText = it },
                            label = { Text("Jarak di layar treadmill (km)") },
                            supportingText = {
                                Text(
                                    if (distanceInvalid) "Masukkan angka, misalnya 2,5"
                                    else "Opsional. Dengan jarak, kalori dihitung dari kecepatanmu."
                                )
                            },
                            isError = distanceInvalid,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !distanceInvalid,
                    onClick = {
                        confirmStop = false
                        onStop(if (asksDistance) manualDistanceM else null)
                    }
                ) { Text("Selesai") }
            },
            dismissButton = {
                TextButton(onClick = { confirmStop = false }) { Text("Batal") }
            }
        )
    }
}

private class LiveStatus(val label: String, val hint: String?, val color: Color)

private fun liveStatus(workout: ActiveWorkout): LiveStatus = when {
    workout.status == WorkoutStatus.PAUSED -> LiveStatus("DIJEDA", "Tekan Lanjutkan untuk melanjutkan sesi", HeroCardAccent)
    workout.isWaitingForFirstMove -> LiveStatus("MULAILAH BERGERAK", "Kalori dihitung saat kamu mulai bergerak", HeroCardAccent)
    workout.isAutoPaused -> LiveStatus("BERHENTI · DIJEDA OTOMATIS", "Durasi dan kalori lanjut saat kamu bergerak lagi", HeroCardAccent)
    else -> LiveStatus("BERGERAK", null, Primary)
}

@Composable
private fun LiveStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = HeroCardText
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = HeroCardMuted)
    }
}

@Composable
private fun RoundControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    container: Color,
    content: Color,
    enabled: Boolean,
    size: Int,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = container,
            modifier = Modifier
                .size(size.dp)
                .border(2.dp, if (container == Color.Transparent) content else container, CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size((size * 0.45).dp))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = HeroCardText)
    }
}