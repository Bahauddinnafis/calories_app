package com.nafis.calories.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.ui.theme.HeroCardAccent
import com.nafis.calories.ui.theme.HeroCardBackground
import com.nafis.calories.ui.theme.HeroCardMuted
import com.nafis.calories.ui.theme.HeroCardText
import com.nafis.calories.ui.theme.Primary
import com.nafis.calories.ui.theme.PrimarySoft

val WorkoutAccent = Color(0xFFF97316)

fun workoutIcon(typeKey: String): ImageVector = when (typeKey) {
    "walking", "brisk_walking", "treadmill" -> Icons.AutoMirrored.Filled.DirectionsWalk
    "jogging", "running" -> Icons.AutoMirrored.Filled.DirectionsRun
    "cycling" -> Icons.AutoMirrored.Filled.DirectionsBike
    "yoga" -> Icons.Filled.SelfImprovement
    "hiit" -> Icons.Filled.LocalFireDepartment
    "aerobics" -> Icons.Filled.SportsGymnastics
    "swimming" -> Icons.Filled.Pool
    "badminton" -> Icons.Filled.SportsTennis
    "futsal", "soccer" -> Icons.Filled.SportsSoccer
    else -> Icons.Filled.FitnessCenter
}

fun trackingDescription(tracking: WorkoutTracking): String = when (tracking) {
    WorkoutTracking.STEPS_GPS -> "Langkah + GPS"
    WorkoutTracking.GPS -> "GPS"
    WorkoutTracking.STEPS -> "Langkah"
    WorkoutTracking.TIMED -> "Durasi"
}

fun gpsSignalLabel(signal: GpsSignal): String = when (signal) {
    GpsSignal.GOOD -> "GPS baik"
    GpsSignal.WEAK -> "GPS lemah"
    GpsSignal.NONE -> "Mencari GPS…"
}

fun gpsSignalColor(signal: GpsSignal): Color = when (signal) {
    GpsSignal.GOOD -> Color(0xFF22C55E)
    GpsSignal.WEAK -> Color(0xFFF59E0B)
    GpsSignal.NONE -> Color(0xFF94A3B8)
}

@Composable
fun WorkoutIconBadge(typeKey: String, size: Int = 40, tint: Color = WorkoutAccent, background: Color = WorkoutAccent.copy(alpha = 0.12f)) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(background, RoundedCornerShape((size / 3.5).dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = workoutIcon(typeKey),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((size * 0.55).dp)
        )
    }
}

@Composable
fun WorkoutStat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun WorkoutTodayCard(
    summary: WorkoutDaySummary,
    activeWorkout: ActiveWorkout?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(WorkoutAccent.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = WorkoutAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kalori terbakar hari ini",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (summary.sessionCount == 0 && activeWorkout == null) {
                    Text(
                        text = "Belum ada olahraga",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ketuk untuk mulai jalan kaki, lari, atau lainnya",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "± ${WorkoutFormat.kcal(summary.burnedKcal)} kkal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = WorkoutAccent
                    )
                    Text(
                        text = activeWorkout?.let { "Sesi ${it.type.name} sedang berjalan" }
                            ?: "${summary.activeMinutes} menit · ${summary.sessionCount} sesi · tidak menambah jatah makan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ActiveWorkoutBanner(workout: ActiveWorkout, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = HeroCardBackground,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WorkoutIconBadge(workout.type.key, size = 32, tint = HeroCardAccent, background = Color.White.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workout.type.name + when (workout.status) {
                        WorkoutStatus.RUNNING -> ""
                        WorkoutStatus.PAUSED -> " · Dijeda"
                        WorkoutStatus.AUTO_PAUSED -> " · Menunggu gerakan"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = HeroCardText
                )
                Text(
                    text = buildList {
                        add(WorkoutFormat.clock(workout.activeDurationS))
                        workout.distanceM?.let { add(WorkoutFormat.distance(it)) }
                        add("${WorkoutFormat.kcal(workout.activeKcal)} kkal")
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = HeroCardMuted
                )
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(if (workout.status == WorkoutStatus.RUNNING) Primary else HeroCardAccent, CircleShape)
            )
        }
    }
}

@Composable
fun WorkoutTypeTile(type: WorkoutType, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WorkoutIconBadge(type.key, size = 36)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = trackingDescription(type.tracking),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
fun SoftNote(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PrimarySoft.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(12.dp)
        )
    }
}